
package com.smartzone.data.repository

import com.smartzone.data.local.SmartZoneSession
import com.smartzone.data.model.HistoryQuery
import com.smartzone.data.model.MonitoringData
import com.smartzone.data.remote.RetrofitClient

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

import retrofit2.Response

import java.io.IOException


// =========================================
// SESSION EXPIRATION EXCEPTION
// =========================================

class SessionExpiredException :
    Exception("Your session is no longer authorized.")


// =========================================
// MONITORING REPOSITORY
// =========================================

class MonitoringRepository(

    private val session: SmartZoneSession

) {


    companion object {

        const val RECENT_EVENT_LIMIT = 5
    }


    // =====================================
    // API CLIENT
    // =====================================

    private val api = RetrofitClient.createApi(

        session.serverUrl
    )


    // =====================================
    // AUTHORIZATION
    // =====================================

    private val authorization =

        "Token ${session.securityKey}"


    // =====================================
    // PAGINATED HISTORY REPOSITORY
    // =====================================

    private val historyRepository =

        HistoryRepository(session)


    // =====================================
    // RESPONSE VALIDATION
    // =====================================

    private fun <T> requireBody(

        response: Response<T>

    ): T {

        if (

            response.code() == 401 ||

            response.code() == 403

        ) {

            throw SessionExpiredException()
        }

        if (!response.isSuccessful) {

            throw IOException(

                "Server error (${response.code()})"
            )
        }

        return response.body()

            ?: throw IOException(

                "Empty server response."
            )
    }


    // =====================================
    // GET MONITORING DATA
    // =====================================

    suspend fun getMonitoringData():

            MonitoringData = coroutineScope {


        // =================================
        // DASHBOARD STATISTICS
        // =================================

        val dashboardRequest = async {

            requireBody(

                api.getDashboard(
                    authorization
                )
            )
        }


        // =================================
        // CAMERA STATUS
        // =================================

        val cameraRequest = async {

            requireBody(

                api.getCameraStatus(
                    authorization
                )
            )
        }


        // =================================
        // LATEST CAMERA SNAPSHOT
        // =================================

        val snapshotRequest = async {

            val response =

                api.getLatestSnapshot(
                    authorization
                )

            if (response.code() == 404) {

                null

            } else {

                requireBody(response)
            }
        }


        // =================================
        // OPTIMIZED RECENT EVENTS
        // =================================

        val eventsRequest = async {

            val response =

                historyRepository.getFirstPage(

                    HistoryQuery(

                        page = 1,

                        pageSize = RECENT_EVENT_LIMIT,

                        eventType = "ALL",

                        sort = "newest",

                        startDate = null,

                        endDate = null
                    )
                )

            response.results

                .distinctBy { event ->

                    event.id
                }

                .take(RECENT_EVENT_LIMIT)
        }


        // =================================
        // COMBINE MONITORING DATA
        // =================================

        MonitoringData(

            dashboard =
                dashboardRequest.await(),

            camera =
                cameraRequest.await(),

            snapshot =
                snapshotRequest.await(),

            events =
                eventsRequest.await()
        )
    }
}
