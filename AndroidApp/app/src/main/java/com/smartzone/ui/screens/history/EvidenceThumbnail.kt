
package com.smartzone.ui.screens.history

import android.graphics.Bitmap

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*

import androidx.compose.runtime.*

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.smartzone.data.remote.EvidenceImageLoader
import com.smartzone.ui.theme.*

import kotlinx.coroutines.CancellationException


private sealed interface EvidenceState {

    data object Loading : EvidenceState

    data object Missing : EvidenceState

    data object Unauthorized : EvidenceState

    data object Failed : EvidenceState

    data class Ready(
        val bitmap: Bitmap
    ) : EvidenceState
}


// =========================================
// EVIDENCE THUMBNAIL
// =========================================

@Composable
fun EvidenceThumbnail(

    imageUrl: String?,

    timestamp: String,

    imageLoader: EvidenceImageLoader,

    modifier: Modifier = Modifier

) {

    var retryCount by remember(
        imageUrl,
        timestamp,
        imageLoader
    ) {
        mutableIntStateOf(0)
    }

    var state by remember(
        imageUrl,
        timestamp,
        imageLoader
    ) {

        mutableStateOf<EvidenceState>(

            if (imageUrl.isNullOrBlank()) {

                EvidenceState.Missing

            } else {

                imageLoader.getCachedImage(
                    imageUrl,
                    timestamp
                )?.let {

                    EvidenceState.Ready(it)

                } ?: EvidenceState.Loading
            }
        )
    }


    // =====================================
    // LOAD EVIDENCE
    // =====================================

    LaunchedEffect(
        imageUrl,
        timestamp,
        imageLoader,
        retryCount
    ) {

        if (imageUrl.isNullOrBlank()) {

            state = EvidenceState.Missing

            return@LaunchedEffect
        }

        val cached =
            imageLoader.getCachedImage(
                imageUrl,
                timestamp
            )

        if (cached != null) {

            state = EvidenceState.Ready(cached)

            return@LaunchedEffect
        }

        state = EvidenceState.Loading

        try {

            val bitmap =
                imageLoader.loadImage(
                    imageUrl,
                    timestamp
                )

            state = EvidenceState.Ready(bitmap)

        } catch (e: CancellationException) {

            throw e

        } catch (e: SecurityException) {

            state = EvidenceState.Unauthorized

        } catch (e: Exception) {

            state = if (
                e.message?.contains("(404)") == true
            ) {

                EvidenceState.Missing

            } else {

                EvidenceState.Failed
            }
        }
    }


    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement =
            Arrangement.spacedBy(8.dp)
    ) {

        Box(

            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(shape)
                .background(SmartZoneBackground)
                .border(
                    width = 1.dp,
                    color = SmartZoneBorder,
                    shape = shape
                ),

            contentAlignment = Alignment.Center

        ) {

            when (val current = state) {

                is EvidenceState.Ready -> {

                    val image = remember(
                        current.bitmap
                    ) {

                        current.bitmap.asImageBitmap()
                    }

                    Image(

                        bitmap = image,

                        contentDescription =
                            "Captured security event evidence",

                        modifier =
                            Modifier.fillMaxSize(),

                        contentScale =
                            ContentScale.Fit
                    )
                }

                EvidenceState.Loading -> {

                    Column(

                        horizontalAlignment =
                            Alignment.CenterHorizontally,

                        verticalArrangement =
                            Arrangement.spacedBy(10.dp)

                    ) {

                        CircularProgressIndicator(

                            modifier =
                                Modifier.size(25.dp),

                            color = SmartZonePrimary,

                            strokeWidth = 2.dp
                        )

                        Text(

                            text = "Loading evidence...",

                            color =
                                SmartZoneTextSecondary,

                            fontSize = 11.sp
                        )
                    }
                }

                EvidenceState.Missing -> {

                    EvidencePlaceholder(

                        icon = Icons.Default.Image,

                        message =
                            "Evidence unavailable"
                    )
                }

                EvidenceState.Unauthorized -> {

                    EvidencePlaceholder(

                        icon = Icons.Default.Lock,

                        message =
                            "Evidence access denied"
                    )
                }

                EvidenceState.Failed -> {

                    EvidencePlaceholder(

                        icon = Icons.Default.Warning,

                        message =
                            "Unable to load evidence",

                        onRetry = {

                            retryCount++
                        }
                    )
                }
            }
        }


        // =================================
        // EVIDENCE FOOTER
        // =================================

        if (state is EvidenceState.Ready) {

            Row(

                modifier = Modifier.fillMaxWidth(),

                verticalAlignment =
                    Alignment.CenterVertically

            ) {

                Icon(

                    imageVector =
                        Icons.Default.Image,

                    contentDescription = null,

                    tint = SmartZonePrimary,

                    modifier = Modifier.size(15.dp)
                )

                Spacer(Modifier.width(6.dp))

                Text(

                    text = "Captured evidence",

                    color = SmartZonePrimary,

                    fontSize = 11.sp,

                    modifier = Modifier.weight(1f)
                )

                Icon(

                    imageVector =
                        Icons.Default.Lock,

                    contentDescription = null,

                    tint = SmartZoneTextMuted,

                    modifier = Modifier.size(13.dp)
                )

                Spacer(Modifier.width(5.dp))

                Text(

                    text = "Protected",

                    color = SmartZoneTextMuted,

                    fontSize = 10.sp
                )
            }
        }
    }
}


// =========================================
// EVIDENCE PLACEHOLDER
// =========================================

@Composable
private fun EvidencePlaceholder(

    icon: ImageVector,

    message: String,

    onRetry: (() -> Unit)? = null

) {

    Column(

        modifier = Modifier.padding(12.dp),

        horizontalAlignment =
            Alignment.CenterHorizontally,

        verticalArrangement =
            Arrangement.spacedBy(8.dp)

    ) {

        Icon(

            imageVector = icon,

            contentDescription = null,

            tint = SmartZoneTextMuted,

            modifier = Modifier.size(30.dp)
        )

        Text(

            text = message,

            color = SmartZoneTextSecondary,

            fontSize = 12.sp,

            textAlign = TextAlign.Center
        )

        if (onRetry != null) {

            OutlinedButton(

                onClick = onRetry,

                shape =
                    RoundedCornerShape(8.dp),

                contentPadding =
                    PaddingValues(
                        horizontal = 14.dp,
                        vertical = 4.dp
                    )

            ) {

                Icon(

                    imageVector =
                        Icons.Default.Refresh,

                    contentDescription = null,

                    tint = SmartZonePrimary,

                    modifier =
                        Modifier.size(15.dp)
                )

                Spacer(Modifier.width(6.dp))

                Text(

                    text = "Retry",

                    color = SmartZonePrimary,

                    fontSize = 11.sp
                )
            }
        }
    }
}
