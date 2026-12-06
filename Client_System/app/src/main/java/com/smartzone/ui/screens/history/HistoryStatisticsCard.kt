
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

import com.smartzone.data.model.HistoryStatisticsResponse
import com.smartzone.data.model.SecurityEventResponse
import com.smartzone.ui.theme.*


// =========================================
// SERVER-SIDE HISTORY STATISTICS
// =========================================

@Composable
fun HistoryStatisticsCard(

    statistics: HistoryStatisticsResponse,

    dataAvailable: Boolean = true

) {

    Row(

        modifier = Modifier.fillMaxWidth(),

        horizontalArrangement =
            Arrangement.spacedBy(10.dp)

    ) {

        HistoryStatisticItem(

            modifier = Modifier.weight(1f),

            title = "Total Events",

            value = if (dataAvailable) {

                statistics.totalEvents.toString()

            } else {

                "—"
            },

            icon = Icons.Default.History,

            accent = SmartZonePrimary
        )

        HistoryStatisticItem(

            modifier = Modifier.weight(1f),

            title = "Zone Entries",

            value = if (dataAvailable) {

                statistics.zoneEntries.toString()

            } else {

                "—"
            },

            icon = Icons.Default.Login,

            accent = SmartZoneDanger
        )

        HistoryStatisticItem(

            modifier = Modifier.weight(1f),

            title = "Zone Exits",

            value = if (dataAvailable) {

                statistics.zoneExits.toString()

            } else {

                "—"
            },

            icon = Icons.Default.Logout,

            accent = SmartZoneSuccess
        )
    }
}


// =========================================
// BACKWARD COMPATIBILITY
// =========================================

@Composable
fun HistoryStatisticsCard(

    events: List<SecurityEventResponse>,

    dataAvailable: Boolean = true

) {

    HistoryStatisticsCard(

        statistics = HistoryStatisticsResponse(

            totalEvents = events.size,

            zoneEntries = events.count {

                it.eventType == "ZONE_ENTRY"
            },

            zoneExits = events.count {

                it.eventType == "ZONE_EXIT"
            }
        ),

        dataAvailable = dataAvailable
    )
}


// =========================================
// INDIVIDUAL STATISTIC ITEM
// =========================================

@Composable
private fun HistoryStatisticItem(

    modifier: Modifier = Modifier,

    title: String,

    value: String,

    icon: ImageVector,

    accent: Color

) {

    val shape = RoundedCornerShape(16.dp)

    Surface(

        modifier = modifier

            .height(118.dp)

            .border(

                width = 1.dp,

                color = SmartZoneBorder,

                shape = shape
            ),

        color = SmartZoneSurface,

        shape = shape

    ) {

        Column(

            modifier = Modifier.padding(12.dp)

        ) {

            Box(

                modifier = Modifier

                    .size(32.dp)

                    .background(

                        color = accent.copy(
                            alpha = 0.12f
                        ),

                        shape = RoundedCornerShape(
                            9.dp
                        )
                    ),

                contentAlignment = Alignment.Center

            ) {

                Icon(

                    imageVector = icon,

                    contentDescription = null,

                    tint = accent,

                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(Modifier.weight(1f))

            Text(

                text = value,

                color = accent,

                fontSize = 25.sp,

                fontWeight = FontWeight.Bold,

                maxLines = 1
            )

            Spacer(Modifier.height(4.dp))

            Text(

                text = title,

                color = SmartZoneTextSecondary,

                fontSize = 11.sp,

                fontWeight = FontWeight.Medium
            )
        }
    }
}
