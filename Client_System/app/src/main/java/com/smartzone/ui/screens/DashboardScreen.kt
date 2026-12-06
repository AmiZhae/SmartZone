package com.smartzone.ui.screens.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartzone.data.model.SecurityEventResponse
import com.smartzone.ui.theme.*
import com.smartzone.viewmodel.DashboardUiState
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    onRefresh: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenHistory: () -> Unit
) {

    if (uiState.isLoading) {

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                CircularProgressIndicator(
                    color = SmartZonePrimary
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Loading monitoring data...",
                    color = SmartZoneTextSecondary,
                    fontSize = 13.sp
                )
            }
        }

        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 24.dp)
    ) {

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Security Overview",
            color = SmartZoneTextPrimary,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(5.dp))

        Text(
            text = "Monitor your restricted zones",
            color = SmartZoneTextSecondary,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(20.dp))

        uiState.errorMessage?.let { message ->

            Surface(
                color =
                    SmartZoneDanger.copy(alpha = 0.1f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {

                Column(
                    modifier = Modifier.padding(14.dp)
                ) {

                    Text(
                        text = message,
                        color = SmartZoneDanger,
                        fontSize = 12.sp
                    )

                    if (uiState.lastUpdated != null) {

                        Text(
                            text = "Showing last available data.",
                            color = SmartZoneTextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    TextButton(onClick = onRefresh) {

                        Text(
                            text = "Retry",
                            color = SmartZonePrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        CameraStatusCard(uiState)

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.spacedBy(12.dp)
        ) {

            StatisticCard(
                modifier = Modifier.weight(1f),
                title = "Today's Events",
                value = uiState.dashboard
                    ?.totalEvents?.toString() ?: "—",
                icon = Icons.Default.Analytics,
                accent = SmartZonePrimary
            )

            StatisticCard(
                modifier = Modifier.weight(1f),
                title = "Zone Entries",
                value = uiState.dashboard
                    ?.zoneEntries?.toString() ?: "—",
                icon = Icons.Default.Login,
                accent = SmartZoneDanger
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.spacedBy(12.dp)
        ) {

            StatisticCard(
                modifier = Modifier.weight(1f),
                title = "Zone Exits",
                value = uiState.dashboard
                    ?.zoneExits?.toString() ?: "—",
                icon = Icons.Default.Logout,
                accent = SmartZoneSuccess
            )

            StatisticCard(
                modifier = Modifier.weight(1f),
                title = "Total Events",
                value = uiState.dashboard
                    ?.totalAllTime?.toString() ?: "—",
                icon = Icons.Default.Storage,
                accent = SmartZoneTextSecondary
            )
        }

        Spacer(Modifier.height(24.dp))

        SectionHeader(
            title = "Camera Preview",
            action = "View Camera",
            onAction = onOpenCamera
        )

        Spacer(Modifier.height(10.dp))

        CameraPreviewCard(uiState)

        Spacer(Modifier.height(24.dp))

        SectionHeader(
            title = "Recent Activity",
            action = "View All",
            onAction = onOpenHistory
        )

        Spacer(Modifier.height(10.dp))

        if (uiState.events.isEmpty()) {

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = SmartZoneSurface,
                shape = RoundedCornerShape(16.dp)
            ) {

                Column(
                    modifier = Modifier.padding(26.dp),
                    horizontalAlignment =
                        Alignment.CenterHorizontally
                ) {

                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = SmartZoneTextMuted,
                        modifier = Modifier.size(36.dp)
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = if (
                            uiState.dashboard == null
                        ) {
                            "Event data unavailable"
                        } else {
                            "No security events yet"
                        },
                        color = SmartZoneTextSecondary,
                        fontSize = 13.sp
                    )
                }
            }

        } else {

            uiState.events.take(5).forEach { event ->

                RecentEventCard(event)

                Spacer(Modifier.height(10.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        uiState.lastUpdated?.let {

            Text(
                text = "Last updated: $it",
                color = SmartZoneTextMuted,
                fontSize = 11.sp,
                modifier = Modifier.align(
                    Alignment.CenterHorizontally
                )
            )
        }
    }
}

@Composable
fun CameraStatusCard(
    uiState: DashboardUiState
) {

    val statusKnown =
        uiState.camera != null &&
                uiState.errorMessage == null

    val online = statusKnown &&
            uiState.camera?.status == "ONLINE"

    val statusColor = when {

        !statusKnown -> SmartZoneWarning

        online -> SmartZoneSuccess

        else -> SmartZoneOffline
    }

    val statusText = when {

        !statusKnown -> "UNKNOWN"

        online -> "ONLINE"

        else -> "OFFLINE"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = SmartZoneBorder,
                shape = RoundedCornerShape(18.dp)
            ),
        color = SmartZoneSurface,
        shape = RoundedCornerShape(18.dp)
    ) {

        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        SmartZonePrimaryContainer,
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {

                Icon(
                    imageVector = Icons.Default.Videocam,
                    contentDescription = null,
                    tint = SmartZonePrimary,
                    modifier = Modifier.size(27.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    text = uiState.camera?.camera
                        ?: "Security Camera",
                    color = SmartZoneTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    text = when {

                        !statusKnown ->
                            "Status unavailable"

                        online ->
                            "Monitoring active"

                        else ->
                            "Monitoring inactive"
                    },
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp
                )
            }

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            statusColor,
                            RoundedCornerShape(10.dp)
                        )
                )

                Spacer(Modifier.width(5.dp))

                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun StatisticCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color
) {

    Surface(
        modifier = modifier.height(132.dp),
        color = SmartZoneSurface,
        shape = RoundedCornerShape(18.dp)
    ) {

        Column(
            modifier = Modifier.padding(15.dp)
        ) {

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        accent.copy(alpha = 0.12f),
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {

                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = value,
                color = SmartZoneTextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(3.dp))

            Text(
                text = title,
                color = SmartZoneTextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
fun CameraPreviewCard(
    uiState: DashboardUiState
) {

    Surface(
        color = SmartZoneSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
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

                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription =
                            "Latest camera snapshot",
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
                            modifier = Modifier.size(40.dp)
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = uiState.snapshotError
                                ?: "No camera snapshot",
                            color = SmartZoneTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = SmartZoneBlack.copy(
                        alpha = 0.7f
                    )
                ) {

                    Text(
                        text = "SNAPSHOT",
                        modifier = Modifier.padding(
                            horizontal = 8.dp,
                            vertical = 5.dp
                        ),
                        color = SmartZonePrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = uiState.snapshot?.let {

                            "Captured: " +
                                    formatTimestamp(
                                        it.capturedAt
                                    )

                        } ?: "Waiting for snapshot",
                        color = SmartZoneTextMuted,
                        fontSize = 10.sp
                    )
                }

                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    tint = SmartZonePrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun RecentEventCard(
    event: SecurityEventResponse
) {

    val isEntry = event.eventType == "ZONE_ENTRY"

    val accent = if (isEntry) {
        SmartZoneDanger
    } else {
        SmartZoneSuccess
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZoneSurface,
        shape = RoundedCornerShape(14.dp)
    ) {

        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        accent.copy(alpha = 0.12f),
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {

                Icon(
                    imageVector = if (isEntry) {
                        Icons.Default.Login
                    } else {
                        Icons.Default.Logout
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    text = if (isEntry) {
                        "Restricted Zone Entry"
                    } else {
                        "Restricted Zone Exit"
                    },
                    color = SmartZoneTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    text = "${event.camera} • ${event.zone}",
                    color = SmartZoneTextSecondary,
                    fontSize = 10.sp
                )

                Spacer(Modifier.height(3.dp))

                Text(
                    text = formatTimestamp(
                        event.timestamp
                    ),
                    color = SmartZoneTextMuted,
                    fontSize = 10.sp
                )
            }

            Spacer(Modifier.width(6.dp))

            Text(
                text = if (isEntry) {
                    "ENTRY"
                } else {
                    "EXIT"
                },
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    action: String,
    onAction: () -> Unit
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment =
            Alignment.CenterVertically
    ) {

        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = SmartZoneTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )

        TextButton(
            onClick = onAction,
            contentPadding = PaddingValues(4.dp)
        ) {

            Text(
                text = action,
                color = SmartZonePrimary,
                fontSize = 12.sp
            )

            Spacer(Modifier.width(4.dp))

            Icon(
                imageVector =
                    Icons.Default.ChevronRight,
                contentDescription = null,
                tint = SmartZonePrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

fun formatTimestamp(
    timestamp: String
): String {

    return try {

        OffsetDateTime.parse(timestamp)
            .atZoneSameInstant(
                ZoneId.systemDefault()
            )
            .format(
                DateTimeFormatter.ofPattern(
                    "MMM dd, HH:mm:ss"
                )
            )

    } catch (e: Exception) {

        timestamp
    }
}