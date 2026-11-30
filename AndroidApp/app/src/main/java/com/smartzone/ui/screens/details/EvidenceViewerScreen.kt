
package com.smartzone.ui.screens.details

import android.graphics.Bitmap

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*

import androidx.compose.material3.*

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.smartzone.data.model.SecurityEventResponse
import com.smartzone.data.remote.EvidenceImageLoader
import com.smartzone.ui.theme.*

import kotlinx.coroutines.CancellationException

import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale


// =========================================
// EVIDENCE VIEWER STATE
// =========================================

private sealed interface EvidenceViewerState {

    data object Loading : EvidenceViewerState

    data object Missing : EvidenceViewerState

    data object Unauthorized : EvidenceViewerState

    data class Ready(
        val bitmap: Bitmap
    ) : EvidenceViewerState

    data class Failed(
        val message: String
    ) : EvidenceViewerState
}


// =========================================
// FULL-SCREEN EVIDENCE VIEWER
// =========================================

@Composable
fun EvidenceViewerScreen(
    event: SecurityEventResponse,
    imageLoader: EvidenceImageLoader,
    onBack: () -> Unit
) {

    val currentOnBack by rememberUpdatedState(
        onBack
    )

    var retryCount by rememberSaveable(event.id) {

        mutableIntStateOf(0)
    }

    var viewerState by remember(
        event.id,
        event.imageUrl,
        event.timestamp,
        imageLoader
    ) {

        mutableStateOf<EvidenceViewerState>(
            EvidenceViewerState.Loading
        )
    }


    // =====================================
    // BACK NAVIGATION
    // =====================================

    BackHandler {

        currentOnBack()
    }


    // =====================================
    // LOAD ORIGINAL EVIDENCE
    // =====================================

    LaunchedEffect(
        event.id,
        event.imageUrl,
        event.timestamp,
        imageLoader,
        retryCount
    ) {

        val imageUrl = event.imageUrl

        if (imageUrl.isNullOrBlank()) {

            viewerState =
                EvidenceViewerState.Missing

            return@LaunchedEffect
        }

        viewerState =
            EvidenceViewerState.Loading

        try {

            val bitmap =
                imageLoader.loadOriginalImage(

                    imageUrl = imageUrl,

                    timestamp = event.timestamp
                )

            viewerState =
                EvidenceViewerState.Ready(bitmap)

        } catch (e: CancellationException) {

            throw e

        } catch (e: SecurityException) {

            viewerState =
                EvidenceViewerState.Unauthorized

        } catch (e: Exception) {

            viewerState = if (
                e.message?.contains("404") == true
            ) {

                EvidenceViewerState.Missing

            } else {

                EvidenceViewerState.Failed(

                    "Unable to load the evidence image. " +
                            "Check your connection and try again."
                )
            }
        }
    }


    // =====================================
    // SCREEN LAYOUT
    // =====================================

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SmartZoneBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {

        EvidenceViewerHeader(

            eventId = event.id,

            isLoading =
                viewerState is EvidenceViewerState.Loading,

            onBack = currentOnBack,

            onRefresh = {
                retryCount++
            }
        )

        HorizontalDivider(
            color = SmartZoneBorder
        )

        EvidenceEventInformation(event)


        // =================================
        // VIEWER CONTENT
        // =================================

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {

            when (val state = viewerState) {

                EvidenceViewerState.Loading -> {

                    EvidenceLoadingState()
                }

                EvidenceViewerState.Missing -> {

                    EvidenceErrorState(

                        icon = Icons.Default.ImageNotSupported,

                        title = "Evidence Not Available",

                        message =
                            "The evidence image could not be found.",

                        onRetry = {
                            retryCount++
                        },

                        onBack = currentOnBack
                    )
                }

                EvidenceViewerState.Unauthorized -> {

                    EvidenceErrorState(

                        icon = Icons.Default.Lock,

                        title = "Access Denied",

                        message =
                            "Your security key is not authorized " +
                                    "to retrieve this evidence.",

                        onRetry = null,

                        onBack = currentOnBack
                    )
                }

                is EvidenceViewerState.Failed -> {

                    EvidenceErrorState(

                        icon = Icons.Default.CloudOff,

                        title = "Unable to Load Evidence",

                        message = state.message,

                        onRetry = {
                            retryCount++
                        },

                        onBack = currentOnBack
                    )
                }

                is EvidenceViewerState.Ready -> {

                    key(event.id, retryCount) {

                        ZoomableEvidenceContent(

                            bitmap = state.bitmap
                        )
                    }
                }
            }
        }
    }
}


// =========================================
// VIEWER HEADER
// =========================================

@Composable
private fun EvidenceViewerHeader(
    eventId: Int,
    isLoading: Boolean,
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

        IconButton(
            onClick = onBack
        ) {

            Icon(
                imageVector = Icons.Default.ArrowBack,
                contentDescription = "Back to event details",
                tint = SmartZoneTextPrimary
            )
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {

            Text(
                text = "Evidence Viewer",
                color = SmartZoneTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(3.dp))

            Text(
                text = "Security event #$eventId",
                color = SmartZoneTextSecondary,
                fontSize = 11.sp
            )
        }

        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = "Protected evidence",
            tint = SmartZonePrimary,
            modifier = Modifier.size(18.dp)
        )

        IconButton(
            onClick = onRefresh,
            enabled = !isLoading
        ) {

            if (isLoading) {

                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = SmartZonePrimary,
                    strokeWidth = 2.dp
                )

            } else {

                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Reload evidence",
                    tint = SmartZoneTextSecondary
                )
            }
        }
    }
}


// =========================================
// EVENT INFORMATION
// =========================================

@Composable
private fun EvidenceEventInformation(
    event: SecurityEventResponse
) {

    val accent = when (event.eventType) {

        "ZONE_ENTRY" -> SmartZoneDanger

        "ZONE_EXIT" -> SmartZoneSuccess

        else -> SmartZoneWarning
    }

    val label = when (event.eventType) {

        "ZONE_ENTRY" -> "ZONE ENTRY"

        "ZONE_EXIT" -> "ZONE EXIT"

        else -> "SECURITY EVENT"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 16.dp,
                vertical = 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Surface(
            color = accent.copy(alpha = 0.12f),
            shape = RoundedCornerShape(8.dp)
        ) {

            Text(
                text = label,
                color = accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(
                    horizontal = 10.dp,
                    vertical = 7.dp
                )
            )
        }

        Spacer(Modifier.width(10.dp))

        Text(
            text = formatEvidenceTimestamp(
                event.timestamp
            ),
            color = SmartZoneTextSecondary,
            fontSize = 10.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}


// =========================================
// ZOOMABLE EVIDENCE CONTENT
// =========================================

@Composable
private fun ZoomableEvidenceContent(
    bitmap: Bitmap
) {

    var scale by remember {

        mutableFloatStateOf(1f)
    }

    var offset by remember {

        mutableStateOf(Offset.Zero)
    }

    var viewportWidth by remember {

        mutableFloatStateOf(0f)
    }

    var viewportHeight by remember {

        mutableFloatStateOf(0f)
    }

    val imageBitmap = remember(bitmap) {

        bitmap.asImageBitmap()
    }


    // =====================================
    // PAN BOUNDARY CALCULATION
    // =====================================

    fun constrainOffset(
        proposedOffset: Offset,
        currentScale: Float
    ): Offset {

        if (
            currentScale <= 1f ||
            viewportWidth <= 0f ||
            viewportHeight <= 0f
        ) {

            return Offset.Zero
        }

        val fitScale = minOf(

            viewportWidth / bitmap.width.toFloat(),

            viewportHeight / bitmap.height.toFloat()
        )

        val displayedWidth =
            bitmap.width * fitScale * currentScale

        val displayedHeight =
            bitmap.height * fitScale * currentScale

        val maxX =
            ((displayedWidth - viewportWidth) / 2f)
                .coerceAtLeast(0f)

        val maxY =
            ((displayedHeight - viewportHeight) / 2f)
                .coerceAtLeast(0f)

        return Offset(

            x = proposedOffset.x.coerceIn(
                -maxX,
                maxX
            ),

            y = proposedOffset.y.coerceIn(
                -maxY,
                maxY
            )
        )
    }


    // =====================================
    // BUTTON ZOOM CONTROL
    // =====================================

    fun updateZoom(newScale: Float) {

        val targetScale =
            newScale.coerceIn(1f, 5f)

        val ratio = targetScale / scale

        offset = constrainOffset(
            proposedOffset = offset * ratio,
            currentScale = targetScale
        )

        scale = targetScale
    }


    // =====================================
    // RESET ZOOM
    // =====================================

    fun resetZoom() {

        scale = 1f

        offset = Offset.Zero
    }


    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                horizontal = 12.dp
            )
    ) {


        // =================================
        // ORIGINAL IMAGE VIEWPORT
        // =================================

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(SmartZoneBlack)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {

            val density =
                androidx.compose.ui.platform.LocalDensity.current

            val widthPx = with(density) {

                maxWidth.toPx()
            }

            val heightPx = with(density) {

                maxHeight.toPx()
            }

            LaunchedEffect(widthPx, heightPx) {

                viewportWidth = widthPx

                viewportHeight = heightPx

                offset = constrainOffset(
                    offset,
                    scale
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(
                        bitmap,
                        widthPx,
                        heightPx
                    ) {

                        detectTransformGestures {
                                centroid,
                                pan,
                                zoom,
                                _ ->

                            val oldScale = scale

                            val newScale =
                                (oldScale * zoom)
                                    .coerceIn(1f, 5f)

                            val ratio =
                                newScale / oldScale

                            val center = Offset(
                                widthPx / 2f,
                                heightPx / 2f
                            )

                            val focus =
                                centroid - center

                            val newOffset =

                                offset * ratio +

                                        focus * (1f - ratio) +

                                        pan

                            scale = newScale

                            offset = constrainOffset(
                                proposedOffset = newOffset,
                                currentScale = newScale
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {

                Image(
                    bitmap = imageBitmap,
                    contentDescription =
                        "Original security evidence",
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


            // ZOOM INDICATOR

            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(8.dp)
            ) {

                Text(
                    text = String.format(
                        Locale.US,
                        "%.1f×",
                        scale
                    ),
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(
                        horizontal = 10.dp,
                        vertical = 6.dp
                    )
                )
            }
        }

        Spacer(Modifier.height(12.dp))


        // =================================
        // ZOOM CONTROLS
        // =================================

        EvidenceZoomControls(

            scale = scale,

            onZoomOut = {
                updateZoom(scale - 0.5f)
            },

            onZoomIn = {
                updateZoom(scale + 0.5f)
            },

            onReset = {
                resetZoom()
            }
        )

        Spacer(Modifier.height(10.dp))


        // =================================
        // IMAGE INFORMATION
        // =================================

        EvidenceImageInformation(
            bitmap = bitmap
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = "Pinch to zoom · Drag to pan · Reset zoom",
            color = SmartZoneTextMuted,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))
    }
}


// =========================================
// ZOOM CONTROL BUTTONS
// =========================================

@Composable
private fun EvidenceZoomControls(
    scale: Float,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onReset: () -> Unit
) {

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZoneSurface,
        shape = RoundedCornerShape(14.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {

            IconButton(
                onClick = onZoomOut,
                enabled = scale > 1f
            ) {

                Icon(
                    imageVector = Icons.Default.ZoomOut,
                    contentDescription = "Zoom out",
                    tint = if (scale > 1f) {
                        SmartZonePrimary
                    } else {
                        SmartZoneTextMuted
                    }
                )
            }

            Text(
                text = String.format(
                    Locale.US,
                    "%.1f×",
                    scale
                ),
                color = SmartZonePrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            IconButton(
                onClick = onZoomIn,
                enabled = scale < 5f
            ) {

                Icon(
                    imageVector = Icons.Default.ZoomIn,
                    contentDescription = "Zoom in",
                    tint = if (scale < 5f) {
                        SmartZonePrimary
                    } else {
                        SmartZoneTextMuted
                    }
                )
            }

            IconButton(
                onClick = onReset
            ) {

                Icon(
                    imageVector = Icons.Default.FitScreen,
                    contentDescription = "Reset zoom",
                    tint = SmartZoneTextSecondary
                )
            }
        }
    }
}


// =========================================
// ORIGINAL IMAGE INFORMATION
// =========================================

@Composable
private fun EvidenceImageInformation(
    bitmap: Bitmap
) {

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SmartZoneSurface,
        shape = RoundedCornerShape(14.dp)
    ) {

        Column(
            modifier = Modifier.padding(12.dp)
        ) {

            EvidenceInformationRow(
                label = "Image resolution",
                value = "${bitmap.width} × ${bitmap.height}"
            )

            HorizontalDivider(
                modifier = Modifier.padding(
                    vertical = 8.dp
                ),
                color = SmartZoneBorder
            )

            EvidenceInformationRow(
                label = "Image quality",
                value = "Original"
            )

            HorizontalDivider(
                modifier = Modifier.padding(
                    vertical = 8.dp
                ),
                color = SmartZoneBorder
            )

            EvidenceInformationRow(
                label = "Access",
                value = "Authenticated",
                valueColor = SmartZoneSuccess
            )
        }
    }
}


@Composable
private fun EvidenceInformationRow(
    label: String,
    value: String,
    valueColor: Color = SmartZoneTextPrimary
) {

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Text(
            text = label,
            color = SmartZoneTextSecondary,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}


// =========================================
// LOADING STATE
// =========================================

@Composable
private fun EvidenceLoadingState() {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        CircularProgressIndicator(
            color = SmartZonePrimary,
            modifier = Modifier.size(40.dp),
            strokeWidth = 3.dp
        )

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Loading Original Evidence",
            color = SmartZoneTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Retrieving the protected image...",
            color = SmartZoneTextSecondary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}


// =========================================
// ERROR STATE
// =========================================

@Composable
private fun EvidenceErrorState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    onRetry: (() -> Unit)?,
    onBack: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Box(
            modifier = Modifier
                .size(80.dp)
                .background(
                    SmartZoneWarning.copy(alpha = 0.1f),
                    RoundedCornerShape(20.dp)
                ),
            contentAlignment = Alignment.Center
        ) {

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SmartZoneWarning,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = title,
            color = SmartZoneTextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = message,
            color = SmartZoneTextSecondary,
            fontSize = 13.sp,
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
                    contentDescription = null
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
                text = "Back to Event Details",
                color = SmartZonePrimary
            )
        }
    }
}


// =========================================
// TIMESTAMP FORMATTING
// =========================================

private fun formatEvidenceTimestamp(
    timestamp: String
): String {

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
