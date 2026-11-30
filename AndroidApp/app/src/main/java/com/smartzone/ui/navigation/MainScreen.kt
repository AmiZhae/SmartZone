package com.smartzone.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

import com.smartzone.data.local.SmartZoneSession
import com.smartzone.data.local.SettingsPreferences
import com.smartzone.data.remote.EvidenceImageLoader

import com.smartzone.ui.screens.dashboard.*
import com.smartzone.ui.screens.camera.CameraScreen
import com.smartzone.ui.screens.history.HistoryScreen
import com.smartzone.ui.screens.details.EventDetailsScreen
import com.smartzone.ui.screens.settings.SettingsScreen
import com.smartzone.ui.theme.*

import com.smartzone.viewmodel.DashboardViewModel
import com.smartzone.viewmodel.HistoryViewModel
import com.smartzone.viewmodel.HistoryViewModelFactory
import com.smartzone.viewmodel.EventDetailsViewModel
import com.smartzone.viewmodel.EventDetailsViewModelFactory

import kotlinx.coroutines.delay


// =========================================
// MAIN NAVIGATION TABS
// =========================================

private enum class MainTab(
    val label: String,
    val icon: ImageVector
) {

    DASHBOARD(
        "Dashboard",
        Icons.Default.Dashboard
    ),

    CAMERA(
        "Camera",
        Icons.Default.Videocam
    ),

    HISTORY(
        "History",
        Icons.Default.History
    ),

    SETTINGS(
        "Settings",
        Icons.Default.Settings
    )
}


// =========================================
// MAIN SCREEN
// =========================================

@Composable
fun MainScreen(
    session: SmartZoneSession,
    dashboardViewModel: DashboardViewModel,
    onLogout: () -> Unit
) {

    // =====================================
    // PERSISTENT MONITORING PREFERENCES
    // =====================================

    val applicationContext =
        LocalContext.current.applicationContext

    val settingsPreferences =
        remember(applicationContext) {

            SettingsPreferences(applicationContext)
        }

    val monitoringPreferences by
    settingsPreferences.monitoringPreferences
        .collectAsStateWithLifecycle()


    // =====================================
    // DASHBOARD STATE
    // =====================================

    val uiState by dashboardViewModel.uiState
        .collectAsStateWithLifecycle()


    // =====================================
    // SHARED EVIDENCE IMAGE LOADER
    // =====================================

    val evidenceImageLoader = remember(session) {

        EvidenceImageLoader(session)
    }

    DisposableEffect(evidenceImageLoader) {

        onDispose {

            evidenceImageLoader.close()
        }
    }


    // =====================================
    // HISTORY VIEWMODEL
    // =====================================

    val historyViewModel: HistoryViewModel =
        viewModel(
            key = "smartzone_history_viewmodel",
            factory = remember(session) {

                HistoryViewModelFactory(session)
            }
        )

    val historyUiState by historyViewModel.uiState
        .collectAsStateWithLifecycle()


    // =====================================
    // EVENT DETAILS VIEWMODEL
    // =====================================

    val eventDetailsViewModel: EventDetailsViewModel =
        viewModel(
            key = "smartzone_event_details_viewmodel",
            factory = remember(session) {

                EventDetailsViewModelFactory(session)
            }
        )

    val eventDetailsUiState by eventDetailsViewModel.uiState
        .collectAsStateWithLifecycle()


    // =====================================
    // NAVIGATION STATE
    // =====================================

    var selectedTab by rememberSaveable {

        mutableStateOf(MainTab.DASHBOARD)
    }

    var selectedEventId by rememberSaveable {

        mutableStateOf<Int?>(null)
    }

    var showLogoutDialog by remember {

        mutableStateOf(false)
    }

    val lifecycleOwner =
        LocalLifecycleOwner.current

    val screenStateHolder =
        rememberSaveableStateHolder()


    // =====================================
    // SESSION EXPIRATION
    // =====================================

    val sessionExpired =
        uiState.sessionExpired ||
                historyUiState.sessionExpired ||
                eventDetailsUiState.sessionExpired

    val currentOnLogout by rememberUpdatedState(
        onLogout
    )


    // =====================================
    // ACTIVE TAB CONNECTION STATE
    // =====================================

    val isHistoryTab =
        selectedTab == MainTab.HISTORY

    val activeTabConnected =
        if (isHistoryTab) {

            historyUiState.hasLoadedOnce &&
                    historyUiState.errorMessage == null &&
                    historyUiState.loadMoreError == null &&
                    !historyUiState.sessionExpired

        } else {

            uiState.isConnected
        }

    val activeTabHasLoadedOnce =
        if (isHistoryTab) {

            historyUiState.hasLoadedOnce

        } else {

            uiState.hasLoadedOnce
        }

    val activeTabLoading =
        if (isHistoryTab) {

            historyUiState.isLoading ||
                    (
                            !historyUiState.hasLoadedOnce &&
                                    historyUiState.errorMessage == null &&
                                    !historyUiState.sessionExpired
                            )

        } else {

            uiState.isLoading
        }

    val activeTabRefreshing =
        if (isHistoryTab) {

            historyUiState.isRefreshing

        } else {

            uiState.isRefreshing
        }


    // =====================================
    // CONFIGURABLE REFRESH INTERVAL
    // =====================================

    val activeRefreshIntervalMillis: Long? =
        when (selectedTab) {

            MainTab.DASHBOARD ->
                monitoringPreferences
                    .dashboardRefreshMillis

            MainTab.CAMERA ->
                monitoringPreferences
                    .cameraRefreshMillis

            MainTab.HISTORY,
            MainTab.SETTINGS -> null
        }


    // =====================================
    // LIFECYCLE-AWARE POLLING
    // =====================================

    LaunchedEffect(
        lifecycleOwner,
        dashboardViewModel,
        selectedTab,
        selectedEventId,
        sessionExpired,
        activeRefreshIntervalMillis
    ) {

        if (
            sessionExpired ||
            selectedEventId != null
        ) {

            return@LaunchedEffect
        }

        val refreshInterval =
            activeRefreshIntervalMillis
                ?: return@LaunchedEffect

        lifecycleOwner.lifecycle.repeatOnLifecycle(
            Lifecycle.State.STARTED
        ) {

            while (true) {

                dashboardViewModel.refreshData(
                    manual = false
                )

                delay(refreshInterval)
            }
        }
    }


    // =====================================
    // AUTOMATIC LOGOUT
    // =====================================

    LaunchedEffect(sessionExpired) {

        if (sessionExpired) {

            currentOnLogout()
        }
    }


    // =====================================
    // EVENT DETAILS NAVIGATION
    // =====================================

    val openedEventId = selectedEventId

    if (
        openedEventId != null &&
        !sessionExpired
    ) {

        EventDetailsScreen(
            eventId = openedEventId,
            viewModel = eventDetailsViewModel,
            imageLoader = evidenceImageLoader,
            onBack = {

                eventDetailsViewModel.clearEvent()

                selectedEventId = null
            }
        )

        return
    }


    // =====================================
    // MAIN SCAFFOLD
    // =====================================

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = SmartZoneBackground,

        topBar = {

            SmartZoneHeader(
                isConnected = activeTabConnected,
                hasLoadedOnce = activeTabHasLoadedOnce,
                isLoading = activeTabLoading,
                isRefreshing = activeTabRefreshing,
                showRefresh =
                    selectedTab != MainTab.SETTINGS,
                onRefresh = {

                    when (selectedTab) {

                        MainTab.HISTORY -> {

                            historyViewModel.refresh()
                        }

                        MainTab.DASHBOARD,
                        MainTab.CAMERA -> {

                            dashboardViewModel.refresh()
                        }

                        MainTab.SETTINGS -> Unit
                    }
                }
            )
        },

        bottomBar = {

            NavigationBar(
                containerColor = SmartZoneSurface,
                tonalElevation = 0.dp
            ) {

                MainTab.entries.forEach { tab ->

                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = {

                            selectedTab = tab
                        },
                        icon = {

                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label
                            )
                        },
                        label = {

                            Text(
                                text = tab.label,
                                fontSize = 10.sp
                            )
                        },
                        colors =
                            NavigationBarItemDefaults.colors(
                                selectedIconColor =
                                    SmartZonePrimary,
                                selectedTextColor =
                                    SmartZonePrimary,
                                indicatorColor =
                                    SmartZonePrimaryContainer,
                                unselectedIconColor =
                                    SmartZoneTextMuted,
                                unselectedTextColor =
                                    SmartZoneTextMuted
                            )
                    )
                }
            }
        }

    ) { innerPadding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {

            screenStateHolder.SaveableStateProvider(
                key = selectedTab.name
            ) {

                when (selectedTab) {

                    // =====================
                    // DASHBOARD
                    // =====================

                    MainTab.DASHBOARD -> {

                        DashboardScreen(
                            uiState = uiState,
                            onRefresh =
                                dashboardViewModel::refresh,
                            onOpenCamera = {

                                selectedTab = MainTab.CAMERA
                            },
                            onOpenHistory = {

                                selectedTab = MainTab.HISTORY
                            }
                        )
                    }


                    // =====================
                    // CAMERA
                    // =====================

                    MainTab.CAMERA -> {

                        CameraScreen(
                            uiState = uiState,
                            onRefresh =
                                dashboardViewModel::refresh
                        )
                    }


                    // =====================
                    // HISTORY
                    // =====================

                    MainTab.HISTORY -> {

                        HistoryScreen(
                            historyViewModel =
                                historyViewModel,
                            imageLoader =
                                evidenceImageLoader,
                            onEventClick = { eventId ->

                                selectedEventId = eventId
                            }
                        )
                    }


                    // =====================
                    // SETTINGS
                    // =====================

                    MainTab.SETTINGS -> {

                        SettingsScreen(
                            session = session,

                            settingsPreferences =
                                settingsPreferences,

                            evidenceImageLoader =
                                evidenceImageLoader,

                            onLogoutClick = {

                                showLogoutDialog = true
                            }
                        )
                    }
                }
            }
        }
    }


    // =====================================
    // SIGN OUT CONFIRMATION
    // =====================================

    if (showLogoutDialog) {

        AlertDialog(
            onDismissRequest = {

                showLogoutDialog = false
            },
            containerColor = SmartZoneSurface,
            title = {

                Text(
                    text = "Sign Out",
                    color = SmartZoneTextPrimary
                )
            },
            text = {

                Text(
                    text =
                        "You will need your security key " +
                                "to access SmartZone again.",
                    color = SmartZoneTextSecondary
                )
            },
            confirmButton = {

                TextButton(
                    onClick = {

                        showLogoutDialog = false

                        currentOnLogout()
                    }
                ) {

                    Text(
                        text = "Sign Out",
                        color = SmartZoneDanger
                    )
                }
            },
            dismissButton = {

                TextButton(
                    onClick = {

                        showLogoutDialog = false
                    }
                ) {

                    Text(
                        text = "Cancel",
                        color = SmartZonePrimary
                    )
                }
            }
        )
    }
}


// =========================================
// SMARTZONE HEADER
// =========================================

@Composable
private fun SmartZoneHeader(
    isConnected: Boolean,
    hasLoadedOnce: Boolean,
    isLoading: Boolean,
    isRefreshing: Boolean,
    showRefresh: Boolean,
    onRefresh: () -> Unit
) {

    val connectionColor = when {

        isConnected ->
            SmartZoneSuccess

        !hasLoadedOnce && isLoading ->
            SmartZoneTextMuted

        else ->
            SmartZoneWarning
    }

    val connectionText = when {

        isConnected ->
            "Connected"

        !hasLoadedOnce && isLoading ->
            "Connecting"

        else ->
            "Disconnected"
    }

    Surface(
        color = SmartZoneBackground,
        modifier = Modifier.fillMaxWidth()
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(
                    horizontal = 18.dp,
                    vertical = 10.dp
                ),
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = SmartZonePrimary,
                modifier = Modifier.size(30.dp)
            )

            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Text(
                        text = "SmartZone",
                        color = SmartZoneTextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.width(5.dp))

                    Text(
                        text = "AI",
                        color = SmartZonePrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(3.dp))

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(
                                color = connectionColor,
                                shape = CircleShape
                            )
                    )

                    Spacer(Modifier.width(5.dp))

                    Text(
                        text = connectionText,
                        color = connectionColor,
                        fontSize = 10.sp
                    )
                }
            }

            if (showRefresh) {

                IconButton(
                    onClick = onRefresh,
                    enabled =
                        !isRefreshing && !isLoading,
                    modifier = Modifier.size(48.dp)
                ) {

                    if (isRefreshing) {

                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = SmartZonePrimary,
                            strokeWidth = 2.dp
                        )

                    } else {

                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh data",
                            tint = SmartZoneTextSecondary
                        )
                    }
                }
            }
        }
    }
}