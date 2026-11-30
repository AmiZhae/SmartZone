package com.smartzone.data.remote

import android.graphics.Bitmap
import android.util.LruCache

import com.smartzone.data.local.SmartZoneSession

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

import java.io.IOException
import kotlin.math.roundToInt


// =========================================
// EVIDENCE CACHE STATISTICS
// =========================================

data class EvidenceCacheStats(
    val usedBytes: Int = 0,
    val maxBytes: Int = 16 * 1024 * 1024,
    val thumbnailCount: Int = 0
) {

    val availableBytes: Int
        get() = (maxBytes - usedBytes)
            .coerceAtLeast(0)

    val usedMiB: Double
        get() = usedBytes / (1024.0 * 1024.0)

    val maxMiB: Double
        get() = maxBytes / (1024.0 * 1024.0)

    val availableMiB: Double
        get() = availableBytes / (1024.0 * 1024.0)

    val utilization: Float
        get() = if (maxBytes > 0) {

            (usedBytes.toFloat() / maxBytes)
                .coerceIn(0f, 1f)

        } else {

            0f
        }

    val utilizationPercentage: Int
        get() = (utilization * 100).roundToInt()

    val isEmpty: Boolean
        get() = thumbnailCount == 0
}


// =========================================
// EVIDENCE IMAGE LOADER
// =========================================

class EvidenceImageLoader(
    private val session: SmartZoneSession
) {

    companion object {

        private const val CACHE_SIZE_BYTES =
            16 * 1024 * 1024

        private const val MAX_THUMBNAIL_WIDTH = 640

        private const val MAX_THUMBNAIL_HEIGHT = 480

        private const val MAX_CONCURRENT_DOWNLOADS = 3
    }


    // =====================================
    // CACHE AND DOWNLOAD MANAGEMENT
    // =====================================

    private val cacheLock = Any()

    @Volatile
    private var closed = false

    private var cacheGeneration = 0L

    private val downloadSemaphore =
        Semaphore(MAX_CONCURRENT_DOWNLOADS)

    private val imageCache =
        object : LruCache<String, Bitmap>(
            CACHE_SIZE_BYTES
        ) {

            override fun sizeOf(
                key: String,
                value: Bitmap
            ): Int {

                return value.allocationByteCount
            }
        }


    // =====================================
    // OBSERVABLE CACHE STATISTICS
    // =====================================

    private val _cacheStats =
        MutableStateFlow(
            EvidenceCacheStats(
                maxBytes = CACHE_SIZE_BYTES
            )
        )

    val cacheStats: StateFlow<EvidenceCacheStats> =
        _cacheStats.asStateFlow()


    // Must be called while holding cacheLock.

    private fun publishCacheStatsLocked() {

        _cacheStats.value = EvidenceCacheStats(

            usedBytes = imageCache.size(),

            maxBytes = imageCache.maxSize(),

            thumbnailCount =
                imageCache.snapshot().size
        )
    }


    // =====================================
    // CACHE KEY
    // =====================================

    private fun createCacheKey(
        imageUrl: String,
        timestamp: String
    ): String {

        return "$imageUrl|$timestamp"
    }


    // =====================================
    // RETRIEVE CACHED THUMBNAIL
    // =====================================

    fun getCachedImage(
        imageUrl: String?,
        timestamp: String
    ): Bitmap? {

        if (imageUrl.isNullOrBlank()) {

            return null
        }

        val key = createCacheKey(
            imageUrl,
            timestamp
        )

        return synchronized(cacheLock) {

            if (closed) {

                null

            } else {

                imageCache.get(key)
            }
        }
    }


    // =====================================
    // LOAD THUMBNAIL
    // =====================================

    suspend fun loadImage(
        imageUrl: String,
        timestamp: String
    ): Bitmap {

        ensureLoaderOpen()

        if (imageUrl.isBlank()) {

            throw IOException(
                "Evidence image is unavailable."
            )
        }

        val key = createCacheKey(
            imageUrl,
            timestamp
        )

        // Capture the generation before waiting
        // for an available download permit.

        val requestGeneration =
            synchronized(cacheLock) {

                ensureLoaderOpen()

                imageCache.get(key)?.let {

                    return it
                }

                cacheGeneration
            }

        return downloadSemaphore.withPermit {

            ensureLoaderOpen()

            val cachedImage = getCachedImage(
                imageUrl,
                timestamp
            )

            if (cachedImage != null) {

                return@withPermit cachedImage
            }

            val originalBitmap = downloadBitmap(
                imageUrl = imageUrl,
                timestamp = timestamp
            )

            val thumbnail = withContext(
                Dispatchers.Default
            ) {

                resizeThumbnail(originalBitmap)
            }

            synchronized(cacheLock) {

                ensureLoaderOpen()

                // Do not cache a thumbnail requested
                // before the most recent cache clear.

                if (
                    requestGeneration ==
                    cacheGeneration
                ) {

                    imageCache.put(
                        key,
                        thumbnail
                    )

                    publishCacheStatsLocked()
                }
            }

            thumbnail
        }
    }


    // =====================================
    // LOAD ORIGINAL RESOLUTION IMAGE
    // =====================================

    suspend fun loadOriginalImage(
        imageUrl: String,
        timestamp: String
    ): Bitmap {

        ensureLoaderOpen()

        if (imageUrl.isBlank()) {

            throw IOException(
                "Evidence image is unavailable."
            )
        }

        return downloadSemaphore.withPermit {

            ensureLoaderOpen()

            // Original images are not resized
            // or inserted into the thumbnail cache.

            val bitmap = downloadBitmap(
                imageUrl = imageUrl,
                timestamp = timestamp
            )

            ensureLoaderOpen()

            bitmap
        }
    }


    // =====================================
    // AUTHENTICATED IMAGE DOWNLOAD
    // =====================================

    private suspend fun downloadBitmap(
        imageUrl: String,
        timestamp: String
    ): Bitmap = withContext(Dispatchers.IO) {

        ensureActive()

        ensureLoaderOpen()

        val bitmap = RetrofitClient.downloadImage(

            serverUrl = session.serverUrl,

            imageUrl = imageUrl,

            securityKey = session.securityKey,

            capturedAt = timestamp
        )

        ensureActive()

        ensureLoaderOpen()

        bitmap
    }


    // =====================================
    // THUMBNAIL RESIZING
    // =====================================

    private fun resizeThumbnail(
        bitmap: Bitmap
    ): Bitmap {

        val originalWidth = bitmap.width

        val originalHeight = bitmap.height

        if (
            originalWidth <= MAX_THUMBNAIL_WIDTH &&
            originalHeight <= MAX_THUMBNAIL_HEIGHT
        ) {

            return bitmap
        }

        val widthRatio =
            MAX_THUMBNAIL_WIDTH.toFloat() /
                    originalWidth.toFloat()

        val heightRatio =
            MAX_THUMBNAIL_HEIGHT.toFloat() /
                    originalHeight.toFloat()

        val scale = minOf(
            widthRatio,
            heightRatio,
            1f
        )

        val targetWidth =
            (originalWidth * scale)
                .roundToInt()
                .coerceAtLeast(1)

        val targetHeight =
            (originalHeight * scale)
                .roundToInt()
                .coerceAtLeast(1)

        return Bitmap.createScaledBitmap(
            bitmap,
            targetWidth,
            targetHeight,
            true
        )
    }


    // =====================================
    // LOADER VALIDATION
    // =====================================

    private fun ensureLoaderOpen() {

        if (closed) {

            throw IOException(
                "Evidence image loader is closed."
            )
        }
    }


    // =====================================
    // CLEAR THUMBNAIL CACHE
    // =====================================

    fun clearCache() {

        synchronized(cacheLock) {

            if (closed) {

                return
            }

            cacheGeneration++

            imageCache.evictAll()

            publishCacheStatsLocked()
        }
    }


    // =====================================
    // SESSION CLEANUP
    // =====================================

    fun close() {

        synchronized(cacheLock) {

            closed = true

            cacheGeneration++

            imageCache.evictAll()

            publishCacheStatsLocked()
        }
    }
}