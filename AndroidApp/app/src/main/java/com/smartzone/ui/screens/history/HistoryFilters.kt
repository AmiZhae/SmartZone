
package com.smartzone.ui.screens.history

import com.smartzone.data.model.SecurityEventResponse
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId


// =========================================
// EVENT TYPE FILTER
// =========================================

enum class HistoryEventType(
    val label: String
) {
    ALL("All events"),
    ENTRY("Entries"),
    EXIT("Exits")
}


// =========================================
// DATE FILTER
// =========================================

enum class HistoryDateFilter(
    val label: String
) {
    ALL_TIME("All time"),
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    LAST_7_DAYS("Last 7 days"),
    LAST_30_DAYS("Last 30 days"),
    CUSTOM("Custom range")
}


// =========================================
// SORT ORDER
// =========================================

enum class HistorySortOrder(
    val label: String
) {
    NEWEST("Newest first"),
    OLDEST("Oldest first")
}


// =========================================
// FILTER STATE
// =========================================

data class HistoryFilterState(

    val eventType: HistoryEventType =
        HistoryEventType.ALL,

    val dateFilter: HistoryDateFilter =
        HistoryDateFilter.ALL_TIME,

    val sortOrder: HistorySortOrder =
        HistorySortOrder.NEWEST,

    val customStartDate: LocalDate? = null,

    val customEndDate: LocalDate? = null

) {

    val hasActiveFilters: Boolean
        get() =
            eventType != HistoryEventType.ALL ||
                    dateFilter != HistoryDateFilter.ALL_TIME ||
                    sortOrder != HistorySortOrder.NEWEST
}


// =========================================
// HISTORY FILTER ENGINE
// =========================================

object HistoryFilterEngine {

    fun applyFilters(
        events: List<SecurityEventResponse>,
        filters: HistoryFilterState,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<SecurityEventResponse> {

        val filteredEvents = events.filter { event ->

            matchesEventType(
                event,
                filters.eventType
            ) &&

                    matchesDate(
                        event = event,
                        filters = filters,
                        today = today,
                        zoneId = zoneId
                    )
        }

        // Invalid timestamps always appear last.

        val comparator =
            compareBy<SecurityEventResponse> {
                parseInstant(it.timestamp) == null
            }.then(

                when (filters.sortOrder) {

                    HistorySortOrder.NEWEST ->

                        compareByDescending<
                                SecurityEventResponse
                                > {
                            parseInstant(it.timestamp)
                        }.thenByDescending {
                            it.id
                        }

                    HistorySortOrder.OLDEST ->

                        compareBy<
                                SecurityEventResponse
                                > {
                            parseInstant(it.timestamp)
                        }.thenBy {
                            it.id
                        }
                }
            )

        return filteredEvents.sortedWith(comparator)
    }


    // =====================================
    // EVENT TYPE MATCHING
    // =====================================

    private fun matchesEventType(
        event: SecurityEventResponse,
        eventType: HistoryEventType
    ): Boolean {

        return when (eventType) {

            HistoryEventType.ALL ->
                true

            HistoryEventType.ENTRY ->
                event.eventType == "ZONE_ENTRY"

            HistoryEventType.EXIT ->
                event.eventType == "ZONE_EXIT"
        }
    }


    // =====================================
    // DATE MATCHING
    // =====================================

    private fun matchesDate(
        event: SecurityEventResponse,
        filters: HistoryFilterState,
        today: LocalDate,
        zoneId: ZoneId
    ): Boolean {

        if (
            filters.dateFilter ==
            HistoryDateFilter.ALL_TIME
        ) {
            return true
        }

        val eventDate = parseDate(
            timestamp = event.timestamp,
            zoneId = zoneId
        ) ?: return false

        return when (filters.dateFilter) {

            HistoryDateFilter.ALL_TIME ->
                true

            HistoryDateFilter.TODAY ->
                eventDate == today

            HistoryDateFilter.YESTERDAY ->
                eventDate == today.minusDays(1)

            HistoryDateFilter.LAST_7_DAYS ->

                !eventDate.isBefore(
                    today.minusDays(6)
                ) &&
                        !eventDate.isAfter(today)

            HistoryDateFilter.LAST_30_DAYS ->

                !eventDate.isBefore(
                    today.minusDays(29)
                ) &&
                        !eventDate.isAfter(today)

            HistoryDateFilter.CUSTOM -> {

                val start = filters.customStartDate
                val end = filters.customEndDate

                if (
                    start == null ||
                    end == null ||
                    start.isAfter(end)
                ) {
                    false
                } else {

                    !eventDate.isBefore(start) &&
                            !eventDate.isAfter(end)
                }
            }
        }
    }


    // =====================================
    // TIMESTAMP PARSING
    // =====================================

    fun parseInstant(
        timestamp: String
    ): Instant? {

        return try {

            OffsetDateTime.parse(timestamp)
                .toInstant()

        } catch (e: Exception) {

            null
        }
    }


    // =====================================
    // LOCAL DATE PARSING
    // =====================================

    fun parseDate(
        timestamp: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): LocalDate? {

        return try {

            OffsetDateTime.parse(timestamp)
                .atZoneSameInstant(zoneId)
                .toLocalDate()

        } catch (e: Exception) {

            null
        }
    }
}
