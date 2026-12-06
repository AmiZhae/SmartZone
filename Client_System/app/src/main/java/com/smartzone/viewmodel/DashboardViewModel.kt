package com.smartzone.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smartzone.data.local.SmartZoneSession
import com.smartzone.data.model.CameraSnapshotResponse
import com.smartzone.data.model.CameraStatusResponse
import com.smartzone.data.model.DashboardResponse
import com.smartzone.data.model.SecurityEventResponse
import com.smartzone.data.remote.RetrofitClient
import com.smartzone.data.repository.MonitoringRepository
import com.smartzone.data.repository.SessionExpiredException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class DashboardUiState(

    val isLoading: Boolean = true,

    val isRefreshing: Boolean = false,

    val dashboard: DashboardResponse? = null,

    val camera: CameraStatusResponse? = null,

    val snapshot: CameraSnapshotResponse? = null,

    val snapshotBitmap: Bitmap? = null,

    val events: List<SecurityEventResponse> =
        emptyList(),

    val errorMessage: String? = null,

    val snapshotError: String? = null,

    val lastUpdated: String? = null,

    val sessionExpired: Boolean = false,

    val isConnected: Boolean = false,

    val hasLoadedOnce: Boolean = false,

    val isSnapshotStale: Boolean = false
)

class DashboardViewModel(
    private val session: SmartZoneSession
) : ViewModel() {

    private val repository =
        MonitoringRepository(session)

    private val refreshMutex = Mutex()

    private val timeFormatter =
        DateTimeFormatter.ofPattern("HH:mm:ss")

    private val _uiState = MutableStateFlow(
        DashboardUiState()
    )

    val uiState = _uiState.asStateFlow()

    // Manual refresh triggered by the user.
    fun refresh() {

        viewModelScope.launch {
            refreshData(manual = true)
        }
    }

    // Automatic polling uses silent refresh by default.
    suspend fun refreshData(
        manual: Boolean = false
    ) {

        if (_uiState.value.sessionExpired) return

        if (!refreshMutex.tryLock()) return

        try {

            // Never display a full-screen loading indicator
            // during an automatic background refresh.
            if (manual) {

                _uiState.update {
                    it.copy(
                        isRefreshing = true
                    )
                }
            }

            // Fetch monitoring information.
            val data = repository.getMonitoringData()

            // Publish statistics immediately.
            // Do not wait for the snapshot image.
            _uiState.update {

                it.copy(

                    isLoading = false,

                    dashboard = data.dashboard,

                    camera = data.camera,

                    events = data.events,

                    isConnected = true,

                    hasLoadedOnce = true,

                    errorMessage = null,

                    lastUpdated = LocalTime.now()
                        .format(timeFormatter)
                )
            }

            // Update the camera independently from
            // the dashboard statistics.
            updateSnapshot(data.snapshot)

        } catch (e: CancellationException) {

            throw e

        } catch (e: SessionExpiredException) {

            _uiState.value = DashboardUiState(

                isLoading = false,

                sessionExpired = true,

                isConnected = false,

                errorMessage = e.message
            )

        } catch (e: Exception) {

            // Preserve the existing dashboard data,
            // events and camera image on network failure.
            _uiState.update {

                it.copy(

                    isLoading = false,

                    isConnected = false,

                    isSnapshotStale =
                        it.snapshotBitmap != null,

                    errorMessage = if (
                        it.hasLoadedOnce
                    ) {
                        "Connection interrupted. " +
                                "Showing last available data."
                    } else {
                        "Unable to connect to the server."
                    }
                )
            }

        } finally {

            _uiState.update {

                it.copy(
                    isRefreshing = false
                )
            }

            refreshMutex.unlock()
        }
    }

    private suspend fun updateSnapshot(
        latestSnapshot: CameraSnapshotResponse?
    ) {

        val oldState = _uiState.value

        // Retain the previous image when a new
        // snapshot is unavailable.
        if (latestSnapshot == null) {

            _uiState.update {

                it.copy(

                    isSnapshotStale =
                        it.snapshotBitmap != null,

                    snapshotError =
                        "Camera snapshot unavailable."
                )
            }

            return
        }

        val snapshotChanged =

            latestSnapshot.capturedAt !=
                    oldState.snapshot?.capturedAt ||

                    latestSnapshot.imageUrl !=
                    oldState.snapshot?.imageUrl

        val shouldDownload =

            snapshotChanged ||

                    oldState.snapshotBitmap == null ||

                    oldState.isSnapshotStale

        // Avoid downloading an image that
        // is already displayed successfully.
        if (!shouldDownload) {

            _uiState.update {

                it.copy(

                    snapshotError = null,

                    isSnapshotStale = false
                )
            }

            return
        }

        try {

            // The previous bitmap remains displayed
            // while the new image is downloading.
            val newBitmap =
                RetrofitClient.downloadImage(

                    serverUrl = session.serverUrl,

                    imageUrl = latestSnapshot.imageUrl,

                    securityKey = session.securityKey,

                    capturedAt = latestSnapshot.capturedAt
                )

            if (newBitmap == null) {

                _uiState.update {

                    it.copy(

                        snapshotError =
                            "Unable to load latest snapshot.",

                        isSnapshotStale =
                            it.snapshotBitmap != null
                    )
                }

                return
            }

            // Replace the image only after the new
            // image has downloaded successfully.
            _uiState.update {

                it.copy(

                    snapshot = latestSnapshot,

                    snapshotBitmap = newBitmap,

                    snapshotError = null,

                    isSnapshotStale = false
                )
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: SecurityException) {

            throw SessionExpiredException()

        } catch (e: SessionExpiredException) {

            throw e

        } catch (e: Exception) {

            // Do not clear the previous bitmap.
            _uiState.update {

                it.copy(

                    snapshotError =
                        "Unable to load latest snapshot.",

                    isSnapshotStale =
                        it.snapshotBitmap != null
                )
            }
        }
    }
}

class DashboardViewModelFactory(
    private val session: SmartZoneSession
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {

        if (
            modelClass.isAssignableFrom(
                DashboardViewModel::class.java
            )
        ) {

            return DashboardViewModel(session) as T
        }

        throw IllegalArgumentException(
            "Unknown ViewModel class"
        )
    }
}