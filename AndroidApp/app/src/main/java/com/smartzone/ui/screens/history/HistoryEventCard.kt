
package com.smartzone.ui.screens.history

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
import androidx.compose.foundation.clickable

import com.smartzone.data.model.SecurityEventResponse
import com.smartzone.ui.theme.*
import com.smartzone.data.remote.EvidenceImageLoader

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale


// =========================================
// HISTORY EVENT CARD
// =========================================

@Composable
fun HistoryEventCard(
    event: SecurityEventResponse,
    imageLoader: EvidenceImageLoader,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {

    val isEntry =
        event.eventType == "ZONE_ENTRY"

    val isExit =
        event.eventType == "ZONE_EXIT"

    val accent = when {

        isEntry -> SmartZoneDanger

        isExit -> SmartZoneSuccess

        else -> SmartZoneWarning
    }

    val title = when {

        isEntry -> "Restricted Zone Entry"

        isExit -> "Restricted Zone Exit"

        else -> "Security Event"
    }

    val eventIcon = when {

        isEntry -> Icons.Default.Login

        isExit -> Icons.Default.Logout

        else -> Icons.Default.Info
    }

    val statusLabel = when {

        isEntry -> "ENTRY"

        isExit -> "EXIT"

        else -> "UNKNOWN"
    }

    val shape = RoundedCornerShape(16.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = SmartZoneBorder,
                shape = shape
            ),
        onClick = onClick,
        color = SmartZoneSurface,
        shape = shape
    ) {

        Column(
            modifier = Modifier.padding(14.dp)
        ) {

            // =====================================
            // EVENT HEADER
            // =====================================

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = accent.copy(
                                alpha = 0.12f
                            ),
                            shape = RoundedCornerShape(
                                12.dp
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {

                    Icon(
                        imageVector = eventIcon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.width(11.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = title,
                        color = SmartZoneTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = formatHistoryTime(
                            event.timestamp
                        ),
                        color = SmartZoneTextSecondary,
                        fontSize = 11.sp
                    )
                }

                Spacer(Modifier.width(6.dp))

                EventTypeChip(
                    label = statusLabel,
                    accent = accent
                )

                Spacer(Modifier.width(6.dp))

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Open event details",
                    tint = SmartZoneTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(Modifier.height(14.dp))

            // =====================================
            // EVIDENCE THUMBNAIL
            // =====================================

            EvidenceThumbnail(
                imageUrl = event.imageUrl,
                timestamp = event.timestamp,
                imageLoader = imageLoader
            )

            Spacer(Modifier.height(14.dp))

            HorizontalDivider(
                color = SmartZoneBorder
            )

            Spacer(Modifier.height(12.dp))

            HorizontalDivider(
                color = SmartZoneBorder
            )

            Spacer(Modifier.height(12.dp))

            // =====================================
            // EVENT INFORMATION
            // =====================================

            EventInformationRow(
                icon = Icons.Default.Videocam,
                label = "Camera",
                value = event.camera
            )

            Spacer(Modifier.height(10.dp))

            EventInformationRow(
                icon = Icons.Default.Shield,
                label = "Zone",
                value = event.zone
            )

            Spacer(Modifier.height(10.dp))

            EventInformationRow(
                icon = Icons.Default.Person,
                label = "Object",
                value = event.objectClass
                    .replaceFirstChar {
                        it.uppercase()
                    }
            )

            Spacer(Modifier.height(10.dp))

            EventInformationRow(
                icon = Icons.Default.Analytics,
                label = "Confidence",
                value = formatEventConfidence(event),
                valueColor = if (
                    isEntry &&
                    event.confidence.isFinite() &&
                    event.confidence in 0.0..1.0
                ) {
                    SmartZonePrimary
                } else {
                    SmartZoneTextSecondary
                }
            )

            Spacer(Modifier.height(13.dp))

            HorizontalDivider(
                color = SmartZoneBorder
            )

            Spacer(Modifier.height(11.dp))

            Text(
                text = "ID: ${event.eventId}",
                color = SmartZoneTextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
        }
    }
}


// =========================================
// EVENT TYPE CHIP
// =========================================

@Composable
private fun EventTypeChip(
    label: String,
    accent: Color
) {

    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(7.dp)
    ) {

        Text(
            text = label,
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(
                horizontal = 9.dp,
                vertical = 6.dp
            )
        )
    }
}


// =========================================
// EVENT INFORMATION ROW
// =========================================

@Composable
private fun EventInformationRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color = SmartZoneTextPrimary
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SmartZoneTextMuted,
            modifier = Modifier.size(16.dp)
        )

        Spacer(Modifier.width(8.dp))

        Text(
            text = label,
            color = SmartZoneTextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.weight(0.4f)
        )

        Spacer(Modifier.width(8.dp))

        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.6f),
            textAlign =
                androidx.compose.ui.text.style.TextAlign.End
        )
    }
}


// =========================================
// EVENT CONFIDENCE
// =========================================

private fun formatEventConfidence(
    event: SecurityEventResponse
): String {

    if (event.eventType == "ZONE_EXIT") {

        return "Not applicable"
    }

    val confidence = event.confidence

    if (
        !confidence.isFinite() ||
        confidence !in 0.0..1.0
    ) {

        return "Unavailable"
    }

    return String.format(
        Locale.US,
        "%.1f%%",
        confidence * 100
    )
}


// =========================================
// LOCAL TIME FORMATTING
// =========================================

private fun formatHistoryTime(
    timestamp: String
): String {

    return try {

        OffsetDateTime.parse(timestamp)
            .atZoneSameInstant(
                ZoneId.systemDefault()
            )
            .format(
                DateTimeFormatter.ofPattern(
                    "HH:mm:ss",
                    Locale.ENGLISH
                )
            )

    } catch (e: Exception) {

        timestamp
    }
}
