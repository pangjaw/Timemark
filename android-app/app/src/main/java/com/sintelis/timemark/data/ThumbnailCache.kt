package com.sintelis.timemark.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.sintelis.timemark.domain.thumbnailCacheKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ThumbnailCache {

    // ~40 MB; RGB_565 = 2 byte/px (bukan 4), jadi hitungan KB yang benar.
    private val maxKb = 40 * 1024
    private val cache = object : LruCache<String, ImageBitmap>(maxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.width * value.height * 2) / 1024
        }
    }

    /**
     * Muat thumbnail di IO thread. `cacheKeyHint` dipakai Composable untuk menandai
     * perubahan file (stamp ulang) tanpa memanggil `File.lastModified()` di main thread.
     */
    suspend fun load(path: String, maxDimensionPx: Int, cacheKeyHint: Long = 0L): ImageBitmap? {
        if (path.isBlank()) return null
        return withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.exists()) return@withContext null

            val version = if (cacheKeyHint != 0L) cacheKeyHint else file.lastModified()
            val key = thumbnailCacheKey(path, version, maxDimensionPx)
            cache.get(key)?.let { return@withContext it }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)

            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@withContext null
            val imageBitmap = decoded.asImageBitmap()
            cache.put(key, imageBitmap)
            imageBitmap
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = maxOf(width, height)
        if (largest > maxDim && maxDim > 0) {
            while ((largest / (inSampleSize * 2)) >= maxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

/**
 * @param cacheKeyHint versi file ([com.sintelis.timemark.domain.CapturedSlotPhoto.captureVersion]),
 *   dihitung di luar Composable tanpa disk I/O. 0 = pakai `File.lastModified()`.
 */
@Composable
fun rememberAsyncBitmap(
    path: String?,
    maxDimensionPx: Int = 160,
    cacheKeyHint: Long = 0L
): ImageBitmap? {
    val state by produceState<ImageBitmap?>(
        initialValue = null, path, maxDimensionPx, cacheKeyHint
    ) {
        value = if (path != null) ThumbnailCache.load(path, maxDimensionPx, cacheKeyHint) else null
    }
    return state
}
