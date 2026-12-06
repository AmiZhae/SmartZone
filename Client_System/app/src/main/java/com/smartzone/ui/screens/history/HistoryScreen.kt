
package com.smartzone.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*

import androidx.compose.material3.*

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.smartzone.data.model.HistoryQuery
import com.smartzone.data.remote.EvidenceImageLoader

import com.smartzone.ui.theme.*

import com.smartzone.viewmodel.HistoryViewModel

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

import java.util.Locale


// =========================================
// HISTORY SCREEN
// =========================================

@Composable
fun HistoryScreen(

    historyViewModel: HistoryViewModel,
    imageLoader: EvidenceImageLoader,
    onEventClick: (Int) -> Unit = {}

) {

    val uiState by historyViewModel.uiState
        .collectAsStateWithLifecycle()

    val listState = rememberLazyListState()


    // =====================================
    // SAVED FILTER SELECTIONS
    // =====================================

    var eventTypeName by rememberSaveable {

        mutableStateOf(
            HistoryEventType.ALL.name
        )
    }

    var dateFilterName by rememberSaveable {

        mutableStateOf(
            HistoryDateFilter.ALL_TIME.name
        )
    }

    var sortOrderName by rememberSaveable {

        mutableStateOf(
            HistorySortOrder.NEWEST.name
        )
    }

    var customStartDateString by rememberSaveable {

        mutableStateOf<String?>(null)
    }

    var customEndDateString by rememberSaveable {

        mutableStateOf<String?>(null)
    }


    // =====================================
    // SERVER TIMEZONE
    // =====================================

    val serverZone = remember(
        uiState.serverTimezone
    ) {

        try {

            ZoneId.of(
                uiState.serverTimezone
            )

        } catch (e: Exception) {

            ZoneId.of("Asia/Seoul")
        }
    }

    var today by remember(serverZone) {

        mutableStateOf(
            LocalDate.now(serverZone)
        )
    }

    LaunchedEffect(serverZone) {

        while (true) {

            today = LocalDate.now(serverZone)

            delay(60_000L)
        }
    }


    // =====================================
    // CURRENT FILTER STATE
    // =====================================

    val filters = HistoryFilterState(

        eventType =
            HistoryEventType.valueOf(
                eventTypeName
            ),

        dateFilter =
            HistoryDateFilter.valueOf(
                dateFilterName
            ),

        sortOrder =
            HistorySortOrder.valueOf(
                sortOrderName
            ),

        customStartDate =
            customStartDateString?.let {

                LocalDate.parse(it)
            },

        customEndDate =
            customEndDateString?.let {

                LocalDate.parse(it)
            }
    )


    // =====================================
    // CONVERT FILTERS TO SERVER QUERY
    // =====================================

    val query = remember(
        filters,
        today
    ) {

        createHistoryQuery(
            filters = filters,
            today = today
        )
    }


    // =====================================
    // INITIAL LOAD AND FILTER CHANGES
    // =====================================

    LaunchedEffect(
        historyViewModel,
        query
    ) {

        val currentState =
            historyViewModel.uiState.value

        val queryChanged =
            currentState.query != query

        if (queryChanged) {

            historyViewModel.setQuery(query)

            listState.scrollToItem(0)

        } else if (
            !currentState.hasLoadedOnce &&
            !currentState.isBusy &&
            currentState.errorMessage == null
        ) {

            historyViewModel.loadInitial()
        }
    }


    // =====================================
    // INFINITE SCROLLING
    // =====================================

    LaunchedEffect(
        listState,
        historyViewModel,
        query
    ) {

        snapshotFlow {

            val layoutInfo =
                listState.layoutInfo

            val lastVisibleIndex =
                layoutInfo.visibleItemsInfo
                    .lastOrNull()
                    ?.index ?: -1

            val totalItems =
                layoutInfo.totalItemsCount

            val state = uiState

            val nearBottom =

                totalItems > 0 &&

                        lastVisibleIndex >=
                        (totalItems - 4)
                            .coerceAtLeast(0)

            nearBottom &&

                    state.canLoadMore &&

                    state.events.isNotEmpty() &&

                    state.query == query

        }.distinctUntilChanged()

            .collect { shouldLoadMore ->

                if (shouldLoadMore) {

                    historyViewModel.loadMore()
                }
            }
    }


    // =====================================
    // GROUP SERVER-SORTED EVENTS BY DATE
    // =====================================

    val groupedEvents = remember(
        uiState.events,
        serverZone
    ) {

        uiState.events.groupBy { event ->

            HistoryFilterEngine.parseDate(

                timestamp = event.timestamp,

                zoneId = serverZone
            )
        }
    }


    // =====================================
    // RESET FILTERS
    // =====================================

    val resetFilters: () -> Unit = {

        eventTypeName =
            HistoryEventType.ALL.name

        dateFilterName =
            HistoryDateFilter.ALL_TIME.name

        sortOrderName =
            HistorySortOrder.NEWEST.name

        customStartDateString = null

        customEndDateString = null
    }


    // =====================================
    // SCREEN CONTENT
    // =====================================

    LazyColumn(

        state = listState,

        modifier = Modifier

            .fillMaxSize()

            .background(
                SmartZoneBackground
            ),

        contentPadding = PaddingValues(

            start = 18.dp,

            end = 18.dp,

            top = 12.dp,

            bottom = 24.dp
        ),

        verticalArrangement =
            Arrangement.spacedBy(12.dp)

    ) {


        // =================================
        // SCREEN HEADER
        // =================================

        item(
            key = "history_header"
        ) {

            Row(

                modifier = Modifier.fillMaxWidth(),

                verticalAlignment =
                    Alignment.CenterVertically

            ) {

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(

                        text = "Event History",

                        color = SmartZoneTextPrimary,

                        fontSize = 24.sp,

                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(

                        text = "Review recorded security events",

                        color = SmartZoneTextSecondary,

                        fontSize = 12.sp
                    )
                }

                IconButton(

                    onClick = {
                        historyViewModel.refresh()
                    },

                    enabled =
                        !uiState.isLoading &&
                                !uiState.isRefreshing &&
                                !uiState.sessionExpired

                ) {

                    if (uiState.isRefreshing) {

                        CircularProgressIndicator(

                            modifier =
                                Modifier.size(20.dp),

                            color = SmartZonePrimary,

                            strokeWidth = 2.dp
                        )

                    } else {

                        Icon(

                            imageVector =
                                Icons.Default.Refresh,

                            contentDescription =
                                "Refresh history",

                            tint = SmartZonePrimary
                        )
                    }
                }
            }
        }


        // =================================
        // REFRESH INDICATOR
        // =================================

        if (uiState.isRefreshing) {

            item(
                key = "history_refreshing"
            ) {

                LinearProgressIndicator(

                    modifier =
                        Modifier.fillMaxWidth(),

                    color = SmartZonePrimary,

                    trackColor = SmartZoneBorder
                )
            }
        }


        // =================================
        // CONNECTION ERROR
        // =================================

        uiState.errorMessage?.let { message ->

            item(
                key = "history_connection_error"
            ) {

                HistoryConnectionNotice(

                    message = message,

                    hasExistingData =
                        uiState.hasLoadedOnce,

                    onRetry =
                        historyViewModel::retry,

                    isRetrying =
                        uiState.isBusy,

                    retryEnabled =
                        !uiState.sessionExpired
                )
            }
        }


        // =================================
        // SERVER STATISTICS
        // =================================

        item(
            key = "history_statistics"
        ) {

            Column {

                HistoryStatisticsCard(

                    statistics =
                        uiState.statistics,

                    dataAvailable =
                        uiState.hasLoadedOnce &&
                                uiState.query == query
                )

                if (
                    filters.eventType !=
                    HistoryEventType.ALL ||

                    filters.dateFilter !=
                    HistoryDateFilter.ALL_TIME
                ) {

                    Spacer(Modifier.height(7.dp))

                    Text(

                        text =
                            "Statistics for all matching records",

                        color = SmartZoneTextMuted,

                        fontSize = 11.sp
                    )
                }
            }
        }


        // =================================
        // FILTER BAR
        // =================================

        item(
            key = "history_filters"
        ) {

            HistoryFilterBar(

                filters = filters,

                onEventTypeChange = { type ->

                    eventTypeName = type.name
                },

                onDateFilterChange = { filter ->

                    dateFilterName = filter.name
                },

                onSortOrderChange = { order ->

                    sortOrderName = order.name
                },

                onCustomRangeChange = {
                        startDate,
                        endDate ->

                    customStartDateString =
                        startDate.toString()

                    customEndDateString =
                        endDate.toString()

                    dateFilterName =
                        HistoryDateFilter.CUSTOM.name
                },

                onResetFilters = resetFilters
            )
        }


        // =================================
        // EVENT LIST HEADER
        // =================================

        item(
            key = "history_list_header"
        ) {

            Row(

                modifier = Modifier.fillMaxWidth(),

                verticalAlignment =
                    Alignment.CenterVertically

            ) {

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(

                        text = "Security Events",

                        color = SmartZoneTextPrimary,

                        fontSize = 16.sp,

                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(

                        text = if (
                            uiState.hasLoadedOnce &&
                            uiState.query == query
                        ) {

                            "${uiState.loadedCount} of " +
                                    "${uiState.totalCount} loaded"

                        } else {

                            "Retrieving events..."
                        },

                        color = SmartZoneTextSecondary,

                        fontSize = 11.sp
                    )
                }

                Text(

                    text = filters.sortOrder.label,

                    color = SmartZoneTextMuted,

                    fontSize = 11.sp
                )
            }
        }


        // =================================
        // EVENT LIST STATES
        // =================================

        when {


            // -----------------------------
            // INITIAL LOADING
            // -----------------------------

            uiState.query != query ||

                    (
                            !uiState.hasLoadedOnce &&
                                    uiState.errorMessage == null
                            ) -> {

                item(
                    key = "history_loading"
                ) {

                    HistoryLoadingState()
                }
            }


            // -----------------------------
            // INITIAL REQUEST FAILED
            // -----------------------------

            !uiState.hasLoadedOnce &&
                    uiState.errorMessage != null -> {

                item(
                    key = "history_initial_error"
                ) {

                    HistoryEmptyState(

                        title =
                            "History unavailable",

                        message =
                            "Unable to retrieve security events.",

                        onAction =
                            historyViewModel::retry,

                        actionLabel = "Retry",

                        actionEnabled =
                            !uiState.isBusy &&
                                    !uiState.sessionExpired,

                        icon =
                            Icons.Default.Warning
                    )
                }
            }


            // -----------------------------
            // NO MATCHING EVENTS
            // -----------------------------

            uiState.events.isEmpty() -> {

                item(
                    key = "history_empty"
                ) {

                    if (filters.hasActiveFilters) {

                        HistoryEmptyState(

                            title =
                                "No matching events",

                            message =
                                "Try changing or resetting your filters.",

                            onAction = resetFilters,

                            actionLabel =
                                "Reset filters",

                            icon =
                                Icons.Default.FilterList
                        )

                    } else {

                        HistoryEmptyState(

                            title =
                                "No security events",

                            message =
                                "Recorded zone entry and exit events " +
                                        "will appear here.",

                            onAction =
                                historyViewModel::refresh,

                            actionLabel = "Refresh",

                            actionEnabled =
                                !uiState.isBusy,

                            icon =
                                Icons.Default.History
                        )
                    }
                }
            }


            // -----------------------------
            // DISPLAY EVENTS
            // -----------------------------

            else -> {

                groupedEvents.forEach {
                        (date, events) ->

                    item(

                        key =
                            "date_${date ?: "unknown"}"

                    ) {

                        HistoryDateHeader(

                            date = date,

                            today = today,

                            eventCount = events.size
                        )
                    }

                    items(

                        items = events,

                        key = { event ->

                            "event_${event.id}"
                        }

                    ) { event ->

                        HistoryEventCard(

                            event = event,
                            imageLoader = imageLoader,
                            onClick = {
                                onEventClick(event.id)
                            }
                        )
                    }
                }


                // =========================
                // PAGINATION FOOTER
                // =========================

                item(
                    key = "history_pagination_footer"
                ) {

                    HistoryPaginationFooter(

                        loadedCount =
                            uiState.loadedCount,

                        totalCount =
                            uiState.totalCount,

                        currentPage =
                            uiState.currentPage,

                        totalPages =
                            uiState.totalPages,

                        hasNext =
                            uiState.hasNext,

                        isLoadingMore =
                            uiState.isLoadingMore,

                        loadMoreError =
                            uiState.loadMoreError,

                        canLoadMore =
                            uiState.canLoadMore,

                        onLoadMore =
                            historyViewModel::loadMore,

                        onRetry =
                            historyViewModel::retryLoadMore
                    )
                }
            }
        }


        // =================================
        // LAST UPDATE
        // =================================

        uiState.lastUpdated?.let { updated ->

            item(
                key = "history_last_updated"
            ) {

                Column(

                    modifier =
                        Modifier.fillMaxWidth(),

                    horizontalAlignment =
                        Alignment.CenterHorizontally

                ) {

                    Text(

                        text =
                            if (uiState.errorMessage != null) {

                                "Last successful update: "

                            } else {

                                "Last updated: "

                            } + formatHistoryUpdate(
                                updated
                            ),

                        color = SmartZoneTextMuted,

                        fontSize = 11.sp
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(

                        text =
                            "Server timezone: " +
                                    uiState.serverTimezone,

                        color = SmartZoneTextMuted,

                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}


// =========================================
// CONVERT UI FILTERS TO API QUERY
// =========================================

private fun createHistoryQuery(

    filters: HistoryFilterState,

    today: LocalDate

): HistoryQuery {

    val eventType = when (
        filters.eventType
    ) {

        HistoryEventType.ALL ->
            "ALL"

        HistoryEventType.ENTRY ->
            "ZONE_ENTRY"

        HistoryEventType.EXIT ->
            "ZONE_EXIT"
    }

    val sort = when (
        filters.sortOrder
    ) {

        HistorySortOrder.NEWEST ->
            "newest"

        HistorySortOrder.OLDEST ->
            "oldest"
    }

    val dateRange: Pair<LocalDate?, LocalDate?> =

        when (filters.dateFilter) {

            HistoryDateFilter.ALL_TIME ->

                null to null

            HistoryDateFilter.TODAY ->

                today to today

            HistoryDateFilter.YESTERDAY ->

                today.minusDays(1) to
                        today.minusDays(1)

            HistoryDateFilter.LAST_7_DAYS ->

                today.minusDays(6) to today

            HistoryDateFilter.LAST_30_DAYS ->

                today.minusDays(29) to today

            HistoryDateFilter.CUSTOM ->

                filters.customStartDate to
                        filters.customEndDate
        }

    return HistoryQuery(

        page = 1,

        pageSize = 20,

        eventType = eventType,

        sort = sort,

        startDate =
            dateRange.first?.toString(),

        endDate =
            dateRange.second?.toString()
    )
}


// =========================================
// DATE GROUP HEADER
// =========================================

@Composable
private fun HistoryDateHeader(

    date: LocalDate?,

    today: LocalDate,

    eventCount: Int

) {

    val title = when (date) {

        null ->
            "Unknown date"

        today ->
            "Today"

        today.minusDays(1) ->
            "Yesterday"

        else ->

            date.format(

                DateTimeFormatter.ofPattern(

                    "EEEE, MMM dd, yyyy",

                    Locale.ENGLISH
                )
            )
    }

    Row(

        modifier = Modifier

            .fillMaxWidth()

            .padding(
                top = 8.dp,
                bottom = 2.dp
            ),

        verticalAlignment =
            Alignment.CenterVertically

    ) {

        Icon(

            imageVector =
                Icons.Default.CalendarToday,

            contentDescription = null,

            tint = SmartZonePrimary,

            modifier = Modifier.size(15.dp)
        )

        Spacer(Modifier.width(8.dp))

        Text(

            text = title,

            color = SmartZoneTextSecondary,

            fontSize = 12.sp,

            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.weight(1f))

        Text(

            text = "$eventCount loaded",

            color = SmartZoneTextMuted,

            fontSize = 11.sp
        )
    }
}


// =========================================
// PAGINATION FOOTER
// =========================================

@Composable
private fun HistoryPaginationFooter(

    loadedCount: Int,

    totalCount: Int,

    currentPage: Int,

    totalPages: Int,

    hasNext: Boolean,

    isLoadingMore: Boolean,

    loadMoreError: String?,

    canLoadMore: Boolean,

    onLoadMore: () -> Unit,

    onRetry: () -> Unit

) {

    val shape = RoundedCornerShape(16.dp)

    Surface(

        modifier = Modifier

            .fillMaxWidth()

            .border(

                width = 1.dp,

                color = SmartZoneBorder,

                shape = shape
            ),

        color = SmartZoneSurface,

        shape = shape

    ) {

        Column(

            modifier = Modifier.padding(16.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally

        ) {

            val progress =

                if (totalCount > 0) {

                    (
                            loadedCount.toFloat() /
                                    totalCount.toFloat()
                            ).coerceIn(0f, 1f)

                } else {

                    0f
                }

            Row(

                modifier = Modifier.fillMaxWidth(),

                verticalAlignment =
                    Alignment.CenterVertically

            ) {

                Text(

                    text =
                        "$loadedCount of $totalCount loaded",

                    color = SmartZoneTextSecondary,

                    fontSize = 11.sp
                )

                Spacer(Modifier.weight(1f))

                Text(

                    text =
                        "Page $currentPage / $totalPages",

                    color = SmartZoneTextMuted,

                    fontSize = 11.sp
                )
            }

            Spacer(Modifier.height(10.dp))

            LinearProgressIndicator(

                progress = { progress },

                modifier = Modifier

                    .fillMaxWidth()

                    .height(5.dp),

                color = SmartZonePrimary,

                trackColor = SmartZoneBorder
            )

            Spacer(Modifier.height(16.dp))

            when {


                // -------------------------
                // LOADING NEXT PAGE
                // -------------------------

                isLoadingMore -> {

                    CircularProgressIndicator(

                        modifier =
                            Modifier.size(24.dp),

                        color = SmartZonePrimary,

                        strokeWidth = 2.dp
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(

                        text =
                            "Loading more events...",

                        color = SmartZoneTextSecondary,

                        fontSize = 12.sp
                    )
                }


                // -------------------------
                // NEXT PAGE FAILED
                // -------------------------

                loadMoreError != null -> {

                    Icon(

                        imageVector =
                            Icons.Default.Warning,

                        contentDescription = null,

                        tint = SmartZoneWarning,

                        modifier = Modifier.size(26.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(

                        text = "Unable to load more events",

                        color = SmartZoneTextPrimary,

                        fontSize = 13.sp,

                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(

                        text = loadMoreError,

                        color = SmartZoneTextSecondary,

                        fontSize = 11.sp,

                        textAlign = TextAlign.Center
                    )

                    TextButton(

                        onClick = onRetry

                    ) {

                        Icon(

                            imageVector =
                                Icons.Default.Refresh,

                            contentDescription = null,

                            modifier =
                                Modifier.size(16.dp),

                            tint = SmartZonePrimary
                        )

                        Spacer(Modifier.width(6.dp))

                        Text(

                            text = "Retry",

                            color = SmartZonePrimary
                        )
                    }
                }


                // -------------------------
                // MORE PAGES AVAILABLE
                // -------------------------

                hasNext -> {

                    OutlinedButton(

                        onClick = onLoadMore,

                        enabled = canLoadMore,

                        modifier =
                            Modifier.fillMaxWidth(),

                        shape =
                            RoundedCornerShape(10.dp),

                        border =

                            androidx.compose.foundation
                                .BorderStroke(

                                    1.dp,

                                    SmartZoneBorder
                                )

                    ) {

                        Icon(

                            imageVector =
                                Icons.Default.ExpandMore,

                            contentDescription = null,

                            tint = SmartZonePrimary
                        )

                        Spacer(Modifier.width(7.dp))

                        Text(

                            text = "Load more events",

                            color = SmartZonePrimary,

                            fontSize = 12.sp
                        )
                    }

                    Spacer(Modifier.height(5.dp))

                    Text(

                        text =
                            "More events load automatically as you scroll",

                        color = SmartZoneTextMuted,

                        fontSize = 10.sp,

                        textAlign = TextAlign.Center
                    )
                }


                // -------------------------
                // FINAL PAGE
                // -------------------------

                else -> {

                    Icon(

                        imageVector =
                            Icons.Default.CheckCircle,

                        contentDescription = null,

                        tint = SmartZoneSuccess,

                        modifier = Modifier.size(26.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(

                        text = "End of history",

                        color = SmartZoneTextPrimary,

                        fontSize = 13.sp,

                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(

                        text =
                            if (loadedCount == totalCount) {

                                "All matching events have been loaded."

                            } else {

                                "Records may have changed. " +
                                        "Refresh to retrieve the latest history."
                            },

                        color = SmartZoneTextMuted,

                        fontSize = 11.sp,

                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}


// =========================================
// CONNECTION NOTICE
// =========================================

@Composable
private fun HistoryConnectionNotice(

    message: String,

    hasExistingData: Boolean,

    onRetry: () -> Unit,

    isRetrying: Boolean,

    retryEnabled: Boolean

) {

    val shape = RoundedCornerShape(12.dp)

    Surface(

        modifier = Modifier

            .fillMaxWidth()

            .border(

                width = 1.dp,

                color = SmartZoneWarning.copy(
                    alpha = 0.3f
                ),

                shape = shape
            ),

        color = SmartZoneWarning.copy(
            alpha = 0.07f
        ),

        shape = shape

    ) {

        Row(

            modifier = Modifier.padding(12.dp),

            verticalAlignment =
                Alignment.CenterVertically

        ) {

            Icon(

                imageVector =
                    Icons.Default.Warning,

                contentDescription = null,

                tint = SmartZoneWarning,

                modifier = Modifier.size(22.dp)
            )

            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(

                    text = message,

                    color = SmartZoneTextPrimary,

                    fontSize = 12.sp,

                    fontWeight = FontWeight.Medium
                )

                if (hasExistingData) {

                    Spacer(Modifier.height(4.dp))

                    Text(

                        text =
                            "Showing previously loaded records.",

                        color = SmartZoneTextSecondary,

                        fontSize = 11.sp
                    )
                }
            }

            TextButton(

                onClick = onRetry,

                enabled =
                    !isRetrying && retryEnabled

            ) {

                Text(

                    text = "Retry",

                    color = SmartZonePrimary,

                    fontSize = 12.sp
                )
            }
        }
    }
}


// =========================================
// INITIAL LOADING STATE
// =========================================

@Composable
private fun HistoryLoadingState() {

    Column(

        modifier = Modifier

            .fillMaxWidth()

            .padding(vertical = 45.dp),

        horizontalAlignment =
            Alignment.CenterHorizontally

    ) {

        CircularProgressIndicator(

            modifier = Modifier.size(32.dp),

            color = SmartZonePrimary,

            strokeWidth = 3.dp
        )

        Spacer(Modifier.height(14.dp))

        Text(

            text = "Loading security events...",

            color = SmartZoneTextSecondary,

            fontSize = 13.sp
        )
    }
}


// =========================================
// EMPTY STATE
// =========================================

@Composable
private fun HistoryEmptyState(

    title: String,

    message: String,

    onAction: () -> Unit,

    actionLabel: String,

    actionEnabled: Boolean = true,

    icon:
    androidx.compose.ui.graphics.vector.ImageVector

) {

    Column(

        modifier = Modifier

            .fillMaxWidth()

            .padding(

                horizontal = 16.dp,

                vertical = 36.dp
            ),

        horizontalAlignment =
            Alignment.CenterHorizontally

    ) {

        Box(

            modifier = Modifier

                .size(68.dp)

                .background(

                    color = SmartZoneSurface,

                    shape = RoundedCornerShape(
                        20.dp
                    )
                ),

            contentAlignment = Alignment.Center

        ) {

            Icon(

                imageVector = icon,

                contentDescription = null,

                tint = SmartZoneTextMuted,

                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(Modifier.height(16.dp))

        Text(

            text = title,

            color = SmartZoneTextPrimary,

            fontSize = 16.sp,

            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(8.dp))

        Text(

            text = message,

            color = SmartZoneTextSecondary,

            fontSize = 12.sp,

            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        OutlinedButton(

            onClick = onAction,

            enabled = actionEnabled,

            shape = RoundedCornerShape(10.dp)

        ) {

            Text(

                text = actionLabel,

                color = SmartZonePrimary
            )
        }
    }
}


// =========================================
// LAST UPDATE FORMATTER
// =========================================

private fun formatHistoryUpdate(

    timestamp: Instant

): String {

    return timestamp

        .atZone(
            ZoneId.systemDefault()
        )

        .format(

            DateTimeFormatter.ofPattern(

                "HH:mm:ss",

                Locale.ENGLISH
            )
        )
}
