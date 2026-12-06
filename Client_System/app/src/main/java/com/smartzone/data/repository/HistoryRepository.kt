
package com.smartzone.data.repository

import com.smartzone.data.local.SmartZoneSession

import com.smartzone.data.model.HistoryPageResponse
import com.smartzone.data.model.HistoryQuery

import com.smartzone.data.remote.RetrofitClient

import java.io.IOException
import java.time.LocalDate


class HistoryRepository(

    private val session: SmartZoneSession

) {


    // =====================================
    // API CONFIGURATION
    // =====================================

    private val api =
        RetrofitClient.createApi(
            session.serverUrl
        )

    private val authorization =
        "Token ${session.securityKey}"


    companion object {

        const val DEFAULT_PAGE_SIZE = 20

        const val MAX_PAGE_SIZE = 100

        private val VALID_EVENT_TYPES = setOf(
            "ALL",
            "ZONE_ENTRY",
            "ZONE_EXIT"
        )

        private val VALID_SORT_ORDERS = setOf(
            "newest",
            "oldest"
        )
    }


    // =====================================
    // RETRIEVE HISTORY PAGE
    // =====================================

    suspend fun getHistoryPage(

        query: HistoryQuery = HistoryQuery()

    ): HistoryPageResponse {

        validateQuery(query)

        val response = api.getHistoryPage(

            authorization = authorization,

            page = query.page,

            pageSize = query.pageSize,

            eventType = query.eventType,

            sort = query.sort,

            startDate = query.startDate,

            endDate = query.endDate
        )


        // =================================
        // AUTHENTICATION ERROR
        // =================================

        if (
            response.code() == 401 ||
            response.code() == 403
        ) {

            throw SessionExpiredException()
        }


        // =================================
        // INVALID REQUEST
        // =================================

        if (response.code() == 400) {

            throw IOException(
                "Invalid history filter parameters."
            )
        }


        // =================================
        // PAGE NOT FOUND
        // =================================

        if (response.code() == 404) {

            throw IOException(
                "The requested history page is unavailable."
            )
        }


        // =================================
        // OTHER SERVER ERRORS
        // =================================

        if (!response.isSuccessful) {

            throw IOException(
                "History server error (${response.code()})"
            )
        }


        // =================================
        // VALIDATE RESPONSE BODY
        // =================================

        val body = response.body()

            ?: throw IOException(
                "Empty history response."
            )

        validateResponse(
            response = body,
            query = query
        )

        return body
    }


    // =====================================
    // RETRIEVE FIRST PAGE
    // =====================================

    suspend fun getFirstPage(

        query: HistoryQuery = HistoryQuery()

    ): HistoryPageResponse {

        return getHistoryPage(

            query.copy(
                page = 1
            )
        )
    }


    // =====================================
    // RETRIEVE NEXT PAGE
    // =====================================

    suspend fun getNextPage(

        currentPage: HistoryPageResponse,

        query: HistoryQuery

    ): HistoryPageResponse? {

        if (!currentPage.hasNext) {

            return null
        }

        return getHistoryPage(

            query.copy(

                page = currentPage.currentPage + 1
            )
        )
    }


    // =====================================
    // VALIDATE REQUEST PARAMETERS
    // =====================================

    private fun validateQuery(

        query: HistoryQuery

    ) {

        require(query.page >= 1) {

            "Page number must be at least 1."
        }

        require(
            query.pageSize in 1..MAX_PAGE_SIZE
        ) {

            "Page size must be between 1 and 100."
        }

        require(
            query.eventType in VALID_EVENT_TYPES
        ) {

            "Invalid event type."
        }

        require(
            query.sort in VALID_SORT_ORDERS
        ) {

            "Invalid history sort order."
        }


        val startDate = query.startDate?.let {

            parseQueryDate(it)
        }

        val endDate = query.endDate?.let {

            parseQueryDate(it)
        }


        if (
            startDate != null &&
            endDate != null
        ) {

            require(
                !startDate.isAfter(endDate)
            ) {

                "Start date cannot be after end date."
            }
        }
    }


    // =====================================
    // VALIDATE DATE FORMAT
    // =====================================

    private fun parseQueryDate(

        value: String

    ): LocalDate {

        require(
            value.matches(
                Regex("\\d{4}-\\d{2}-\\d{2}")
            )
        ) {

            "Date must use YYYY-MM-DD format."
        }

        return try {

            LocalDate.parse(value)

        } catch (e: Exception) {

            throw IllegalArgumentException(
                "Invalid history date.",
                e
            )
        }
    }


    // =====================================
    // VALIDATE PAGINATION RESPONSE
    // =====================================

    private fun validateResponse(

        response: HistoryPageResponse,

        query: HistoryQuery

    ) {

        if (
            response.count < 0 ||
            response.totalPages < 1 ||
            response.currentPage < 1 ||
            response.currentPage > response.totalPages ||
            response.pageSize !in 1..MAX_PAGE_SIZE
        ) {

            throw IOException(
                "Invalid pagination response."
            )
        }

        if (
            response.currentPage != query.page
        ) {

            throw IOException(
                "Unexpected history page received."
            )
        }

        if (
            response.pageSize != query.pageSize
        ) {

            throw IOException(
                "Unexpected history page size."
            )
        }

        if (
            response.results.size > response.pageSize
        ) {

            throw IOException(
                "Server returned too many history records."
            )
        }

        if (
            response.hasNext !=
            (response.currentPage < response.totalPages)
        ) {

            throw IOException(
                "Invalid next-page information."
            )
        }

        if (
            response.hasPrevious !=
            (response.currentPage > 1)
        ) {

            throw IOException(
                "Invalid previous-page information."
            )
        }
    }
}
