
package com.smartzone.data.repository

import android.os.SystemClock

import com.smartzone.data.local.SmartZoneSession
import com.smartzone.data.model.AuthResponse
import com.smartzone.data.remote.RetrofitClient

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

import retrofit2.Response

import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.io.IOException
import java.time.LocalDateTime

import javax.net.ssl.SSLException


// =========================================
// DIAGNOSTIC STATUS
// =========================================

enum class DiagnosticStatus {

    PENDING,

    RUNNING,

    PASSED,

    WARNING,

    FAILED,

    SKIPPED
}


// =========================================
// DIAGNOSTIC CHECK
// =========================================

enum class DiagnosticCheck(
    val title: String,
    val endpoint: String
) {

    AUTHENTICATION(
        "Authentication",
        "/api/auth/verify/"
    ),

    DASHBOARD(
        "Dashboard API",
        "/api/dashboard/"
    ),

    CAMERA(
        "Camera API",
        "/api/cameras/status/"
    ),

    HISTORY(
        "Event History API",
        "/api/events/history/"
    ),

    SNAPSHOT(
        "Snapshot API",
        "/api/cameras/snapshot/latest/"
    )
}


// =========================================
// INDIVIDUAL DIAGNOSTIC RESULT
// =========================================

data class DiagnosticResult(

    val check: DiagnosticCheck,

    val status: DiagnosticStatus =
        DiagnosticStatus.PENDING,

    val httpCode: Int? = null,

    val responseTimeMs: Long? = null,

    val message: String = "Waiting to run"
)


// =========================================
// COMPLETE DIAGNOSTIC REPORT
// =========================================

data class DiagnosticsReport(

    val results: List<DiagnosticResult> =
        DiagnosticCheck.entries.map {

            DiagnosticResult(check = it)
        },

    val isRunning: Boolean = false,

    val hasCompleted: Boolean = false,

    val completedAt: LocalDateTime? = null
) {

    val passedCount: Int
        get() = results.count {

            it.status == DiagnosticStatus.PASSED
        }

    val warningCount: Int
        get() = results.count {

            it.status == DiagnosticStatus.WARNING
        }

    val failedCount: Int
        get() = results.count {

            it.status == DiagnosticStatus.FAILED
        }

    val skippedCount: Int
        get() = results.count {

            it.status == DiagnosticStatus.SKIPPED
        }

    val completedCount: Int
        get() = results.count {

            it.status != DiagnosticStatus.PENDING &&
                    it.status != DiagnosticStatus.RUNNING
        }

    val totalChecks: Int
        get() = results.size

    val serverResponded: Boolean
        get() = results.any {

            it.httpCode != null
        }

    val authenticationPassed: Boolean
        get() = results.any {

            it.check == DiagnosticCheck.AUTHENTICATION &&
                    it.status == DiagnosticStatus.PASSED
        }

    val averageResponseTimeMs: Long?
        get() {

            val responseTimes = results
                .filter {

                    it.status == DiagnosticStatus.PASSED
                }
                .mapNotNull {

                    it.responseTimeMs
                }

            return if (responseTimes.isEmpty()) {

                null

            } else {

                responseTimes.average().toLong()
            }
        }
}


// =========================================
// CONNECTION DIAGNOSTICS REPOSITORY
// =========================================

class ConnectionDiagnosticsRepository(
    private val session: SmartZoneSession
) {

    companion object {

        private const val CHECK_TIMEOUT_MS = 10_000L
    }

    private val api =
        RetrofitClient.createApi(
            session.serverUrl
        )

    private val historyRepository =
        HistoryRepository(session)

    private val authorization =
        "Token ${session.securityKey.trim()}"


    // =====================================
    // RUN ALL DIAGNOSTICS
    // =====================================

    suspend fun runDiagnostics(
        onProgress: (DiagnosticsReport) -> Unit
    ): DiagnosticsReport {

        val results = DiagnosticCheck.entries
            .map {

                DiagnosticResult(check = it)
            }
            .toMutableList()

        fun publishProgress() {

            onProgress(
                DiagnosticsReport(
                    results = results.toList(),
                    isRunning = true
                )
            )
        }

        publishProgress()

        var stopRemainingChecks = false

        for (index in results.indices) {

            val check = results[index].check

            if (stopRemainingChecks) {

                results[index] = DiagnosticResult(
                    check = check,
                    status = DiagnosticStatus.SKIPPED,
                    message =
                        "Authentication check did not pass"
                )

                publishProgress()

                continue
            }

            results[index] = DiagnosticResult(
                check = check,
                status = DiagnosticStatus.RUNNING,
                message = "Checking service..."
            )

            publishProgress()

            val result = executeCheck(check)

            results[index] = result

            publishProgress()

            // Do not send further authenticated
            // requests if authentication fails.

            if (
                check == DiagnosticCheck.AUTHENTICATION &&
                result.status != DiagnosticStatus.PASSED
            ) {

                stopRemainingChecks = true
            }
        }

        return DiagnosticsReport(

            results = results.toList(),

            isRunning = false,

            hasCompleted = true,

            completedAt = LocalDateTime.now()

        ).also {

            onProgress(it)
        }
    }


    // =====================================
    // EXECUTE INDIVIDUAL CHECK
    // =====================================

    private suspend fun executeCheck(
        check: DiagnosticCheck
    ): DiagnosticResult {

        val startedAt =
            SystemClock.elapsedRealtime()

        return try {

            val result = withTimeoutOrNull(
                CHECK_TIMEOUT_MS
            ) {

                when (check) {

                    DiagnosticCheck.AUTHENTICATION -> {

                        val response =
                            api.verifySecurityKey(
                                authorization
                            )

                        evaluateResponse(
                            check = check,
                            response = response,
                            startedAt = startedAt
                        )
                    }

                    DiagnosticCheck.DASHBOARD -> {

                        val response =
                            api.getDashboard(
                                authorization
                            )

                        evaluateResponse(
                            check = check,
                            response = response,
                            startedAt = startedAt
                        )
                    }

                    DiagnosticCheck.CAMERA -> {

                        val response =
                            api.getCameraStatus(
                                authorization
                            )

                        evaluateResponse(
                            check = check,
                            response = response,
                            startedAt = startedAt
                        )
                    }

                    DiagnosticCheck.HISTORY -> {

                        checkHistory(startedAt)
                    }

                    DiagnosticCheck.SNAPSHOT -> {

                        val response =
                            api.getLatestSnapshot(
                                authorization
                            )

                        evaluateResponse(
                            check = check,
                            response = response,
                            startedAt = startedAt
                        )
                    }
                }
            }

            result ?: DiagnosticResult(

                check = check,

                status = DiagnosticStatus.FAILED,

                responseTimeMs =
                    elapsedTime(startedAt),

                message = "Request timed out"
            )

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            DiagnosticResult(

                check = check,

                status = DiagnosticStatus.FAILED,

                responseTimeMs =
                    elapsedTime(startedAt),

                message = getErrorMessage(e)
            )
        }
    }


    // =====================================
    // PAGINATED HISTORY CHECK
    // =====================================

    private suspend fun checkHistory(
        startedAt: Long
    ): DiagnosticResult {

        val check = DiagnosticCheck.HISTORY

        val response = historyRepository.getFirstPage(

            com.smartzone.data.model.HistoryQuery(

                page = 1,

                pageSize = 1,

                eventType = "ALL",

                sort = "newest",

                startDate = null,

                endDate = null
            )
        )

        return DiagnosticResult(

            check = check,

            status = DiagnosticStatus.PASSED,

            responseTimeMs =
                elapsedTime(startedAt),

            message = if (response.results.isEmpty()) {

                "History available · No events"

            } else {

                "Event history available"
            }
        )
    }


    // =====================================
    // EVALUATE HTTP RESPONSE
    // =====================================

    private fun evaluateResponse(
        check: DiagnosticCheck,
        response: Response<*>,
        startedAt: Long
    ): DiagnosticResult {

        val code = response.code()

        val elapsed = elapsedTime(startedAt)

        // Close any unused error response body.

        response.errorBody()?.close()

        if (code == 401 || code == 403) {

            return DiagnosticResult(

                check = check,

                status = DiagnosticStatus.FAILED,

                httpCode = code,

                responseTimeMs = elapsed,

                message =
                    "Authentication or access denied"
            )
        }

        // A missing snapshot does not necessarily
        // mean that the Django server is unavailable.

        if (
            check == DiagnosticCheck.SNAPSHOT &&
            code == 404
        ) {

            return DiagnosticResult(

                check = check,

                status = DiagnosticStatus.WARNING,

                httpCode = code,

                responseTimeMs = elapsed,

                message =
                    "Snapshot not found or not yet available"
            )
        }

        if (!response.isSuccessful) {

            return DiagnosticResult(

                check = check,

                status = DiagnosticStatus.FAILED,

                httpCode = code,

                responseTimeMs = elapsed,

                message = when {

                    code >= 500 ->
                        "Server-side error"

                    code == 404 ->
                        "API endpoint not found"

                    code in 300..399 ->
                        "Unexpected server redirect"

                    else ->
                        "HTTP request failed"
                }
            )
        }

        val body = response.body()

        if (body == null) {

            return DiagnosticResult(

                check = check,

                status = DiagnosticStatus.FAILED,

                httpCode = code,

                responseTimeMs = elapsed,

                message = "Empty server response"
            )
        }

        if (
            check == DiagnosticCheck.AUTHENTICATION &&
            (
                    body !is AuthResponse ||
                            !body.authenticated
                    )
        ) {

            return DiagnosticResult(

                check = check,

                status = DiagnosticStatus.FAILED,

                httpCode = code,

                responseTimeMs = elapsed,

                message =
                    "Account verification unsuccessful"
            )
        }

        return DiagnosticResult(

            check = check,

            status = DiagnosticStatus.PASSED,

            httpCode = code,

            responseTimeMs = elapsed,

            message = when (check) {

                DiagnosticCheck.AUTHENTICATION ->
                    "Security key verified"

                DiagnosticCheck.DASHBOARD ->
                    "Dashboard service available"

                DiagnosticCheck.CAMERA ->
                    "Camera status service available"

                DiagnosticCheck.HISTORY ->
                    "Event history available"

                DiagnosticCheck.SNAPSHOT ->
                    "Snapshot metadata available"
            }
        )
    }


    // =====================================
    // RESPONSE TIME
    // =====================================

    private fun elapsedTime(
        startedAt: Long
    ): Long {

        return (
                SystemClock.elapsedRealtime() -
                        startedAt
                ).coerceAtLeast(0L)
    }


    // =====================================
    // USER-FRIENDLY ERRORS
    // =====================================

    private fun getErrorMessage(
        error: Exception
    ): String {

        return when (error) {

            is SessionExpiredException ->

                "Authentication or access denied"

            is SocketTimeoutException ->

                "Server response timed out"

            is UnknownHostException ->

                "Unable to resolve server address"

            is ConnectException ->

                "Unable to connect to server"

            is SSLException ->

                "Secure connection failed"

            is IllegalArgumentException ->

                "Invalid server address or response"

            is IOException ->

                "Network or API request failed"

            else ->

                "Unable to complete API check"
        }
    }
}
