
package com.smartzone.ui.screens.details

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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

import com.smartzone.data.model.SecurityEventResponse
import com.smartzone.data.remote.EvidenceImageLoader
import com.smartzone.ui.screens.history.EvidenceThumbnail
import com.smartzone.ui.theme.*
import com.smartzone.viewmodel.EventDetailsViewModel
import com.smartzone.viewmodel.EventDetailsUiState

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale


// =========================================
// EVENT DETAILS SCREEN
// =========================================

@Composable
fun EventDetailsScreen(
    eventId: Int,
    viewModel: EventDetailsViewModel,
    imageLoader: EvidenceImageLoader,
    onBack: () -> Unit
) {

    val uiState by viewModel.uiState
        .collectAsStateWithLifecycle()

    val currentOnBack by rememberUpdatedState(
        onBack
    )

    var showEvidenceViewer by rememberSaveable(
        eventId
    ) {

        mutableStateOf(false)
    }

    val detailsScrollState =
        rememberScrollState()


    // =====================================
    // LOAD SELECTED EVENT
    // =====================================

    LaunchedEffect(eventId, viewModel) {

        viewModel.loadEvent(eventId)
    }

    val matchesSelectedEvent =
        uiState.eventId == eventId

    val event = uiState.event?.takeIf {

        matchesSelectedEvent && it.id == eventId
    }


    // =====================================
    // BACK NAVIGATION
    // =====================================

    BackHandler {

        if (showEvidenceViewer) {

            showEvidenceViewer = false

        } else {

            currentOnBack()
        }
    }


    // =====================================
    // FULL-SCREEN EVIDENCE NAVIGATION
    // =====================================

    if (
        showEvidenceViewer &&
        event != null &&
        !uiState.sessionExpired
    ) {

        EvidenceViewerScreen(

            event = event,

            imageLoader = imageLoader,

            onBack = {

                showEvidenceViewer = false
            }
        )

        return
    }


    // =====================================
    // EVENT DETAILS LAYOUT
    // =====================================

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SmartZoneBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {

        EventDetailsHeader(

            isBusy = uiState.isBusy,

            refreshEnabled =
                matchesSelectedEvent &&
                        !uiState.sessionExpired,

            onBack = currentOnBack,

            onRefresh = viewModel::refresh
        )

        HorizontalDivider(
            color = SmartZoneBorder
        )

        if (
            matchesSelectedEvent &&
            uiState.isRefreshing
        ) {

            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = SmartZonePrimary,
                trackColor = SmartZoneSurface
            )
        }

        when {

            uiState.sessionExpired -> {

                DetailsStateContent(
                    icon = Icons.Default.Lock,
                    title = "Session Expired",
                    message =
                        "Please sign in again to continue.",
                    accent = SmartZoneDanger,
                    onBack = currentOnBack
                )
            }

            !matchesSelectedEvent ||
                    (uiState.isLoading && event == null) -> {

                DetailsLoadingContent()
            }

            uiState.isNotFound -> {

                DetailsStateContent(
                    icon = Icons.Default.SearchOff,
                    title = "Event Not Found",
                    message =
                        "This security event is no longer available.",
                    accent = SmartZoneWarning,
                    onRetry = viewModel::retry,
                    onBack = currentOnBack
                )
            }

            event != null -> {

                key(event.id) {

                    EventDetailsContent(

                        event = event,

                        uiState = uiState,

                        imageLoader = imageLoader,

                        scrollState = detailsScrollState,

                        onRetry = viewModel::retry,

                        onOpenEvidence = {

                            if (
                                !event.imageUrl.isNullOrBlank()
                            ) {

                                showEvidenceViewer = true
                            }
                        }
                    )
                }
            }

            uiState.errorMessage != null -> {

                DetailsStateContent(
                    icon = Icons.Default.CloudOff,
                    title = "Unable to Load Event",
                    message = uiState.errorMessage
                        ?: "An unexpected error occurred.",
                    accent = SmartZoneWarning,
                    onRetry = viewModel::retry,
                    onBack = currentOnBack
                )
            }

            else -> {

                DetailsLoadingContent()
            }
        }
    }
}


// =========================================
// SCREEN HEADER
// =========================================

@Composable
private fun EventDetailsHeader(
    isBusy: Boolean,
    refreshEnabled: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 8.dp,
                vertical = 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {

        IconButton(onClick = onBack) {

            Icon(
                imageVector = Icons.Default.ArrowBack,
                contentDescription = "Back to history",
                tint = SmartZoneTextPrimary
            )
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = "Event Details",
                color = SmartZoneTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(3.dp))

            Text(
                text = "Security event information",
                color = SmartZoneTextSecondary,
                fontSize = 11.sp
            )
        }

        IconButton(
            onClick = onRefresh,
            enabled = refreshEnabled && !isBusy
        ) {

            if (isBusy) {

                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = SmartZonePrimary,
                    strokeWidth = 2.dp
                )

            } else {

                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh event",
                    tint = SmartZoneTextSecondary
                )
            }
        }
    }
}


// =========================================
// EVENT DETAILS CONTENT
// =========================================

@Composable
private fun EventDetailsContent(
    event: SecurityEventResponse,
    uiState: EventDetailsUiState,
    imageLoader: EvidenceImageLoader,
    scrollState: androidx.compose.foundation.ScrollState,
    onRetry: () -> Unit,
    onOpenEvidence: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(18.dp),
        verticalArrangement =
            Arrangement.spacedBy(18.dp)
    ) {

        uiState.errorMessage?.let { message ->

            DetailsErrorBanner(
                message = message,
                onRetry = onRetry
            )
        }

        EventSummaryCard(event)

        EventEvidenceCard(
            event = event,
            imageLoader = imageLoader,
            onOpenEvidence = onOpenEvidence
        )

        DetectionInformationCard(event)

        RecordInformationCard(event)

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    tint = SmartZoneSuccess,
                    modifier = Modifier.size(16.dp)
                )

                Spacer(Modifier.width(6.dp))

                Text(
                    text = "Authenticated security record",
                    color = SmartZoneTextSecondary,
                    fontSize = 11.sp
                )
            }

            uiState.lastUpdated?.let { updatedAt ->

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "Last updated: " +
                            formatDetailsTime(
                                updatedAt.toString()
                            ),
                    color = SmartZoneTextMuted,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}


// =========================================
// EVENT SUMMARY CARD
// =========================================

@Composable
private fun EventSummaryCard(
    event: SecurityEventResponse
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

    val eventIcon = when {

        isEntry -> Icons.Default.Login

        isExit -> Icons.Default.Logout

        else -> Icons.Default.Info
    }

    val title = when {

        isEntry -> "Restricted Zone Entry"

        isExit -> "Restricted Zone Exit"

        else -> "Security Event"
    }

    val label = when {

        isEntry -> "ZONE ENTRY"

        isExit -> "ZONE EXIT"

        else -> "UNKNOWN EVENT"
    }

    val description = when {

        isEntry ->
            "A person was detected entering the restricted zone."

        isExit ->
            "The monitoring system detected that the restricted zone was no longer occupied."

        else ->
            "A security event was recorded."
    }

    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = accent.copy(alpha = 0.25f),
                shape = shape
            ),
        shape = shape,
        color = SmartZoneSurface
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .background(
                            accent.copy(alpha = 0.12f),
                            RoundedCornerShape(16.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {

                    Icon(
                        imageVector = eventIcon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = label,
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = title,
                        color = SmartZoneTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = formatDetailsDateTime(
                            event.timestamp
                        ),
                        color = SmartZoneTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            HorizontalDivider(
                color = SmartZoneBorder
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = description,
                color = SmartZoneTextSecondary,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
        }
    }
}


// =========================================
// EVIDENCE CARD
// =========================================

@Composable
private fun EventEvidenceCard(
    event: SecurityEventResponse,
    imageLoader: EvidenceImageLoader,
    onOpenEvidence: () -> Unit
) {

    val hasEvidence =
        !event.imageUrl.isNullOrBlank()

    Column {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Text(
                text = "Captured Evidence",
                color = SmartZoneTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )

            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = SmartZonePrimary,
                modifier = Modifier.size(15.dp)
            )

            Spacer(Modifier.width(5.dp))

            Text(
                text = "Protected",
                color = SmartZoneTextMuted,
                fontSize = 10.sp
            )
        }

        Spacer(Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SmartZoneSurface,
            shape = RoundedCornerShape(16.dp)
        ) {

            Column(
                modifier = Modifier.padding(12.dp)
            ) {

                EvidenceThumbnail(
                    imageUrl = event.imageUrl,
                    timestamp = event.timestamp,
                    imageLoader = imageLoader,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))


                // =========================
                // ACTIVE FULL EVIDENCE BUTTON
                // =========================

                Button(
                    onClick = onOpenEvidence,
                    enabled = hasEvidence,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SmartZonePrimary,
                        contentColor = SmartZoneBlack
                    )
                ) {

                    Icon(
                        imageVector = Icons.Default.Fullscreen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = "View Full Evidence",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = if (hasEvidence) {

                        "View original-resolution evidence with zoom controls."

                    } else {

                        "No evidence image is available."
                    },
                    color = SmartZoneTextMuted,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}


// =========================================
// DETECTION INFORMATION CARD
// =========================================

@Composable
private fun DetectionInformationCard(
    event: SecurityEventResponse
) {

    val confidenceValid =
        event.confidence.isFinite() &&
                event.confidence in 0.0..1.0

    val showConfidence =
        event.eventType == "ZONE_ENTRY" &&
                confidenceValid

    val confidenceText = when {

        event.eventType == "ZONE_EXIT" ->

            "Not applicable"

        showConfidence ->

            String.format(
                Locale.US,
                "%.1f%%",
                event.confidence * 100.0
            )

        else ->

            "Unavailable"
    }

    Column {

        DetailsSectionTitle(
            title = "Detection Information"
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SmartZoneSurface,
            shape = RoundedCornerShape(16.dp)
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                DetailsInfoRow(
                    icon = Icons.Default.Videocam,
                    label = "Camera",
                    value = safeDetailsText(
                        event.camera
                    )
                )

                DetailsDivider()

                DetailsInfoRow(
                    icon = Icons.Default.Shield,
                    label = "Restricted Zone",
                    value = safeDetailsText(
                        event.zone
                    )
                )

                DetailsDivider()

                DetailsInfoRow(
                    icon = Icons.Default.Person,
                    label = "Detected Object",
                    value = safeDetailsText(
                        event.objectClass
                    ).replaceFirstChar {
                        it.uppercase()
                    }
                )

                DetailsDivider()

                DetailsInfoRow(
                    icon = Icons.Default.Analytics,
                    label = "Confidence",
                    value = confidenceText,
                    valueColor = if (showConfidence) {
                        SmartZonePrimary
                    } else {
                        SmartZoneTextSecondary
                    }
                )

                if (showConfidence) {

                    Spacer(Modifier.height(14.dp))

                    LinearProgressIndicator(
                        progress = {
                            event.confidence.toFloat()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = SmartZonePrimary,
                        trackColor = SmartZoneBorder
                    )
                }

                DetailsDivider()

                DetailsInfoRow(
                    icon = Icons.Default.AccessTime,
                    label = "Detection Time",
                    value = formatDetailsTime(
                        event.timestamp
                    )
                )

                DetailsDivider()

                DetailsInfoRow(
                    icon = Icons.Default.CalendarToday,
                    label = "Detection Date",
                    value = formatDetailsDate(
                        event.timestamp
                    )
                )
            }
        }
    }
}


// =========================================
// RECORD INFORMATION CARD
// =========================================

@Composable
private fun RecordInformationCard(
    event: SecurityEventResponse
) {

    Column {

        DetailsSectionTitle(
            title = "Record Information"
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SmartZoneSurface,
            shape = RoundedCornerShape(16.dp)
        ) {

            Column(
                modifier = Modifier.padding(16.dp)
            ) {

                DetailsInfoRow(
                    icon = Icons.Default.Tag,
                    label = "Database ID",
                    value = "#${event.id}"
                )

                DetailsDivider()

                Text(
                    text = "Unique Event ID",
                    color = SmartZoneTextSecondary,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(8.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = SmartZonePrimary.copy(
                        alpha = 0.06f
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {

                    Text(
                        text = safeDetailsText(
                            event.eventId
                        ),
                        color = SmartZonePrimary,
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                DetailsDivider()

                DetailsInfoRow(
                    icon = Icons.Default.Schedule,
                    label = "Recorded At",
                    value = formatDetailsDateTime(
                        event.createdAt
                    )
                )

                DetailsDivider()

                DetailsInfoRow(
                    icon = Icons.Default.CheckCircle,
                    label = "Record Status",
                    value = "Recorded",
                    valueColor = SmartZoneSuccess
                )
            }
        }
    }
}


// =========================================
// REUSABLE INFORMATION ROW
// =========================================

@Composable
private fun DetailsInfoRow(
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
            modifier = Modifier.size(18.dp)
        )

        Spacer(Modifier.width(9.dp))

        Text(
            text = label,
            color = SmartZoneTextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )

        Spacer(Modifier.width(10.dp))

        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.1f)
        )
    }
}


@Composable
private fun DetailsDivider() {

    HorizontalDivider(
        modifier = Modifier.padding(
            vertical = 14.dp
        ),
        color = SmartZoneBorder
    )
}


@Composable
private fun DetailsSectionTitle(
    title: String
) {

    Text(
        text = title,
        color = SmartZoneTextPrimary,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    )

    Spacer(Modifier.height(12.dp))
}


// =========================================
// LOADING STATE
// =========================================

@Composable
private fun DetailsLoadingContent() {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        CircularProgressIndicator(
            color = SmartZonePrimary,
            modifier = Modifier.size(38.dp),
            strokeWidth = 3.dp
        )

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Loading Event Details",
            color = SmartZoneTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Retrieving the selected security record...",
            color = SmartZoneTextSecondary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}


// =========================================
// ERROR AND NOT FOUND STATE
// =========================================

@Composable
private fun DetailsStateContent(
    icon: ImageVector,
    title: String,
    message: String,
    accent: Color,
    onRetry: (() -> Unit)? = null,
    onBack: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(
                rememberScrollState()
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Box(
            modifier = Modifier
                .size(80.dp)
                .background(
                    accent.copy(alpha = 0.1f),
                    RoundedCornerShape(22.dp)
                ),
            contentAlignment = Alignment.Center
        ) {

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = title,
            color = SmartZoneTextPrimary,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = message,
            color = SmartZoneTextSecondary,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(24.dp))

        if (onRetry != null) {

            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SmartZonePrimary,
                    contentColor = SmartZoneBlack
                )
            ) {

                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )

                Spacer(Modifier.width(8.dp))

                Text("Try Again")
            }

            Spacer(Modifier.height(10.dp))
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {

            Text(
                text = "Back to History",
                color = SmartZonePrimary
            )
        }
    }
}


// =========================================
// NON-BLOCKING REFRESH ERROR
// =========================================

@Composable
private fun DetailsErrorBanner(
    message: String,
    onRetry: () -> Unit
) {

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZoneWarning.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp)
    ) {

        Column(
            modifier = Modifier.padding(14.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = SmartZoneWarning,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(Modifier.width(10.dp))

                Text(
                    text = "Unable to refresh",
                    color = SmartZoneWarning,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = message,
                color = SmartZoneTextSecondary,
                fontSize = 12.sp
            )

            Text(
                text = "Showing previously loaded information.",
                color = SmartZoneTextMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 6.dp)
            )

            TextButton(
                onClick = onRetry
            ) {

                Text(
                    text = "Retry",
                    color = SmartZonePrimary
                )
            }
        }
    }
}


// =========================================
// SAFE TEXT FORMATTING
// =========================================

private fun safeDetailsText(
    value: String?
): String {

    return value
        ?.takeIf { it.isNotBlank() }
        ?: "Unavailable"
}


// =========================================
// DATE AND TIME FORMATTING
// =========================================

private fun formatDetailsDateTime(
    timestamp: String?
): String {

    if (timestamp.isNullOrBlank()) {

        return "Unavailable"
    }

    return try {

        OffsetDateTime.parse(timestamp)
            .atZoneSameInstant(
                ZoneId.systemDefault()
            )
            .format(
                DateTimeFormatter.ofPattern(
                    "dd MMM yyyy · HH:mm:ss",
                    Locale.ENGLISH
                )
            )

    } catch (e: Exception) {

        "Unavailable"
    }
}


private fun formatDetailsDate(
    timestamp: String?
): String {

    if (timestamp.isNullOrBlank()) {

        return "Unavailable"
    }

    return try {

        OffsetDateTime.parse(timestamp)
            .atZoneSameInstant(
                ZoneId.systemDefault()
            )
            .format(
                DateTimeFormatter.ofPattern(
                    "dd MMM yyyy",
                    Locale.ENGLISH
                )
            )

    } catch (e: Exception) {

        "Unavailable"
    }
}


private fun formatDetailsTime(
    timestamp: String?
): String {

    if (timestamp.isNullOrBlank()) {

        return "Unavailable"
    }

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

        "Unavailable"
    }
}
