package com.smartzone.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.smartzone.data.local.SmartZoneSession
import com.smartzone.data.local.SettingsPreferences
import com.smartzone.data.local.MonitoringPreferences

import com.smartzone.data.model.AuthResponse
import com.smartzone.data.model.AuthPermissions

import com.smartzone.data.remote.RetrofitClient
import com.smartzone.data.remote.EvidenceImageLoader
import com.smartzone.data.remote.EvidenceCacheStats

import com.smartzone.ui.theme.*

import kotlinx.coroutines.CancellationException

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale


// =========================================
// ACCOUNT VERIFICATION STATE
// =========================================

private data class AccountVerificationState(
    val isLoading: Boolean = true,
    val account: AuthResponse? = null,
    val lastVerified: String? = null,
    val errorMessage: String? = null,
    val accessDenied: Boolean = false
)


// =========================================
// SETTINGS SCREEN
// =========================================

@Composable
fun SettingsScreen(
    session: SmartZoneSession,
    settingsPreferences: SettingsPreferences,
    evidenceImageLoader: EvidenceImageLoader,
    onLogoutClick: () -> Unit
) {

    // =====================================
    // ACCOUNT STATE
    // =====================================

    var accountState by remember(session) {

        mutableStateOf(
            AccountVerificationState()
        )
    }

    var verificationRequest by remember(session) {

        mutableIntStateOf(0)
    }


    // =====================================
    // MONITORING PREFERENCES
    // =====================================

    val monitoringPreferences by
    settingsPreferences.monitoringPreferences
        .collectAsStateWithLifecycle()

    var showResetDialog by rememberSaveable {

        mutableStateOf(false)
    }


    // =====================================
    // EVIDENCE CACHE STATE
    // =====================================

    val cacheStats by
    evidenceImageLoader.cacheStats
        .collectAsStateWithLifecycle()

    var showClearCacheDialog by
    remember(evidenceImageLoader) {

        mutableStateOf(false)
    }

    var cacheClearedMessage by
    remember(evidenceImageLoader) {

        mutableStateOf<String?>(null)
    }

    // Remove the previous clear confirmation
    // when new thumbnails enter the cache.

    LaunchedEffect(cacheStats.thumbnailCount) {

        if (cacheStats.thumbnailCount > 0) {

            cacheClearedMessage = null
        }
    }


    // =====================================
    // SCREEN NAVIGATION
    // =====================================

    var showDiagnostics by rememberSaveable {

        mutableStateOf(false)
    }

    val settingsScrollState =
        rememberScrollState()


    // =====================================
    // VERIFY CURRENT ACCOUNT
    // =====================================

    LaunchedEffect(
        session,
        verificationRequest
    ) {

        accountState = AccountVerificationState(
            isLoading = true
        )

        try {

            val api = RetrofitClient.createApi(
                session.serverUrl
            )

            val response = api.verifySecurityKey(
                authorization =
                    "Token ${session.securityKey}"
            )

            when {

                response.code() == 401 ||
                        response.code() == 403 -> {

                    response.errorBody()?.close()

                    accountState =
                        AccountVerificationState(
                            isLoading = false,
                            accessDenied = true,
                            errorMessage =
                                "Your session is no longer authorized. " +
                                        "Please sign in again."
                        )
                }

                !response.isSuccessful -> {

                    response.errorBody()?.close()

                    accountState =
                        AccountVerificationState(
                            isLoading = false,
                            errorMessage =
                                "Unable to verify account. " +
                                        "Server error (${response.code()})."
                        )
                }

                else -> {

                    val account = response.body()

                    if (
                        account == null ||
                        !account.authenticated ||
                        account.username.isBlank() ||
                        account.role.isBlank()
                    ) {

                        accountState =
                            AccountVerificationState(
                                isLoading = false,
                                errorMessage =
                                    "Invalid account verification response."
                            )

                    } else {

                        accountState =
                            AccountVerificationState(
                                isLoading = false,
                                account = account,
                                lastVerified =
                                    LocalTime.now().format(
                                        DateTimeFormatter.ofPattern(
                                            "HH:mm:ss",
                                            Locale.ENGLISH
                                        )
                                    )
                            )
                    }
                }
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            accountState =
                AccountVerificationState(
                    isLoading = false,
                    errorMessage =
                        "Unable to verify your account. " +
                                "Check your server connection."
                )
        }
    }


    // =====================================
    // DIAGNOSTICS NAVIGATION
    // =====================================

    if (showDiagnostics) {

        ConnectionDiagnosticsScreen(
            session = session,
            onBack = {

                showDiagnostics = false
            }
        )

        return
    }


    // =====================================
    // SETTINGS CONTENT
    // =====================================

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SmartZoneBackground)
            .verticalScroll(settingsScrollState)
            .padding(18.dp),
        verticalArrangement =
            Arrangement.spacedBy(22.dp)
    ) {

        SettingsPageTitle()

        SettingsAccountCard(
            sessionUsername = session.username,
            state = accountState,
            onVerify = {

                verificationRequest++
            }
        )

        AccountPermissionsSection(
            state = accountState
        )

        ServerConnectionSection(
            serverUrl = session.serverUrl,
            onOpenDiagnostics = {

                showDiagnostics = true
            }
        )

        MonitoringPreferencesSection(
            preferences = monitoringPreferences,

            onDashboardRefreshChange = { seconds ->

                settingsPreferences
                    .setDashboardRefreshSeconds(seconds)
            },

            onCameraRefreshChange = { seconds ->

                settingsPreferences
                    .setCameraRefreshSeconds(seconds)
            },

            onResetPreferences = {

                showResetDialog = true
            }
        )


        // =============================
        // STORAGE AND PERFORMANCE
        // =============================

        StoragePerformanceSection(
            cacheStats = cacheStats,
            cacheClearedMessage = cacheClearedMessage,
            onClearCache = {

                showClearCacheDialog = true
            }
        )

        SettingsLogoutButton(
            onClick = onLogoutClick
        )

        SettingsFooter()

        Spacer(Modifier.height(8.dp))
    }


    // =====================================
    // RESET PREFERENCES CONFIRMATION
    // =====================================

    if (showResetDialog) {

        ResetPreferencesDialog(
            onDismiss = {

                showResetDialog = false
            },
            onConfirm = {

                settingsPreferences.resetToDefaults()

                showResetDialog = false
            }
        )
    }


    // =====================================
    // CLEAR CACHE CONFIRMATION
    // =====================================

    if (showClearCacheDialog) {

        ClearEvidenceCacheDialog(
            cacheStats = cacheStats,

            onDismiss = {

                showClearCacheDialog = false
            },

            onConfirm = {

                evidenceImageLoader.clearCache()

                showClearCacheDialog = false

                cacheClearedMessage =
                    "Evidence cache cleared successfully."
            }
        )
    }
}


// =========================================
// PAGE TITLE
// =========================================

@Composable
private fun SettingsPageTitle() {

    Column {

        Text(
            text = "Settings",
            color = SmartZoneTextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text =
                "Manage your account and application preferences",
            color = SmartZoneTextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}


// =========================================
// ACCOUNT CARD
// =========================================

@Composable
private fun SettingsAccountCard(
    sessionUsername: String,
    state: AccountVerificationState,
    onVerify: () -> Unit
) {

    val account = state.account

    val username = account?.username
        ?: sessionUsername.ifBlank {
            "Unknown user"
        }

    val permissions = account?.permissions

    val roleLabel = account?.role
        ?.uppercase(Locale.ROOT)
        ?: "UNVERIFIED"

    val accessLabel = when {

        permissions == null ->
            "ACCESS UNVERIFIED"

        permissions.uploadEvents ||
                permissions.uploadSnapshots ->
            "UPLOAD ACCESS"

        permissions.readEvents ||
                permissions.readCamera ||
                permissions.readDashboard ->
            "READ ONLY"

        else ->
            "RESTRICTED"
    }

    val statusColor = when {

        state.isLoading ->
            SmartZonePrimary

        state.accessDenied ->
            SmartZoneDanger

        account != null ->
            SmartZoneSuccess

        else ->
            SmartZoneWarning
    }

    val statusText = when {

        state.isLoading ->
            "Verifying session..."

        state.accessDenied ->
            "Access denied"

        account != null ->
            "Session verified"

        else ->
            "Session not verified"
    }

    val shape = RoundedCornerShape(18.dp)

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
            modifier = Modifier.padding(18.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .background(
                            color = SmartZonePrimary.copy(
                                alpha = 0.12f
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {

                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = SmartZonePrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = username,
                        color = SmartZoneTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = "Security monitoring account",
                        color = SmartZoneTextSecondary,
                        fontSize = 11.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Surface(
                        color = SmartZonePrimary.copy(
                            alpha = 0.10f
                        ),
                        shape = RoundedCornerShape(6.dp)
                    ) {

                        Text(
                            text = "$roleLabel • $accessLabel",
                            color = if (account != null) {
                                SmartZonePrimary
                            } else {
                                SmartZoneTextMuted
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(
                                horizontal = 9.dp,
                                vertical = 5.dp
                            )
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(
                    vertical = 16.dp
                ),
                color = SmartZoneBorder
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                if (state.isLoading) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = SmartZonePrimary,
                        strokeWidth = 2.dp
                    )

                } else {

                    Icon(
                        imageVector = when {

                            state.accessDenied ->
                                Icons.Default.Lock

                            account != null ->
                                Icons.Default.VerifiedUser

                            else ->
                                Icons.Default.Warning
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(Modifier.width(9.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )

                    state.lastVerified?.let { time ->

                        Spacer(Modifier.height(4.dp))

                        Text(
                            text = "Last verified: $time",
                            color = SmartZoneTextMuted,
                            fontSize = 10.sp
                        )
                    }
                }

                IconButton(
                    onClick = onVerify,
                    enabled = !state.isLoading,
                    modifier = Modifier.size(42.dp)
                ) {

                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Verify account",
                        tint = if (state.isLoading) {
                            SmartZoneTextMuted
                        } else {
                            SmartZonePrimary
                        },
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            state.errorMessage?.let { message ->

                Spacer(Modifier.height(12.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = statusColor.copy(
                        alpha = 0.08f
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {

                    Text(
                        text = message,
                        color = statusColor,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}


// =========================================
// ACCOUNT PERMISSIONS
// =========================================

@Composable
private fun AccountPermissionsSection(
    state: AccountVerificationState
) {

    val permissions = state.account?.permissions

    SettingsSection(
        title = "ACCOUNT PERMISSIONS"
    ) {

        if (permissions != null) {

            AccountPermissionRows(
                permissions = permissions
            )

        } else {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = SmartZoneTextMuted,
                    modifier = Modifier.size(22.dp)
                )

                Spacer(Modifier.width(12.dp))

                Text(
                    text = if (state.isLoading) {

                        "Retrieving account permissions..."

                    } else {

                        "Verify your account to view access permissions."
                    },
                    color = SmartZoneTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }

        SettingsDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = SmartZoneTextMuted,
                modifier = Modifier.size(17.dp)
            )

            Spacer(Modifier.width(9.dp))

            Text(
                text =
                    "Access permissions are managed by the server.",
                color = SmartZoneTextMuted,
                fontSize = 10.sp,
                lineHeight = 16.sp
            )
        }
    }
}


@Composable
private fun AccountPermissionRows(
    permissions: AuthPermissions
) {

    PermissionItem(
        icon = Icons.Default.Dashboard,
        title = "View Dashboard",
        allowed = permissions.readDashboard
    )

    SettingsDivider()

    PermissionItem(
        icon = Icons.Default.Videocam,
        title = "View Camera",
        allowed = permissions.readCamera
    )

    SettingsDivider()

    PermissionItem(
        icon = Icons.Default.History,
        title = "View Security Events",
        allowed = permissions.readEvents
    )

    SettingsDivider()

    PermissionItem(
        icon = Icons.Default.CloudUpload,
        title = "Upload Events",
        allowed = permissions.uploadEvents
    )

    SettingsDivider()

    PermissionItem(
        icon = Icons.Default.Image,
        title = "Upload Snapshots",
        allowed = permissions.uploadSnapshots
    )
}


@Composable
private fun PermissionItem(
    icon: ImageVector,
    title: String,
    allowed: Boolean
) {

    val statusColor = if (allowed) {
        SmartZoneSuccess
    } else {
        SmartZoneTextMuted
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment =
            Alignment.CenterVertically
    ) {

        SettingsIcon(
            icon = icon,
            size = 36
        )

        Spacer(Modifier.width(12.dp))

        Text(
            text = title,
            color = SmartZoneTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )

        Spacer(Modifier.width(8.dp))

        Icon(
            imageVector = if (allowed) {
                Icons.Default.CheckCircle
            } else {
                Icons.Default.Lock
            },
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(15.dp)
        )

        Spacer(Modifier.width(5.dp))

        Text(
            text = if (allowed) {
                "Allowed"
            } else {
                "Restricted"
            },
            color = statusColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}


// =========================================
// SERVER CONNECTION
// =========================================

@Composable
private fun ServerConnectionSection(
    serverUrl: String,
    onOpenDiagnostics: () -> Unit
) {

    SettingsSection(
        title = "SERVER CONNECTION"
    ) {

        SettingsItem(
            icon = Icons.Default.Dns,
            title = "Server Address",
            subtitle = serverUrl
        )

        SettingsDivider()

        SettingsItem(
            icon = Icons.Default.NetworkCheck,
            title = "Connection Diagnostics",
            subtitle = "Test server and API connectivity",
            onClick = onOpenDiagnostics
        )

        SettingsDivider()

        SettingsItem(
            icon = Icons.Default.Lock,
            title = "Authentication",
            subtitle = "Security key authentication",
            value = "Token"
        )

        SettingsDivider()

        SettingsItem(
            icon = Icons.Default.Security,
            title = "Session Security",
            subtitle = "Security key is not displayed"
        )
    }
}


// =========================================
// MONITORING PREFERENCES
// =========================================

@Composable
private fun MonitoringPreferencesSection(
    preferences: MonitoringPreferences,
    onDashboardRefreshChange: (Int) -> Unit,
    onCameraRefreshChange: (Int) -> Unit,
    onResetPreferences: () -> Unit
) {

    val isDefaultConfiguration =
        preferences.dashboardRefreshSeconds ==
                SettingsPreferences.DEFAULT_DASHBOARD_REFRESH &&
                preferences.cameraRefreshSeconds ==
                SettingsPreferences.DEFAULT_CAMERA_REFRESH

    Column(
        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {

        SettingsSection(
            title = "MONITORING PREFERENCES"
        ) {

            SettingsItem(
                icon = Icons.Default.Sync,
                title = "Refresh Mode",
                subtitle = "Seamless data synchronization",
                value = "Silent"
            )

            SettingsDivider()

            RefreshIntervalItem(
                icon = Icons.Default.Dashboard,
                title = "Dashboard Refresh",
                subtitle = "Automatic refresh while active",
                selectedSeconds =
                    preferences.dashboardRefreshSeconds,
                options =
                    SettingsPreferences.DASHBOARD_REFRESH_OPTIONS,
                defaultSeconds =
                    SettingsPreferences.DEFAULT_DASHBOARD_REFRESH,
                onValueChange =
                    onDashboardRefreshChange
            )

            SettingsDivider()

            RefreshIntervalItem(
                icon = Icons.Default.Videocam,
                title = "Camera Refresh",
                subtitle = "Automatic snapshot synchronization",
                selectedSeconds =
                    preferences.cameraRefreshSeconds,
                options =
                    SettingsPreferences.CAMERA_REFRESH_OPTIONS,
                defaultSeconds =
                    SettingsPreferences.DEFAULT_CAMERA_REFRESH,
                onValueChange =
                    onCameraRefreshChange
            )

            SettingsDivider()

            SettingsItem(
                icon = Icons.Default.History,
                title = "History Refresh",
                subtitle = "Load and refresh when requested",
                value = "On demand"
            )

            SettingsDivider()

            SettingsItem(
                icon = Icons.Default.List,
                title = "History Page Size",
                subtitle = "Server-side pagination",
                value = "20 events"
            )

            SettingsDivider()

            SettingsItem(
                icon = Icons.Default.FilterList,
                title = "History Filtering",
                subtitle = "Filtering and sorting by Django",
                value = "Server-side"
            )

            SettingsDivider()

            SettingsItem(
                icon = Icons.Default.Description,
                title = "Event Details",
                subtitle = "Retrieve individual security records",
                value = "On demand"
            )

            SettingsDivider()

            SettingsItem(
                icon = Icons.Default.PauseCircle,
                title = "Background Polling",
                subtitle =
                    "Paused outside active monitoring screens",
                value = "Paused"
            )

            HorizontalDivider(
                color = SmartZoneBorder
            )

            OutlinedButton(
                onClick = onResetPreferences,
                enabled = !isDefaultConfiguration,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
                    .heightIn(min = 46.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isDefaultConfiguration) {
                        SmartZoneBorder
                    } else {
                        SmartZonePrimary.copy(alpha = 0.45f)
                    }
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = SmartZonePrimary,
                    disabledContentColor = SmartZoneTextMuted
                )
            ) {

                Icon(
                    imageVector = Icons.Default.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "Restore Default Preferences",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        MonitoringPreferencesInformation()
    }
}


// =========================================
// REFRESH INTERVAL SELECTOR
// =========================================

@Composable
private fun RefreshIntervalItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selectedSeconds: Int,
    options: List<Int>,
    defaultSeconds: Int,
    onValueChange: (Int) -> Unit
) {

    var expanded by remember {

        mutableStateOf(false)
    }

    Box(
        modifier = Modifier.fillMaxWidth()
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    expanded = true
                }
                .padding(vertical = 15.dp),
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            SettingsIcon(icon = icon)

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    text = title,
                    color = SmartZoneTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    text = subtitle,
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(Modifier.width(8.dp))

            Surface(
                color = SmartZonePrimary.copy(
                    alpha = 0.08f
                ),
                shape = RoundedCornerShape(8.dp)
            ) {

                Row(
                    modifier = Modifier.padding(
                        horizontal = 10.dp,
                        vertical = 8.dp
                    ),
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Text(
                        text = formatRefreshInterval(
                            selectedSeconds
                        ),
                        color = SmartZonePrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.width(4.dp))

                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription =
                            "Select $title interval",
                        tint = SmartZonePrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier.align(
                Alignment.BottomEnd
            )
        ) {

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = {
                    expanded = false
                },
                modifier = Modifier
                    .widthIn(min = 190.dp)
                    .background(SmartZoneSurface)
            ) {

                Text(
                    text = title,
                    color = SmartZoneTextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = 8.dp
                    )
                )

                options.forEach { seconds ->

                    val isSelected =
                        selectedSeconds == seconds

                    DropdownMenuItem(
                        text = {

                            Column {

                                Text(
                                    text = formatRefreshInterval(
                                        seconds
                                    ),
                                    color = if (isSelected) {
                                        SmartZonePrimary
                                    } else {
                                        SmartZoneTextPrimary
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Normal
                                    }
                                )

                                if (seconds == defaultSeconds) {

                                    Spacer(Modifier.height(3.dp))

                                    Text(
                                        text = "Default",
                                        color = SmartZoneTextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        },

                        trailingIcon = {

                            if (isSelected) {

                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = SmartZonePrimary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        },

                        onClick = {

                            expanded = false

                            if (!isSelected) {

                                onValueChange(seconds)
                            }
                        }
                    )
                }
            }
        }
    }
}


private fun formatRefreshInterval(
    seconds: Int
): String {

    return when (seconds) {

        60 -> "1 minute"

        1 -> "1 second"

        else -> "$seconds seconds"
    }
}


// =========================================
// MONITORING PREFERENCES INFORMATION
// =========================================

@Composable
private fun MonitoringPreferencesInformation() {

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZonePrimary.copy(
            alpha = 0.06f
        ),
        shape = RoundedCornerShape(12.dp)
    ) {

        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {

            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = SmartZonePrimary,
                modifier = Modifier.size(19.dp)
            )

            Spacer(Modifier.width(10.dp))

            Column {

                Text(
                    text = "Refresh preferences",
                    color = SmartZonePrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text =
                        "Shorter intervals provide more frequent updates. " +
                                "Longer intervals reduce network requests and server load.",
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text =
                        "Changes are saved automatically and apply " +
                                "when monitoring screens are active. " +
                                "Edge detection and event recording are unaffected.",
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = null,
                        tint = SmartZoneSuccess,
                        modifier = Modifier.size(15.dp)
                    )

                    Spacer(Modifier.width(6.dp))

                    Text(
                        text = "Preferences saved on this device",
                        color = SmartZoneSuccess,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}


// =========================================
// RESET PREFERENCES DIALOG
// =========================================

@Composable
private fun ResetPreferencesDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SmartZoneSurface,

        icon = {

            Icon(
                imageVector = Icons.Default.Restore,
                contentDescription = null,
                tint = SmartZonePrimary,
                modifier = Modifier.size(28.dp)
            )
        },

        title = {

            Text(
                text = "Restore Defaults?",
                color = SmartZoneTextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },

        text = {

            Column {

                Text(
                    text =
                        "Your monitoring refresh intervals will be restored to their default values.",
                    color = SmartZoneTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                Spacer(Modifier.height(16.dp))

                Surface(
                    color = SmartZoneBackground,
                    shape = RoundedCornerShape(10.dp)
                ) {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(12.dp)
                    ) {

                        CacheMetricRow(
                            label = "Dashboard",
                            value =
                                "${SettingsPreferences.DEFAULT_DASHBOARD_REFRESH} seconds",
                            valueColor = SmartZonePrimary
                        )

                        HorizontalDivider(
                            color = SmartZoneBorder
                        )

                        CacheMetricRow(
                            label = "Camera",
                            value =
                                "${SettingsPreferences.DEFAULT_CAMERA_REFRESH} seconds",
                            valueColor = SmartZonePrimary
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text =
                        "Your account, security key and event history will not be affected.",
                    color = SmartZoneTextMuted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        },

        confirmButton = {

            TextButton(onClick = onConfirm) {

                Text(
                    text = "Restore Defaults",
                    color = SmartZonePrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },

        dismissButton = {

            TextButton(onClick = onDismiss) {

                Text(
                    text = "Cancel",
                    color = SmartZoneTextSecondary
                )
            }
        }
    )
}


// =========================================
// STORAGE AND PERFORMANCE
// =========================================

@Composable
private fun StoragePerformanceSection(
    cacheStats: EvidenceCacheStats,
    cacheClearedMessage: String?,
    onClearCache: () -> Unit
) {

    Column(
        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {

        SettingsSection(
            title = "STORAGE & PERFORMANCE"
        ) {

            SettingsItem(
                icon = Icons.Default.Storage,
                title = "Evidence Cache",
                subtitle = "In-memory thumbnail cache",
                value =
                    "${cacheStats.maxMiB.toInt()} MiB max"
            )


            // =============================
            // LIVE CACHE STATISTICS
            // =============================

            EvidenceCacheUsageCard(
                cacheStats = cacheStats
            )

            Spacer(Modifier.height(14.dp))

            SettingsDivider()

            SettingsItem(
                icon = Icons.Default.Image,
                title = "Thumbnail Resolution",
                subtitle = "Optimized for event history",
                value = "640 × 480 max"
            )

            SettingsDivider()

            SettingsItem(
                icon = Icons.Default.Fullscreen,
                title = "Full Evidence",
                subtitle = "Original stored image resolution",
                value = "On demand"
            )

            HorizontalDivider(
                color = SmartZoneBorder
            )


            // =============================
            // CLEAR EVIDENCE CACHE BUTTON
            // =============================

            OutlinedButton(
                onClick = onClearCache,
                enabled = !cacheStats.isEmpty,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
                    .heightIn(min = 46.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (cacheStats.isEmpty) {
                        SmartZoneBorder
                    } else {
                        SmartZoneDanger.copy(alpha = 0.45f)
                    }
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor =
                        SmartZoneDanger.copy(
                            alpha = if (cacheStats.isEmpty) {
                                0f
                            } else {
                                0.05f
                            }
                        ),
                    contentColor = SmartZoneDanger,
                    disabledContentColor =
                        SmartZoneTextMuted
                )
            ) {

                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "Clear Evidence Cache",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(12.dp))


            // =============================
            // CACHE STATUS MESSAGE
            // =============================

            if (
                cacheClearedMessage != null &&
                cacheStats.isEmpty
            ) {

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SmartZoneSuccess,
                        modifier = Modifier.size(17.dp)
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = cacheClearedMessage,
                        color = SmartZoneSuccess,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }

            } else {

                Text(
                    text = if (cacheStats.isEmpty) {

                        "The evidence cache is currently empty."

                    } else {

                        "Release cached thumbnail memory on this device."
                    },
                    color = SmartZoneTextMuted,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(
                        bottom = 14.dp
                    )
                )
            }
        }

        EvidenceCacheInformation()
    }
}


// =========================================
// EVIDENCE CACHE USAGE CARD
// =========================================

@Composable
private fun EvidenceCacheUsageCard(
    cacheStats: EvidenceCacheStats
) {

    val usageColor = when {

        cacheStats.utilization >= 0.90f ->
            SmartZoneWarning

        else ->
            SmartZonePrimary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = SmartZoneBorder,
                shape = RoundedCornerShape(12.dp)
            ),
        color = SmartZoneBackground,
        shape = RoundedCornerShape(12.dp)
    ) {

        Column(
            modifier = Modifier.padding(14.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Text(
                    text = "Cache usage",
                    color = SmartZoneTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text =
                        "${cacheStats.utilizationPercentage}%",
                    color = usageColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                verticalAlignment =
                    Alignment.Bottom
            ) {

                Text(
                    text = formatMiB(
                        cacheStats.usedMiB
                    ),
                    color = usageColor,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.width(6.dp))

                Text(
                    text =
                        "/ ${cacheStats.maxMiB.toInt()} MiB",
                    color = SmartZoneTextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(
                        bottom = 4.dp
                    )
                )
            }

            Spacer(Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = {
                    cacheStats.utilization
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp),
                color = usageColor,
                trackColor = SmartZoneBorder
            )

            Spacer(Modifier.height(14.dp))

            HorizontalDivider(
                color = SmartZoneBorder
            )

            Spacer(Modifier.height(14.dp))

            CacheMetricRow(
                label = "Cached thumbnails",
                value =
                    "${cacheStats.thumbnailCount} images"
            )

            Spacer(Modifier.height(12.dp))

            CacheMetricRow(
                label = "Available cache capacity",
                value = formatMiB(
                    cacheStats.availableMiB
                )
            )

            Spacer(Modifier.height(12.dp))

            CacheMetricRow(
                label = "Cache policy",
                value = "LRU",
                valueColor = SmartZonePrimary
            )
        }
    }
}


// =========================================
// CACHE METRIC ROW
// =========================================

@Composable
private fun CacheMetricRow(
    label: String,
    value: String,
    valueColor: Color = SmartZoneTextPrimary
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment =
            Alignment.CenterVertically
    ) {

        Text(
            text = label,
            color = SmartZoneTextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f)
        )

        Spacer(Modifier.width(10.dp))

        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End
        )
    }
}


// =========================================
// CACHE SIZE FORMATTING
// =========================================

private fun formatMiB(
    value: Double
): String {

    return String.format(
        Locale.ENGLISH,
        "%.2f MiB",
        value
    )
}


// =========================================
// EVIDENCE CACHE INFORMATION
// =========================================

@Composable
private fun EvidenceCacheInformation() {

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZonePrimary.copy(
            alpha = 0.06f
        ),
        shape = RoundedCornerShape(12.dp)
    ) {

        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {

            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = SmartZonePrimary,
                modifier = Modifier.size(19.dp)
            )

            Spacer(Modifier.width(10.dp))

            Column {

                Text(
                    text = "Evidence cache management",
                    color = SmartZonePrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text =
                        "Frequently viewed thumbnails are stored in memory " +
                                "to reduce repeated image downloads.",
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text =
                        "When the cache reaches its capacity, " +
                                "least recently used thumbnails are automatically removed.",
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text =
                        "Clearing the cache does not delete security events " +
                                "or original evidence images. Thumbnails will be " +
                                "downloaded again when required.",
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = SmartZoneSuccess,
                        modifier = Modifier.size(15.dp)
                    )

                    Spacer(Modifier.width(6.dp))

                    Text(
                        text = "Original server evidence remains protected",
                        color = SmartZoneSuccess,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}


// =========================================
// CLEAR EVIDENCE CACHE DIALOG
// =========================================

@Composable
private fun ClearEvidenceCacheDialog(
    cacheStats: EvidenceCacheStats,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SmartZoneSurface,

        icon = {

            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = null,
                tint = SmartZoneDanger,
                modifier = Modifier.size(30.dp)
            )
        },

        title = {

            Text(
                text = "Clear Evidence Cache?",
                color = SmartZoneTextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
        },

        text = {

            Column {

                Text(
                    text =
                        "Cached evidence thumbnails will be removed " +
                                "from the application's memory cache.",
                    color = SmartZoneTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )

                Spacer(Modifier.height(16.dp))

                Surface(
                    color = SmartZoneBackground,
                    shape = RoundedCornerShape(10.dp)
                ) {

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(12.dp)
                    ) {

                        CacheMetricRow(
                            label = "Cached thumbnails",
                            value =
                                "${cacheStats.thumbnailCount} images"
                        )

                        HorizontalDivider(
                            color = SmartZoneBorder
                        )

                        CacheMetricRow(
                            label = "Current cache usage",
                            value = formatMiB(
                                cacheStats.usedMiB
                            ),
                            valueColor = SmartZoneDanger
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    verticalAlignment = Alignment.Top
                ) {

                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = SmartZoneSuccess,
                        modifier = Modifier.size(18.dp)
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text =
                            "Security events, original evidence images, " +
                                    "account information and refresh preferences " +
                                    "will not be deleted.",
                        color = SmartZoneTextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 17.sp
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text =
                        "Thumbnails will be downloaded again when needed.",
                    color = SmartZoneTextMuted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        },

        confirmButton = {

            TextButton(
                onClick = onConfirm,
                enabled = !cacheStats.isEmpty
            ) {

                Text(
                    text = "Clear Cache",
                    color = if (cacheStats.isEmpty) {
                        SmartZoneTextMuted
                    } else {
                        SmartZoneDanger
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        },

        dismissButton = {

            TextButton(onClick = onDismiss) {

                Text(
                    text = "Cancel",
                    color = SmartZoneTextSecondary
                )
            }
        }
    )
}


// =========================================
// REUSABLE SETTINGS SECTION
// =========================================

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {

    val shape = RoundedCornerShape(16.dp)

    Column {

        Text(
            text = title,
            color = SmartZoneTextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(
                start = 4.dp,
                bottom = 10.dp
            )
        )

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
                modifier = Modifier.padding(
                    horizontal = 14.dp
                ),
                content = content
            )
        }
    }
}


// =========================================
// REUSABLE SETTINGS ICON
// =========================================

@Composable
private fun SettingsIcon(
    icon: ImageVector,
    size: Int = 38
) {

    Box(
        modifier = Modifier
            .size(size.dp)
            .background(
                color = SmartZonePrimary.copy(
                    alpha = 0.08f
                ),
                shape = RoundedCornerShape(10.dp)
            ),
        contentAlignment = Alignment.Center
    ) {

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SmartZonePrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}


// =========================================
// REUSABLE SETTINGS ITEM
// =========================================

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    valueColor: Color = SmartZonePrimary,
    onClick: (() -> Unit)? = null
) {

    val itemModifier = if (onClick != null) {

        Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            }

    } else {

        Modifier.fillMaxWidth()
    }

    Row(
        modifier = itemModifier
            .padding(vertical = 15.dp),
        verticalAlignment =
            Alignment.CenterVertically
    ) {

        SettingsIcon(icon = icon)

        Spacer(Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = title,
                color = SmartZoneTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

            if (!subtitle.isNullOrBlank()) {

                Spacer(Modifier.height(5.dp))

                Text(
                    text = subtitle,
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        if (!value.isNullOrBlank()) {

            Spacer(Modifier.width(10.dp))

            Text(
                text = value,
                color = valueColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(
                    max = 110.dp
                )
            )
        }

        if (onClick != null) {

            Spacer(Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = SmartZoneTextMuted,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}


// =========================================
// SETTINGS DIVIDER
// =========================================

@Composable
private fun SettingsDivider() {

    HorizontalDivider(
        color = SmartZoneBorder,
        modifier = Modifier.padding(
            start = 50.dp
        )
    )
}


// =========================================
// SIGN OUT BUTTON
// =========================================

@Composable
private fun SettingsLogoutButton(
    onClick: () -> Unit
) {

    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = SmartZoneDanger.copy(
                alpha = 0.4f
            )
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor =
                SmartZoneDanger.copy(
                    alpha = 0.06f
                ),
            contentColor = SmartZoneDanger
        )
    ) {

        Icon(
            imageVector = Icons.Default.Logout,
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )

        Spacer(Modifier.width(10.dp))

        Text(
            text = "Sign Out",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}


// =========================================
// APPLICATION FOOTER
// =========================================

@Composable
private fun SettingsFooter() {

    Text(
        text = "SmartZone AI · Version 1.0.0",
        color = SmartZoneTextMuted,
        fontSize = 11.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    )
}