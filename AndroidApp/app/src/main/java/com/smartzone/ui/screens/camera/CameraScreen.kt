
package com.smartzone.ui.screens.camera

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smartzone.ui.screens.dashboard.CameraStatusCard
import com.smartzone.ui.screens.dashboard.formatTimestamp
import com.smartzone.ui.theme.*
import com.smartzone.viewmodel.DashboardUiState
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime

private const val SNAPSHOT_STALE_SECONDS = 20L

@Composable
fun CameraScreen(
    uiState: DashboardUiState,
    onRefresh: () -> Unit
) {
    var fullscreen by remember {
        mutableStateOf(false)
    }

    var currentTime by remember {
        mutableStateOf(Instant.now())
    }

    // Update the displayed snapshot age without
    // making additional network requests.
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = Instant.now()
            delay(1000L)
        }
    }

    val snapshotAge = remember(
        uiState.snapshot?.capturedAt,
        currentTime
    ) {
        calculateSnapshotAge(
            uiState.snapshot?.capturedAt,
            currentTime
        )
    }

    val cameraOnline =
        uiState.isConnected &&
                uiState.camera?.status == "ONLINE" &&
                uiState.camera?.monitoringActive == true

    val snapshotAvailable =
        uiState.snapshotBitmap != null

    val snapshotStale =
        snapshotAvailable && (
                uiState.isSnapshotStale ||
                        !cameraOnline ||
                        snapshotAge == null ||
                        snapshotAge >= SNAPSHOT_STALE_SECONDS
                )

    val snapshotStatus = when {
        !snapshotAvailable -> "WAITING"
        snapshotStale -> "STALE FRAME"
        else -> "RECENT FRAME"
    }

    val snapshotColor = when {
        !snapshotAvailable -> SmartZoneTextMuted
        snapshotStale -> SmartZoneWarning
        else -> SmartZoneSuccess
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(2.dp))

        Column {
            Text(
                text = "Camera Monitoring",
                color = SmartZoneTextPrimary,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(5.dp))

            Text(
                text = "Intelligent restricted zone surveillance",
                color = SmartZoneTextSecondary,
                fontSize = 13.sp
            )
        }

        CameraStatusCard(uiState)

        AdvancedSnapshotCard(
            uiState = uiState,
            status = snapshotStatus,
            statusColor = snapshotColor,
            onFullscreen = {
                fullscreen = true
            }
        )

        if (snapshotStale) {
            CameraNotice(
                title = "Snapshot may be outdated",
                message = if (!cameraOnline) {
                    "Monitoring is unavailable. " +
                            "Showing the last captured image."
                } else {
                    "Waiting for a newer camera snapshot."
                },
                color = SmartZoneWarning,
                icon = Icons.Default.Warning
            )
        }

        uiState.errorMessage?.let { message ->
            CameraNotice(
                title = "Connection issue",
                message = message,
                color = SmartZoneDanger,
                icon = Icons.Default.Warning
            )
        }

        uiState.snapshotError?.let { message ->
            CameraNotice(
                title = "Snapshot unavailable",
                message = message,
                color = SmartZoneWarning,
                icon = Icons.Default.Info
            )
        }

        ZoneOccupancyCard(
            uiState = uiState,
            currentTime = currentTime
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.spacedBy(12.dp)
        ) {
            CameraMetricCard(
                modifier = Modifier.weight(1f),
                title = "Monitoring",
                value = when {
                    !uiState.isConnected ||
                            uiState.camera == null -> "Unknown"

                    cameraOnline -> "Active"

                    else -> "Inactive"
                },
                icon = Icons.Default.Visibility,
                accent = if (cameraOnline) {
                    SmartZoneSuccess
                } else {
                    SmartZoneTextMuted
                }
            )

            CameraMetricCard(
                modifier = Modifier.weight(1f),
                title = "Snapshot Age",
                value = if (snapshotAvailable) {
                    formatSnapshotAge(snapshotAge)
                } else {
                    "—"
                },
                icon = Icons.Default.Timer,
                accent = snapshotColor
            )
        }

        MonitoringInformationCard(
            uiState = uiState
        )

        OutlinedButton(
            onClick = onRefresh,
            enabled = !uiState.isRefreshing,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = SmartZonePrimary
            )
        ) {
            if (uiState.isRefreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = SmartZonePrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = if (uiState.isRefreshing) {
                    "Refreshing..."
                } else {
                    "Refresh Snapshot"
                }
            )
        }

        Text(
            text = "Snapshots are refreshed automatically " +
                    "while this screen is open.",
            color = SmartZoneTextMuted,
            fontSize = 11.sp,
            modifier = Modifier.align(
                Alignment.CenterHorizontally
            )
        )
    }

    val bitmap = uiState.snapshotBitmap

    if (fullscreen && bitmap != null) {
        FullscreenSnapshotDialog(
            bitmap = bitmap,
            capturedAt = uiState.snapshot?.capturedAt,
            status = snapshotStatus,
            statusColor = snapshotColor,
            onDismiss = {
                fullscreen = false
            }
        )
    }
}

// =========================================
// ADVANCED SNAPSHOT CARD
// =========================================

@Composable
private fun AdvancedSnapshotCard(
    uiState: DashboardUiState,
    status: String,
    statusColor: Color,
    onFullscreen: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = SmartZoneBorder,
                shape = shape
            ),
        shape = shape,
        color = SmartZoneSurface
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(SmartZoneBlack),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = uiState.snapshotBitmap

                if (bitmap != null) {
                    val image = remember(bitmap) {
                        bitmap.asImageBitmap()
                    }

                    Image(
                        bitmap = image,
                        contentDescription =
                            "Latest security camera snapshot",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Column(
                        horizontalAlignment =
                            Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector =
                                Icons.Default.VideocamOff,
                            contentDescription = null,
                            tint = SmartZoneTextMuted,
                            modifier = Modifier.size(42.dp)
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "Waiting for camera snapshot",
                            color = SmartZoneTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    color = SmartZoneBlack.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = 9.dp,
                            vertical = 6.dp
                        ),
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(
                                    statusColor,
                                    RoundedCornerShape(10.dp)
                                )
                        )

                        Spacer(Modifier.width(6.dp))

                        Text(
                            text = status,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (bitmap != null) {
                    IconButton(
                        onClick = onFullscreen,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .background(
                                SmartZoneBlack.copy(
                                    alpha = 0.75f
                                ),
                                RoundedCornerShape(10.dp)
                            )
                    ) {
                        Icon(
                            imageVector =
                                Icons.Default.Fullscreen,
                            contentDescription =
                                "Open fullscreen snapshot",
                            tint = SmartZonePrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = uiState.snapshot?.cameraName
                            ?: "Security Camera",
                        color = SmartZoneTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = uiState.snapshot?.let {
                            "Captured: " +
                                    formatTimestamp(it.capturedAt)
                        } ?: "Waiting for snapshot",
                        color = SmartZoneTextMuted,
                        fontSize = 11.sp
                    )
                }

                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    tint = SmartZonePrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

// =========================================
// CAMERA METRIC CARD
// =========================================

@Composable
private fun CameraMetricCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color
) {
    Surface(
        modifier = modifier.height(116.dp),
        shape = RoundedCornerShape(16.dp),
        color = SmartZoneSurface
    ) {
        Column(
            modifier = Modifier.padding(15.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )

            Spacer(Modifier.weight(1f))

            Text(
                text = value,
                color = accent,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = title,
                color = SmartZoneTextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

// =========================================
// CAMERA NOTICE
// =========================================

@Composable
private fun CameraNotice(
    title: String,
    message: String,
    color: Color,
    icon: ImageVector
) {
    val shape = RoundedCornerShape(14.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                color.copy(alpha = 0.25f),
                shape
            ),
        color = color.copy(alpha = 0.08f),
        shape = shape
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(26.dp)
            )

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    color = color,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    text = message,
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

// =========================================
// MONITORING INFORMATION
// =========================================

@Composable
private fun MonitoringInformationCard(
    uiState: DashboardUiState
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZoneSurface,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = SmartZonePrimary,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(Modifier.width(10.dp))

                Text(
                    text = "Monitoring Information",
                    color = SmartZoneTextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(18.dp))

            MonitoringInfoRow(
                label = "Detection Model",
                value = "YOLOv5s"
            )

            CameraInfoDivider()

            MonitoringInfoRow(
                label = "Target Object",
                value = "Person"
            )

            CameraInfoDivider()

            MonitoringInfoRow(
                label = "Configured Zone Capacity",
                value = "1"
            )

            CameraInfoDivider()

            MonitoringInfoRow(
                label = "Refresh Delay",
                value = "5 seconds"
            )

            CameraInfoDivider()

            MonitoringInfoRow(
                label = "Server Connection",
                value = if (uiState.isConnected) {
                    "Connected"
                } else {
                    "Unavailable"
                }
            )

            CameraInfoDivider()

            MonitoringInfoRow(
                label = "Last Heartbeat",
                value = uiState.camera?.lastSeen?.let {
                    formatTimestamp(it)
                } ?: "Unavailable"
            )
        }
    }
}

@Composable
private fun MonitoringInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = SmartZoneTextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )

        Spacer(Modifier.width(8.dp))

        Text(
            text = value,
            color = SmartZoneTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun CameraInfoDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 12.dp),
        color = SmartZoneBorder
    )
}

// =========================================
// FULLSCREEN SNAPSHOT VIEWER
// =========================================

@Composable
private fun FullscreenSnapshotDialog(
    bitmap: Bitmap,
    capturedAt: String?,
    status: String,
    statusColor: Color,
    onDismiss: () -> Unit
) {
    var scale by remember {
        mutableStateOf(1f)
    }

    var offset by remember {
        mutableStateOf(Offset.Zero)
    }

    val image = remember(bitmap) {
        bitmap.asImageBitmap()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SmartZoneBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close fullscreen",
                        tint = Color.White
                    )
                }

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Camera Snapshot",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = status,
                        color = statusColor,
                        fontSize = 10.sp
                    )
                }

                IconButton(
                    onClick = {
                        scale = 1f
                        offset = Offset.Zero
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset zoom",
                        tint = SmartZonePrimary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(0.dp))
                    .pointerInput(Unit) {
                        detectTransformGestures {
                                _, pan, zoom, _ ->

                            val newScale =
                                (scale * zoom)
                                    .coerceIn(1f, 5f)

                            val maxX =
                                size.width *
                                        (newScale - 1f) / 2f

                            val maxY =
                                size.height *
                                        (newScale - 1f) / 2f

                            scale = newScale

                            offset = if (scale == 1f) {
                                Offset.Zero
                            } else {
                                Offset(
                                    x = (offset.x + pan.x)
                                        .coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y)
                                        .coerceIn(-maxY, maxY)
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = image,
                    contentDescription =
                        "Fullscreen security camera snapshot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${(scale * 100).toInt()}% Zoom",
                    color = SmartZonePrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Pinch to zoom • Drag to move",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = capturedAt?.let {
                        "Captured: " + formatTimestamp(it)
                    } ?: "Capture time unavailable",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp
                )
            }
        }
    }
}

// =========================================
// SNAPSHOT AGE UTILITIES
// =========================================

private fun calculateSnapshotAge(
    capturedAt: String?,
    currentTime: Instant
): Long? {
    if (capturedAt.isNullOrBlank()) {
        return null
    }

    return try {
        val capturedTime =
            OffsetDateTime.parse(capturedAt).toInstant()

        val age = Duration.between(
            capturedTime,
            currentTime
        ).seconds

        if (age < -5L) {
            null
        } else {
            age.coerceAtLeast(0L)
        }
    } catch (e: Exception) {
        null
    }
}

private fun formatSnapshotAge(
    seconds: Long?
): String {
    if (seconds == null) {
        return "Unknown"
    }

    return when {
        seconds < 60L ->
            "${seconds}s"

        seconds < 3600L ->
            "${seconds / 60}m ${seconds % 60}s"

        seconds < 86400L ->
            "${seconds / 3600}h ${(seconds % 3600) / 60}m"

        else ->
            "${seconds / 86400}d"
    }
}
