
package com.smartzone.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope

import com.smartzone.data.local.SmartZoneSession
import com.smartzone.data.model.SecurityEventResponse

import com.smartzone.data.repository.EventDetailsRepository
import com.smartzone.data.repository.EventNotFoundException
import com.smartzone.data.repository.EventDetailsHttpException
import com.smartzone.data.repository.InvalidEventResponseException
import com.smartzone.data.repository.SessionExpiredException

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.Instant


// =========================================
// EVENT DETAILS UI STATE
// =========================================

data class EventDetailsUiState(

    val eventId: Int? = null,

    val event: SecurityEventResponse? = null,

    val isLoading: Boolean = false,

    val isRefreshing: Boolean = false,

    val hasLoadedOnce: Boolean = false,

    val isNotFound: Boolean = false,

    val errorMessage: String? = null,

    val sessionExpired: Boolean = false,

    val lastUpdated: Instant? = null

) {

    val isBusy: Boolean
        get() = isLoading || isRefreshing


    val hasEvent: Boolean
        get() = event != null


    val canRetry: Boolean
        get() = eventId != null &&
                !isBusy &&
                !sessionExpired &&
                errorMessage != null


    val hasEvidence: Boolean
        get() = !event?.imageUrl.isNullOrBlank()
}


// =========================================
// EVENT DETAILS VIEWMODEL
// =========================================

class EventDetailsViewModel(

    session: SmartZoneSession

) : ViewModel() {


    // =====================================
    // REPOSITORY
    // =====================================

    private val repository =
        EventDetailsRepository(session)


    // =====================================
    // UI STATE
    // =====================================

    private val _uiState =
        MutableStateFlow(EventDetailsUiState())


    val uiState: StateFlow<EventDetailsUiState> =
        _uiState.asStateFlow()


    // =====================================
    // REQUEST MANAGEMENT
    // =====================================

    private var requestJob: Job? = null

    private var requestGeneration = 0L


    // =====================================
    // LOAD SELECTED EVENT
    // =====================================

    fun loadEvent(eventId: Int) {

        val state = _uiState.value

        if (state.sessionExpired) {

            return
        }

        if (

            state.eventId == eventId &&

            (state.hasLoadedOnce || state.isBusy)

        ) {

            return
        }

        fetchEvent(

            eventId = eventId,

            preserveExisting = false
        )
    }


    // =====================================
    // REFRESH EVENT DETAILS
    // =====================================

    fun refresh() {

        val state = _uiState.value

        val eventId = state.eventId ?: return

        if (state.isBusy || state.sessionExpired) {

            return
        }

        fetchEvent(

            eventId = eventId,

            preserveExisting = state.hasEvent
        )
    }


    // =====================================
    // RETRY FAILED REQUEST
    // =====================================

    fun retry() {

        val state = _uiState.value

        val eventId = state.eventId ?: return

        if (!state.canRetry) {

            return
        }

        fetchEvent(

            eventId = eventId,

            preserveExisting = state.hasEvent
        )
    }


    // =====================================
    // FETCH EVENT FROM DJANGO
    // =====================================

    private fun fetchEvent(

        eventId: Int,

        preserveExisting: Boolean

    ) {


        // =================================
        // CANCEL PREVIOUS REQUEST
        // =================================

        requestGeneration++

        val generation = requestGeneration

        requestJob?.cancel()


        // =================================
        // VALIDATE EVENT ID
        // =================================

        if (eventId <= 0) {

            _uiState.value = EventDetailsUiState(

                eventId = eventId,

                errorMessage =
                    "Invalid security event ID."
            )

            return
        }


        // =================================
        // PREPARE LOADING STATE
        // =================================

        if (

            preserveExisting &&

            _uiState.value.eventId == eventId &&

            _uiState.value.hasEvent

        ) {

            _uiState.update {

                it.copy(

                    isLoading = false,

                    isRefreshing = true,

                    isNotFound = false,

                    errorMessage = null
                )
            }

        } else {

            _uiState.value = EventDetailsUiState(

                eventId = eventId,

                isLoading = true
            )
        }


        // =================================
        // EXECUTE API REQUEST
        // =================================

        requestJob = viewModelScope.launch {

            try {

                val event =
                    repository.getEventDetails(eventId)


                // =========================
                // IGNORE OUTDATED RESPONSE
                // =========================

                if (generation != requestGeneration) {

                    return@launch
                }


                // =========================
                // SUCCESS
                // =========================

                _uiState.update {

                    it.copy(

                        event = event,

                        hasLoadedOnce = true,

                        isNotFound = false,

                        errorMessage = null,

                        lastUpdated = Instant.now()
                    )
                }


            } catch (e: CancellationException) {

                throw e


            } catch (e: SessionExpiredException) {

                if (generation == requestGeneration) {

                    handleSessionExpired()
                }


            } catch (e: EventNotFoundException) {

                if (generation == requestGeneration) {

                    _uiState.update {

                        it.copy(

                            event = null,

                            hasLoadedOnce = true,

                            isNotFound = true,

                            lastUpdated = null,

                            errorMessage =
                                "This security event is no longer available."
                        )
                    }
                }


            } catch (e: Exception) {

                if (generation == requestGeneration) {

                    _uiState.update {

                        it.copy(

                            errorMessage = getErrorMessage(e)
                        )
                    }
                }


            } finally {

                if (generation == requestGeneration) {

                    _uiState.update {

                        it.copy(

                            isLoading = false,

                            isRefreshing = false
                        )
                    }
                }
            }
        }
    }


    // =====================================
    // SESSION EXPIRATION
    // =====================================

    private fun handleSessionExpired() {

        _uiState.value = EventDetailsUiState(

            sessionExpired = true,

            errorMessage =
                "Your session has expired. Please sign in again."
        )
    }


    // =====================================
    // USER-FRIENDLY ERROR MESSAGES
    // =====================================

    private fun getErrorMessage(

        error: Exception

    ): String {

        return when (error) {

            is SocketTimeoutException ->

                "The server took too long to respond. Please try again."


            is UnknownHostException,

            is ConnectException ->

                "Unable to connect to the server. Check your connection."


            is InvalidEventResponseException ->

                "The server returned invalid event information."


            is EventDetailsHttpException ->

                if (error.statusCode >= 500) {

                    "The server is temporarily unavailable. Please try again."

                } else {

                    "Unable to retrieve event details (HTTP ${error.statusCode})."
                }


            is IllegalArgumentException ->

                "Invalid security event ID."


            is IOException ->

                "Unable to retrieve event details. Please try again."


            else ->

                "An unexpected error occurred while loading the event."
        }
    }


    // =====================================
    // CLEAR SELECTED EVENT
    // =====================================

    fun clearEvent() {

        requestGeneration++

        requestJob?.cancel()

        requestJob = null

        val expired = _uiState.value.sessionExpired

        _uiState.value = EventDetailsUiState(

            sessionExpired = expired,

            errorMessage = if (expired) {

                "Your session has expired. Please sign in again."

            } else {

                null
            }
        )
    }


    // =====================================
    // VIEWMODEL CLEANUP
    // =====================================

    override fun onCleared() {

        requestGeneration++

        requestJob?.cancel()

        requestJob = null

        super.onCleared()
    }
}


// =========================================
// VIEWMODEL FACTORY
// =========================================

class EventDetailsViewModelFactory(

    private val session: SmartZoneSession

) : ViewModelProvider.Factory {


    override fun <T : ViewModel> create(

        modelClass: Class<T>

    ): T {

        if (

            modelClass.isAssignableFrom(

                EventDetailsViewModel::class.java
            )

        ) {

            @Suppress("UNCHECKED_CAST")

            return EventDetailsViewModel(session) as T
        }

        throw IllegalArgumentException(

            "Unknown ViewModel class."
        )
    }
}
