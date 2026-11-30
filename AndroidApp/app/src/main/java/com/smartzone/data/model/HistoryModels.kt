
package com.smartzone.data.model

import com.google.gson.annotations.SerializedName


// =========================================
// PAGINATED HISTORY RESPONSE
// =========================================

data class HistoryPageResponse(

    val count: Int,

    @SerializedName("total_pages")
    val totalPages: Int,

    @SerializedName("current_page")
    val currentPage: Int,

    @SerializedName("page_size")
    val pageSize: Int,

    val next: String?,

    val previous: String?,

    @SerializedName("has_next")
    val hasNext: Boolean,

    @SerializedName("has_previous")
    val hasPrevious: Boolean,

    val results: List<SecurityEventResponse>,

    val statistics: HistoryStatisticsResponse,

    val filters: HistoryAppliedFiltersResponse
)


// =========================================
// HISTORY STATISTICS
// =========================================

data class HistoryStatisticsResponse(

    @SerializedName("total_events")
    val totalEvents: Int,

    @SerializedName("zone_entries")
    val zoneEntries: Int,

    @SerializedName("zone_exits")
    val zoneExits: Int
)


// =========================================
// SERVER APPLIED FILTERS
// =========================================

data class HistoryAppliedFiltersResponse(

    @SerializedName("event_type")
    val eventType: String,

    val sort: String,

    @SerializedName("start_date")
    val startDate: String?,

    @SerializedName("end_date")
    val endDate: String?,

    val timezone: String
)


// =========================================
// HISTORY REQUEST PARAMETERS
// =========================================

data class HistoryQuery(

    val page: Int = 1,

    val pageSize: Int = 20,

    val eventType: String = "ALL",

    val sort: String = "newest",

    val startDate: String? = null,

    val endDate: String? = null
)
