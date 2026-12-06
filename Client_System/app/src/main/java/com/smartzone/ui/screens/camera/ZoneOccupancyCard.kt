
package com.smartzone.ui.screens.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.smartzone.ui.theme.*
import com.smartzone.viewmodel.DashboardUiState
import com.smartzone.ui.screens.dashboard.formatTimestamp

import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime


// =========================================
// ZONE OCCUPANCY CONFIGURATION
// =========================================

private const val ZONE_STALE_SECONDS = 20L

private const val HEARTBEAT_STALE_SECONDS = 30L

private const val MAX_FUTURE_SKEW_SECONDS = 5L


// =========================================
// ZONE OCCUPANCY STATE
// =========================================

private enum class ZoneOccupancyState {
    CLEAR,
    OCCUPIED,
    UNKNOWN
}

private data class ZonePresentation(
    val state: ZoneOccupancyState,
    val title: String,
    val description: String,
    val color: Color,
    val icon: ImageVector
)


// =========================================
// ZONE OCCUPANCY CARD
// =========================================

@Composable
fun ZoneOccupancyCard(
    uiState: DashboardUiState,
    currentTime: Instant,
    modifier: Modifier = Modifier
) {

    val camera = uiState.camera

    val observationAge = calculateZoneAge(
        timestamp = camera?.zoneUpdatedAt,
        currentTime = currentTime
    )

    val heartbeatAge = calculateZoneAge(
        timestamp = camera?.lastSeen,
        currentTime = currentTime
    )

    val presentation = resolveZonePresentation(
        uiState = uiState,
        observationAge = observationAge,
        heartbeatAge = heartbeatAge
    )

    val accent = presentation.color

    val shape = RoundedCornerShape(16.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.30f),
                shape = shape
            ),
        color = accent.copy(alpha = 0.08f),
        shape = shape
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            // =====================================
            // OCCUPANCY HEADER
            // =====================================

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Text(
                    text = "RESTRICTED ZONE",
                    color = SmartZoneTextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )

                Spacer(Modifier.weight(1f))

                ZoneStatusChip(
                    state = presentation.state,
                    color = accent
                )
            }

            Spacer(Modifier.height(16.dp))

            // =====================================
            // OCCUPANCY STATUS
            // =====================================

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .background(
                            color = accent.copy(
                                alpha = 0.12f
                            ),
                            shape = RoundedCornerShape(
                                14.dp
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {

                    Icon(
                        imageVector = presentation.icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(Modifier.width(13.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = presentation.title,
                        color = accent,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = presentation.description,
                        color = SmartZoneTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            Spacer(Modifier.height(15.dp))

            HorizontalDivider(
                color = accent.copy(alpha = 0.15f)
            )

            Spacer(Modifier.height(12.dp))

            // =====================================
            // OBSERVATION INFORMATION
            // =====================================

            ZoneInformationRow(
                label = "Monitored Zone",
                value = "Zone A"
            )

            Spacer(Modifier.height(9.dp))

            ZoneInformationRow(
                label = "Last Observation",
                value = camera?.zoneUpdatedAt?.let {
                    formatTimestamp(it)
                } ?: "Unavailable"
            )

            Spacer(Modifier.height(9.dp))

            ZoneInformationRow(
                label = "Observation Age",
                value = formatZoneAge(
                    observationAge
                )
            )
        }
    }
}


// =========================================
// OCCUPANCY STATE RESOLUTION
// =========================================

private fun resolveZonePresentation(
    uiState: DashboardUiState,
    observationAge: Long?,
    heartbeatAge: Long?
): ZonePresentation {

    val camera = uiState.camera

    if (!uiState.isConnected) {

        return unknownPresentation(
            "Server connection unavailable."
        )
    }

    if (camera == null) {

        return unknownPresentation(
            "Waiting for camera status information."
        )
    }

    if (
        camera.status != "ONLINE" ||
        !camera.monitoringActive
    ) {

        return unknownPresentation(
            "Camera monitoring is currently offline."
        )
    }

    if (
        heartbeatAge == null ||
        heartbeatAge > HEARTBEAT_STALE_SECONDS
    ) {

        return unknownPresentation(
            "Camera heartbeat is outdated."
        )
    }

    if (observationAge == null) {

        return unknownPresentation(
            "Waiting for a valid zone observation."
        )
    }

    if (observationAge >= ZONE_STALE_SECONDS) {

        return unknownPresentation(
            "Zone observation is outdated. " +
                    "Waiting for a fresh update."
        )
    }

    return when (camera.zoneState) {

        "CLEAR" -> ZonePresentation(
            state = ZoneOccupancyState.CLEAR,
            title = "Zone Clear",
            description =
                "No person currently confirmed " +
                        "inside the restricted zone.",
            color = SmartZoneSuccess,
            icon = Icons.Default.Shield
        )

        "OCCUPIED" -> ZonePresentation(
            state = ZoneOccupancyState.OCCUPIED,
            title = "Zone Occupied",
            description =
                "Intrusion detected. A person is " +
                        "confirmed inside the restricted zone.",
            color = SmartZoneDanger,
            icon = Icons.Default.Warning
        )

        else -> unknownPresentation(
            "Zone occupancy is not confirmed. " +
                    "Waiting for the Edge System."
        )
    }
}


private fun unknownPresentation(
    message: String
): ZonePresentation {

    return ZonePresentation(
        state = ZoneOccupancyState.UNKNOWN,
        title = "Zone Status Unknown",
        description = message,
        color = SmartZoneWarning,
        icon = Icons.Default.Info
    )
}


// =========================================
// STATUS CHIP
// =========================================

@Composable
private fun ZoneStatusChip(
    state: ZoneOccupancyState,
    color: Color
) {

    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp)
    ) {

        Row(
            modifier = Modifier.padding(
                horizontal = 9.dp,
                vertical = 5.dp
            ),
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(
                        color = color,
                        shape = RoundedCornerShape(50)
                    )
            )

            Spacer(Modifier.width(6.dp))

            Text(
                text = state.name,
                color = color,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}


// =========================================
// INFORMATION ROW
// =========================================

@Composable
private fun ZoneInformationRow(
    label: String,
    value: String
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

        Spacer(Modifier.width(8.dp))

        Text(
            text = value,
            color = SmartZoneTextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}


// =========================================
// TIMESTAMP VALIDATION
// =========================================

private fun calculateZoneAge(
    timestamp: String?,
    currentTime: Instant
): Long? {

    if (timestamp.isNullOrBlank()) {
        return null
    }

    return try {

        val observationTime =
            OffsetDateTime.parse(timestamp).toInstant()

        val age = Duration.between(
            observationTime,
            currentTime
        )

        if (
            age < Duration.ofSeconds(
                -MAX_FUTURE_SKEW_SECONDS
            )
        ) {

            null

        } else {

            age.seconds.coerceAtLeast(0L)
        }

    } catch (e: Exception) {

        null
    }
}


// =========================================
// OBSERVATION AGE FORMATTING
// =========================================

private fun formatZoneAge(
    seconds: Long?
): String {

    if (seconds == null) {
        return "Unavailable"
    }

    return when {

        seconds < 60L ->
            "${seconds}s ago"

        seconds < 3600L ->
            "${seconds / 60}m ${seconds % 60}s ago"

        seconds < 86400L ->
            "${seconds / 3600}h " +
                    "${(seconds % 3600) / 60}m ago"

        else ->
            "${seconds / 86400}d ago"
    }
}
