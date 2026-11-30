
package com.smartzone.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope

import com.smartzone.data.local.SmartZoneSession

import com.smartzone.data.model.HistoryQuery
import com.smartzone.data.model.HistoryPageResponse
import com.smartzone.data.model.HistoryStatisticsResponse
import com.smartzone.data.model.SecurityEventResponse

import com.smartzone.data.repository.HistoryRepository
import com.smartzone.data.repository.SessionExpiredException

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId


// =========================================
// HISTORY UI STATE
// =========================================

data class HistoryUiState(

    val events: List<SecurityEventResponse> =
        emptyList(),

    val statistics: HistoryStatisticsResponse =
        HistoryStatisticsResponse(
            totalEvents = 0,
            zoneEntries = 0,
            zoneExits = 0
        ),

    val query: HistoryQuery =
        HistoryQuery(),

    val currentPage: Int = 0,

    val totalPages: Int = 0,

    val totalCount: Int = 0,

    val hasNext: Boolean = false,

    val isLoading: Boolean = false,

    val isRefreshing: Boolean = false,

    val isLoadingMore: Boolean = false,

    val hasLoadedOnce: Boolean = false,

    val errorMessage: String? = null,

    val loadMoreError: String? = null,

    val sessionExpired: Boolean = false,

    val lastUpdated: Instant? = null,

    val serverTimezone: String = "Asia/Seoul"

) {

    val loadedCount: Int
        get() = events.size

    val isEmpty: Boolean
        get() =
            hasLoadedOnce &&
                    events.isEmpty() &&
                    !isLoading &&
                    errorMessage == null

    val isBusy: Boolean
        get() =
            isLoading ||
                    isRefreshing ||
                    isLoadingMore

    val canLoadMore: Boolean
        get() =
            hasNext &&
                    !isBusy &&
                    !sessionExpired &&
                    errorMessage == null &&
                    loadMoreError == null
}


// =========================================
// HISTORY VIEW MODEL
// =========================================

class HistoryViewModel(

    session: SmartZoneSession

) : ViewModel() {


    // =====================================
    // REPOSITORY
    // =====================================

    private val repository =
        HistoryRepository(session)


    // =====================================
    // STATE FLOW
    // =====================================

    private val _uiState =
        MutableStateFlow(
            HistoryUiState()
        )

    val uiState: StateFlow<HistoryUiState> =
        _uiState.asStateFlow()


    // =====================================
    // REQUEST MANAGEMENT
    // =====================================

    private var requestJob: Job? = null

    private var requestGeneration = 0L

    private var lastPage: HistoryPageResponse? =
        null


    // =====================================
    // INITIAL LOAD
    // =====================================

    fun loadInitial() {

        val state = _uiState.value

        if (
            state.hasLoadedOnce ||
            state.isBusy ||
            state.sessionExpired
        ) {
            return
        }

        loadFirstPage(
            query = state.query,
            preserveExisting = false
        )
    }


    // =====================================
    // APPLY FILTERS
    // =====================================

    fun applyFilters(

        eventType: String = "ALL",

        sort: String = "newest",

        startDate: LocalDate? = null,

        endDate: LocalDate? = null

    ) {

        if (_uiState.value.sessionExpired) {
            return
        }

        val query = HistoryQuery(

            page = 1,

            pageSize =
                HistoryRepository.DEFAULT_PAGE_SIZE,

            eventType = eventType,

            sort = sort,

            startDate = startDate?.toString(),

            endDate = endDate?.toString()
        )

        setQuery(query)
    }


    // =====================================
    // SET QUERY
    // =====================================

    fun setQuery(query: HistoryQuery) {

        val state = _uiState.value

        if (state.sessionExpired) {
            return
        }

        val normalizedQuery =
            query.copy(page = 1)

        if (
            normalizedQuery == state.query &&
            (state.hasLoadedOnce || state.isBusy)
        ) {
            return
        }

        loadFirstPage(

            query = normalizedQuery,

            preserveExisting = false
        )
    }


    // =====================================
    // RESET FILTERS
    // =====================================

    fun resetFilters() {

        setQuery(
            HistoryQuery()
        )
    }


    // =====================================
    // REFRESH
    // =====================================

    fun refresh() {

        val state = _uiState.value

        if (state.sessionExpired) {
            return
        }

        if (
            state.isLoading ||
            state.isRefreshing
        ) {
            return
        }

        loadFirstPage(

            query = state.query,

            preserveExisting =
                state.hasLoadedOnce
        )
    }


    // =====================================
    // LOAD FIRST PAGE
    // =====================================

    private fun loadFirstPage(

        query: HistoryQuery,

        preserveExisting: Boolean

    ) {

        requestGeneration++

        val generation = requestGeneration

        requestJob?.cancel()

        val normalizedQuery =
            query.copy(page = 1)


        if (preserveExisting) {

            _uiState.update {

                it.copy(

                    query = normalizedQuery,

                    isLoading = false,

                    isRefreshing = true,

                    isLoadingMore = false,

                    errorMessage = null,

                    loadMoreError = null
                )
            }

        } else {

            lastPage = null

            val previousTimezone =
                _uiState.value.serverTimezone

            _uiState.value =
                HistoryUiState(

                    query = normalizedQuery,

                    isLoading = true,

                    serverTimezone =
                        previousTimezone
                )
        }


        requestJob = viewModelScope.launch {

            try {

                val response =
                    repository.getFirstPage(
                        normalizedQuery
                    )

                if (
                    generation != requestGeneration
                ) {
                    return@launch
                }

                lastPage = response

                _uiState.update {

                    it.copy(

                        events =
                            response.results
                                .distinctBy { event ->
                                    event.id
                                },

                        statistics =
                            response.statistics,

                        currentPage =
                            response.currentPage,

                        totalPages =
                            response.totalPages,

                        totalCount =
                            response.count,

                        hasNext =
                            response.hasNext,

                        hasLoadedOnce = true,

                        errorMessage = null,

                        loadMoreError = null,

                        lastUpdated = Instant.now(),

                        serverTimezone =
                            response.filters.timezone
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: SessionExpiredException) {

                if (
                    generation == requestGeneration
                ) {

                    handleSessionExpired()
                }

            } catch (e: Exception) {

                if (
                    generation == requestGeneration
                ) {

                    _uiState.update {

                        it.copy(

                            errorMessage =
                                getErrorMessage(e)
                        )
                    }
                }

            } finally {

                if (
                    generation == requestGeneration
                ) {

                    _uiState.update {

                        it.copy(

                            isLoading = false,

                            isRefreshing = false,

                            isLoadingMore = false
                        )
                    }
                }
            }
        }
    }


    // =====================================
    // LOAD NEXT PAGE
    // =====================================

    fun loadMore() {

        val state = _uiState.value

        if (!state.canLoadMore) {
            return
        }

        val currentResponse =
            lastPage ?: return

        if (!currentResponse.hasNext) {
            return
        }

        requestGeneration++

        val generation = requestGeneration

        requestJob?.cancel()

        val activeQuery = state.query


        _uiState.update {

            it.copy(

                isLoadingMore = true,

                loadMoreError = null
            )
        }


        requestJob = viewModelScope.launch {

            try {

                val response =
                    repository.getNextPage(

                        currentPage =
                            currentResponse,

                        query =
                            activeQuery
                    )

                if (
                    generation != requestGeneration
                ) {
                    return@launch
                }

                if (response == null) {

                    _uiState.update {

                        it.copy(
                            hasNext = false
                        )
                    }

                    return@launch
                }


                lastPage = response


                // =================================
                // MERGE WITHOUT DUPLICATE IDS
                // =================================

                _uiState.update { current ->

                    val mergedEvents =

                        (
                                current.events +
                                        response.results
                                ).distinctBy { event ->

                                event.id
                            }

                    current.copy(

                        events = mergedEvents,

                        statistics =
                            response.statistics,

                        currentPage =
                            response.currentPage,

                        totalPages =
                            response.totalPages,

                        totalCount =
                            response.count,

                        hasNext =
                            response.hasNext,

                        loadMoreError = null,

                        lastUpdated = Instant.now(),

                        serverTimezone =
                            response.filters.timezone
                    )
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: SessionExpiredException) {

                if (
                    generation == requestGeneration
                ) {

                    handleSessionExpired()
                }

            } catch (e: Exception) {

                if (
                    generation == requestGeneration
                ) {

                    _uiState.update {

                        it.copy(

                            loadMoreError =
                                getErrorMessage(e)
                        )
                    }
                }

            } finally {

                if (
                    generation == requestGeneration
                ) {

                    _uiState.update {

                        it.copy(

                            isLoadingMore = false
                        )
                    }
                }
            }
        }
    }


    // =====================================
    // RETRY FIRST PAGE
    // =====================================

    fun retry() {

        val state = _uiState.value

        if (
            state.isBusy ||
            state.sessionExpired
        ) {
            return
        }

        loadFirstPage(

            query = state.query,

            preserveExisting =
                state.hasLoadedOnce
        )
    }


    // =====================================
    // RETRY NEXT PAGE
    // =====================================

    fun retryLoadMore() {

        val state = _uiState.value

        if (
            state.isBusy ||
            state.sessionExpired ||
            !state.hasNext
        ) {
            return
        }

        _uiState.update {

            it.copy(
                loadMoreError = null
            )
        }

        loadMore()
    }


    // =====================================
    // SERVER TIMEZONE
    // =====================================

    fun getServerToday(): LocalDate {

        val zoneId = try {

            ZoneId.of(
                _uiState.value.serverTimezone
            )

        } catch (e: Exception) {

            ZoneId.of("Asia/Seoul")
        }

        return LocalDate.now(zoneId)
    }


    // =====================================
    // SESSION EXPIRED
    // =====================================

    private fun handleSessionExpired() {

        lastPage = null

        _uiState.value =
            HistoryUiState(

                sessionExpired = true,

                errorMessage =
                    "Your session has expired. " +
                            "Please sign in again."
            )
    }


    // =====================================
    // USER FRIENDLY ERROR MESSAGES
    // =====================================

    private fun getErrorMessage(
        error: Exception
    ): String {

        return when (error) {

            is java.net.SocketTimeoutException ->

                "The server took too long to respond."

            is java.net.UnknownHostException ->

                "Unable to connect to the server."

            is java.net.ConnectException ->

                "Unable to connect to the server."

            is IllegalArgumentException ->

                "Invalid history filter parameters."

            is java.io.IOException ->

                "Unable to retrieve history. " +
                        "Please try again."

            else ->

                "An unexpected history error occurred."
        }
    }


    // =====================================
    // CLEANUP
    // =====================================

    override fun onCleared() {

        requestGeneration++

        requestJob?.cancel()

        lastPage = null

        super.onCleared()
    }
}


// =========================================
// VIEW MODEL FACTORY
// =========================================

class HistoryViewModelFactory(

    private val session: SmartZoneSession

) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(

        modelClass: Class<T>

    ): T {

        if (
            modelClass.isAssignableFrom(
                HistoryViewModel::class.java
            )
        ) {

            @Suppress("UNCHECKED_CAST")

            return HistoryViewModel(
                session
            ) as T
        }

        throw IllegalArgumentException(
            "Unknown ViewModel class."
        )
    }
}
