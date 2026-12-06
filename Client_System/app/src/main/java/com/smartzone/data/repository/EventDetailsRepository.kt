
package com.smartzone.data.repository

import com.smartzone.data.local.SmartZoneSession
import com.smartzone.data.model.SecurityEventResponse
import com.smartzone.data.remote.RetrofitClient

import java.io.IOException


// =========================================
// EVENT DETAILS EXCEPTIONS
// =========================================

class EventNotFoundException :

    IOException("The requested security event was not found.")


class InvalidEventResponseException :

    IOException("The server returned invalid event information.")


class EventDetailsHttpException(

    val statusCode: Int

) : IOException(

    "Unable to retrieve event details (HTTP $statusCode)."
)


// =========================================
// EVENT DETAILS REPOSITORY
// =========================================

class EventDetailsRepository(

    private val session: SmartZoneSession

) {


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
    // GET EVENT DETAILS
    // =====================================

    suspend fun getEventDetails(

        eventId: Int

    ): SecurityEventResponse {


        // =================================
        // VALIDATE DATABASE ID
        // =================================

        require(eventId > 0) {

            "Event database ID must be greater than zero."
        }


        // =================================
        // REQUEST EVENT DETAILS
        // =================================

        val response = api.getEventDetails(

            authorization = authorization,

            id = eventId
        )


        // =================================
        // HANDLE HTTP ERRORS
        // =================================

        when (response.code()) {

            401, 403 -> {

                throw SessionExpiredException()
            }

            404 -> {

                throw EventNotFoundException()
            }
        }


        if (!response.isSuccessful) {

            throw EventDetailsHttpException(

                statusCode = response.code()
            )
        }


        // =================================
        // VALIDATE RESPONSE BODY
        // =================================

        val event = response.body()

            ?: throw InvalidEventResponseException()


        // =================================
        // VERIFY EVENT IDENTITY
        // =================================

        if (event.id != eventId) {

            throw InvalidEventResponseException()
        }


        // =================================
        // RETURN EVENT INFORMATION
        // =================================

        return event
    }
}
