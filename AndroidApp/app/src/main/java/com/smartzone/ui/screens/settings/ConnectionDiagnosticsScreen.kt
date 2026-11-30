
package com.smartzone.ui.screens.settings

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*

import androidx.compose.runtime.*

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.smartzone.data.local.SmartZoneSession

import com.smartzone.data.repository.ConnectionDiagnosticsRepository
import com.smartzone.data.repository.DiagnosticCheck
import com.smartzone.data.repository.DiagnosticResult
import com.smartzone.data.repository.DiagnosticStatus
import com.smartzone.data.repository.DiagnosticsReport

import com.smartzone.ui.theme.*

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

import java.time.format.DateTimeFormatter
import java.util.Locale


// =========================================
// CONNECTION DIAGNOSTICS SCREEN
// =========================================

@Composable
fun ConnectionDiagnosticsScreen(
    session: SmartZoneSession,
    onBack: () -> Unit
) {

    var report by remember(session) {

        mutableStateOf(
            DiagnosticsReport()
        )
    }

    var screenError by remember(session) {

        mutableStateOf<String?>(null)
    }

    val coroutineScope =
        rememberCoroutineScope()

    val currentOnBack by rememberUpdatedState(
        onBack
    )

    BackHandler {

        currentOnBack()
    }


    // =====================================
    // RUN DIAGNOSTICS
    // =====================================

    fun runDiagnostics() {

        if (report.isRunning) return

        screenError = null

        report = DiagnosticsReport(
            isRunning = true
        )

        coroutineScope.launch {

            try {

                val repository =
                    ConnectionDiagnosticsRepository(
                        session
                    )

                report = repository.runDiagnostics {

                        progress ->

                    report = progress
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                report = report.copy(
                    isRunning = false
                )

                screenError =
                    "Unable to start connection diagnostics. " +
                            "Check your server configuration."
            }
        }
    }


    // =====================================
    // SCREEN CONTENT
    // =====================================

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SmartZoneBackground)
    ) {

        DiagnosticsHeader(
            onBack = currentOnBack
        )

        HorizontalDivider(
            color = SmartZoneBorder
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(
                    rememberScrollState()
                )
                .padding(18.dp),
            verticalArrangement =
                Arrangement.spacedBy(20.dp)
        ) {

            DiagnosticsSummaryCard(
                serverUrl = session.serverUrl,
                report = report
            )

            if (report.isRunning) {

                DiagnosticsProgressCard(
                    report = report
                )
            }

            screenError?.let {

                DiagnosticsErrorCard(
                    message = it
                )
            }

            DiagnosticsResultsCard(
                results = report.results
            )

            DiagnosticsInformationCard()

            DiagnosticsRunButton(

                isRunning = report.isRunning,

                hasCompleted = report.hasCompleted,

                onClick = {

                    runDiagnostics()
                }
            )

            DiagnosticsFooter(
                report = report
            )

            Spacer(Modifier.height(8.dp))
        }
    }
}


// =========================================
// SCREEN HEADER
// =========================================

@Composable
private fun DiagnosticsHeader(
    onBack: () -> Unit
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 8.dp,
                vertical = 10.dp
            ),
        verticalAlignment =
            Alignment.CenterVertically
    ) {

        IconButton(
            onClick = onBack
        ) {

            Icon(
                imageVector = Icons.Default.ArrowBack,
                contentDescription = "Back to Settings",
                tint = SmartZonePrimary
            )
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = "Connection Diagnostics",
                color = SmartZoneTextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = "SmartZone server health",
                color = SmartZoneTextSecondary,
                fontSize = 11.sp
            )
        }

        Icon(
            imageVector = Icons.Default.NetworkCheck,
            contentDescription = null,
            tint = SmartZonePrimary,
            modifier = Modifier
                .padding(end = 10.dp)
                .size(26.dp)
        )
    }
}


// =========================================
// SUMMARY CARD
// =========================================

@Composable
private fun DiagnosticsSummaryCard(
    serverUrl: String,
    report: DiagnosticsReport
) {

    val statusColor = when {

        report.isRunning ->
            SmartZonePrimary

        !report.hasCompleted ->
            SmartZoneTextMuted

        !report.authenticationPassed ->
            SmartZoneDanger

        report.failedCount > 0 ->
            SmartZoneDanger

        report.warningCount > 0 ->
            SmartZoneWarning

        else ->
            SmartZoneSuccess
    }

    val statusTitle = when {

        report.isRunning ->
            "Checking server..."

        !report.hasCompleted ->
            "Ready to diagnose"

        !report.serverResponded ->
            "Server not verified"

        !report.authenticationPassed ->
            "Authentication failed"

        report.failedCount > 0 ->
            "Some services failed"

        report.warningCount > 0 ->
            "Available with warnings"

        else ->
            "All services available"
    }

    val statusDescription = when {

        report.isRunning ->
            "Testing authenticated API endpoints"

        !report.hasCompleted ->
            "Run diagnostics to check your connection"

        !report.serverResponded ->
            "No valid HTTP response was recorded"

        !report.authenticationPassed ->
            "Unable to verify your current session"

        report.failedCount > 0 ->
            "Review the failed checks below"

        report.warningCount > 0 ->
            "Some resources may not be available"

        else ->
            "All diagnostic checks passed"
    }

    val statusIcon = when {

        report.isRunning ->
            Icons.Default.Sync

        !report.hasCompleted ->
            Icons.Default.NetworkCheck

        !report.authenticationPassed ->
            Icons.Default.Lock

        report.failedCount > 0 ->
            Icons.Default.Error

        report.warningCount > 0 ->
            Icons.Default.Warning

        else ->
            Icons.Default.CheckCircle
    }

    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                SmartZoneBorder,
                shape
            ),
        shape = shape,
        color = SmartZoneSurface
    ) {

        Column(
            modifier = Modifier.padding(18.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(
                            statusColor.copy(
                                alpha = 0.12f
                            ),
                            CircleShape
                        ),
                    contentAlignment =
                        Alignment.Center
                ) {

                    if (report.isRunning) {

                        CircularProgressIndicator(
                            modifier =
                                Modifier.size(27.dp),
                            color = statusColor,
                            strokeWidth = 2.dp
                        )

                    } else {

                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusColor,
                            modifier =
                                Modifier.size(29.dp)
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = statusTitle,
                        color = statusColor,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = statusDescription,
                        color = SmartZoneTextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(
                    vertical = 18.dp
                ),
                color = SmartZoneBorder
            )

            Text(
                text = "SERVER ADDRESS",
                color = SmartZoneTextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(7.dp))

            Text(
                text = serverUrl,
                color = SmartZonePrimary,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                DiagnosticMetricCard(

                    label = "Passed checks",

                    value =
                        "${report.passedCount}/${report.totalChecks}",

                    valueColor =
                        SmartZoneSuccess,

                    modifier = Modifier.weight(1f)
                )

                DiagnosticMetricCard(

                    label = "Average response",

                    value =
                        report.averageResponseTimeMs
                            ?.let { "$it ms" }
                            ?: "—",

                    valueColor =
                        SmartZonePrimary,

                    modifier = Modifier.weight(1f)
                )
            }

            if (report.hasCompleted) {

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.SpaceBetween
                ) {

                    Text(
                        text =
                            "${report.warningCount} warnings",
                        color = SmartZoneWarning,
                        fontSize = 11.sp
                    )

                    Text(
                        text =
                            "${report.failedCount} failed",
                        color = SmartZoneDanger,
                        fontSize = 11.sp
                    )

                    Text(
                        text =
                            "${report.skippedCount} skipped",
                        color = SmartZoneTextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}


// =========================================
// METRIC CARD
// =========================================

@Composable
private fun DiagnosticMetricCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {

    Surface(
        modifier = modifier,
        color = SmartZoneBackground,
        shape = RoundedCornerShape(12.dp)
    ) {

        Column(
            modifier = Modifier.padding(12.dp)
        ) {

            Text(
                text = label,
                color = SmartZoneTextSecondary,
                fontSize = 10.sp
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = value,
                color = valueColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}


// =========================================
// DIAGNOSTIC PROGRESS
// =========================================

@Composable
private fun DiagnosticsProgressCard(
    report: DiagnosticsReport
) {

    val progress = if (report.totalChecks > 0) {

        report.completedCount.toFloat() /
                report.totalChecks.toFloat()

    } else {

        0f
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZoneSurface,
        shape = RoundedCornerShape(14.dp)
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.SpaceBetween
            ) {

                Text(
                    text = "Running diagnostics",
                    color = SmartZoneTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text =
                        "${report.completedCount}/${report.totalChecks}",
                    color = SmartZonePrimary,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = {
                    progress.coerceIn(0f, 1f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
                color = SmartZonePrimary,
                trackColor = SmartZoneBorder
            )
        }
    }
}


// =========================================
// RESULTS CARD
// =========================================

@Composable
private fun DiagnosticsResultsCard(
    results: List<DiagnosticResult>
) {

    Column {

        Text(
            text = "API HEALTH CHECKS",
            color = SmartZoneTextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(
                start = 4.dp,
                bottom = 10.dp
            )
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SmartZoneSurface,
            shape = RoundedCornerShape(16.dp)
        ) {

            Column(
                modifier = Modifier.padding(
                    horizontal = 14.dp
                )
            ) {

                results.forEachIndexed {

                        index, result ->

                    DiagnosticResultRow(
                        result = result
                    )

                    if (index < results.lastIndex) {

                        HorizontalDivider(
                            color = SmartZoneBorder,
                            modifier =
                                Modifier.padding(
                                    start = 50.dp
                                )
                        )
                    }
                }
            }
        }
    }
}


// =========================================
// INDIVIDUAL RESULT ROW
// =========================================

@Composable
private fun DiagnosticResultRow(
    result: DiagnosticResult
) {

    val serviceIcon: ImageVector =
        when (result.check) {

            DiagnosticCheck.AUTHENTICATION ->
                Icons.Default.VerifiedUser

            DiagnosticCheck.DASHBOARD ->
                Icons.Default.Dashboard

            DiagnosticCheck.CAMERA ->
                Icons.Default.Videocam

            DiagnosticCheck.HISTORY ->
                Icons.Default.History

            DiagnosticCheck.SNAPSHOT ->
                Icons.Default.Image
        }

    val statusColor = when (result.status) {

        DiagnosticStatus.PASSED ->
            SmartZoneSuccess

        DiagnosticStatus.WARNING ->
            SmartZoneWarning

        DiagnosticStatus.FAILED ->
            SmartZoneDanger

        DiagnosticStatus.RUNNING ->
            SmartZonePrimary

        DiagnosticStatus.PENDING,
        DiagnosticStatus.SKIPPED ->
            SmartZoneTextMuted
    }

    val statusIcon = when (result.status) {

        DiagnosticStatus.PASSED ->
            Icons.Default.CheckCircle

        DiagnosticStatus.WARNING ->
            Icons.Default.Warning

        DiagnosticStatus.FAILED ->
            Icons.Default.Error

        DiagnosticStatus.RUNNING ->
            Icons.Default.Sync

        DiagnosticStatus.PENDING ->
            Icons.Default.RadioButtonUnchecked

        DiagnosticStatus.SKIPPED ->
            Icons.Default.RemoveCircleOutline
    }

    val statusLabel = when (result.status) {

        DiagnosticStatus.PASSED -> "Passed"

        DiagnosticStatus.WARNING -> "Warning"

        DiagnosticStatus.FAILED -> "Failed"

        DiagnosticStatus.RUNNING -> "Testing"

        DiagnosticStatus.PENDING -> "Pending"

        DiagnosticStatus.SKIPPED -> "Skipped"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        verticalAlignment =
            Alignment.CenterVertically
    ) {

        Box(
            modifier = Modifier
                .size(38.dp)
                .background(
                    SmartZonePrimary.copy(
                        alpha = 0.08f
                    ),
                    RoundedCornerShape(10.dp)
                ),
            contentAlignment =
                Alignment.Center
        ) {

            Icon(
                imageVector = serviceIcon,
                contentDescription = null,
                tint = SmartZonePrimary,
                modifier = Modifier.size(21.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = result.check.title,
                color = SmartZoneTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = result.check.endpoint,
                color = SmartZoneTextMuted,
                fontSize = 10.sp
            )

            Spacer(Modifier.height(5.dp))

            Text(
                text = result.message,
                color = statusColor,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )

            val responseDetails =
                listOfNotNull(

                    result.httpCode?.let {
                        "HTTP $it"
                    },

                    result.responseTimeMs?.let {
                        "$it ms"
                    }
                ).joinToString(" • ")

            if (responseDetails.isNotBlank()) {

                Spacer(Modifier.height(4.dp))

                Text(
                    text = responseDetails,
                    color = SmartZoneTextSecondary,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(
            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {

            if (
                result.status ==
                DiagnosticStatus.RUNNING
            ) {

                CircularProgressIndicator(
                    modifier = Modifier.size(21.dp),
                    color = statusColor,
                    strokeWidth = 2.dp
                )

            } else {

                Icon(
                    imageVector = statusIcon,
                    contentDescription = statusLabel,
                    tint = statusColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.height(5.dp))

            Text(
                text = statusLabel,
                color = statusColor,
                fontSize = 10.sp
            )
        }
    }
}


// =========================================
// INFORMATION CARD
// =========================================

@Composable
private fun DiagnosticsInformationCard() {

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZonePrimary.copy(
            alpha = 0.06f
        ),
        shape = RoundedCornerShape(12.dp)
    ) {

        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment =
                Alignment.Top
        ) {

            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = SmartZonePrimary,
                modifier = Modifier.size(19.dp)
            )

            Spacer(Modifier.width(10.dp))

            Column {

                Text(
                    text = "About these checks",
                    color = SmartZonePrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text =
                        "Diagnostics check server API availability. " +
                                "A camera may be offline even when its API " +
                                "is responding successfully. Response times " +
                                "include network and request processing time.",
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}


// =========================================
// ERROR CARD
// =========================================

@Composable
private fun DiagnosticsErrorCard(
    message: String
) {

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZoneDanger.copy(
            alpha = 0.08f
        ),
        shape = RoundedCornerShape(12.dp)
    ) {

        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                tint = SmartZoneDanger
            )

            Spacer(Modifier.width(10.dp))

            Text(
                text = message,
                color = SmartZoneDanger,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}


// =========================================
// RUN DIAGNOSTICS BUTTON
// =========================================

@Composable
private fun DiagnosticsRunButton(
    isRunning: Boolean,
    hasCompleted: Boolean,
    onClick: () -> Unit
) {

    Button(
        onClick = onClick,
        enabled = !isRunning,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SmartZonePrimary,
            contentColor = SmartZoneBackground
        )
    ) {

        if (isRunning) {

            CircularProgressIndicator(
                modifier = Modifier.size(19.dp),
                strokeWidth = 2.dp,
                color = SmartZoneTextMuted
            )

        } else {

            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(21.dp)
            )
        }

        Spacer(Modifier.width(10.dp))

        Text(
            text = when {

                isRunning ->
                    "Running Diagnostics..."

                hasCompleted ->
                    "Run Diagnostics Again"

                else ->
                    "Run Diagnostics"
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}


// =========================================
// DIAGNOSTICS FOOTER
// =========================================

@Composable
private fun DiagnosticsFooter(
    report: DiagnosticsReport
) {

    val formatter = DateTimeFormatter.ofPattern(
        "dd MMM yyyy · HH:mm:ss",
        Locale.ENGLISH
    )

    val lastTested =
        report.completedAt?.format(formatter)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment =
            Alignment.CenterHorizontally
    ) {

        Text(
            text = if (lastTested != null) {

                "Last tested: $lastTested"

            } else {

                "No diagnostics performed yet"
            },
            color = SmartZoneTextMuted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = "SmartZone AI · Connection Diagnostics",
            color = SmartZoneTextMuted,
            fontSize = 10.sp
        )
    }
}
