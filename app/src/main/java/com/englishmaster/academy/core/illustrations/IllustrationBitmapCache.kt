package com.englishmaster.academy.core.illustrations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.util.LruCache
import com.englishmaster.academy.core.common.DispatcherProvider
import kotlinx.coroutines.withContext

/**
 * Dependency-free bundled-illustration decoder.
 *
 * - Reads only inside `assets/illustrations/` (path-traversal rejected).
 * - API 28+: `ImageDecoder` with `setTargetSampleSize` + software bitmap so WebP/PNG/JPEG keep transparency.
 * - API 26–27: two-pass `BitmapFactory` (`inJustDecodeBounds` then `inSampleSize`).
 * - Byte-bounded LRU (default ~24 MB of decoded RGBA_8888 pixels), all disk/decode work on `dispatchers.io`.
 */
class IllustrationBitmapCache(
    private val context: Context,
    private val dispatchers: DispatcherProvider,
    maxCacheBytes: Int = DEFAULT_MAX_CACHE_BYTES
) {
    private data class CacheKey(val assetPath: String, val targetPx: Int)

    private val cache = object : LruCache<CacheKey, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: CacheKey, value: Bitmap): Int =
            runCatching { value.allocationByteCount }.getOrElse { value.byteCount }.coerceAtLeast(1)
    }

    suspend fun load(assetPath: String, targetPx: Int = 512): Bitmap? = withContext(dispatchers.io) {
        val clean = sanitize(assetPath) ?: return@withContext null
        val size = targetPx.coerceIn(128, 2048)
        val key = CacheKey(clean, size)
        synchronized(cache) { cache.get(key) }?.takeIf { !it.isRecycled }?.let { return@withContext it }
        val decoded = runCatching { decode(clean, size) }.getOrNull() ?: return@withContext null
        synchronized(cache) { cache.put(key, decoded) }
        decoded
    }

    fun peek(assetPath: String, targetPx: Int = 512): Bitmap? {
        val clean = sanitize(assetPath) ?: return null
        return synchronized(cache) { cache.get(CacheKey(clean, targetPx.coerceIn(128, 2048))) }?.takeIf { !it.isRecycled }
    }

    fun trim(level: Int) {
        synchronized(cache) {
            when {
                level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> cache.evictAll()
                level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> cache.trimToSize(cache.maxSize() / 3)
            }
        }
    }

    fun clear() = synchronized(cache) { cache.evictAll() }

    private fun sanitize(raw: String): String? {
        val p = raw.trim().removePrefix("assets/")
        if (!p.startsWith("illustrations/")) return null
        if (p.contains("..") || p.contains('\\') || p.contains("//") || p.startsWith("/")) return null
        return p
    }

    private fun decode(cleanPath: String, targetPx: Int): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.assets, cleanPath)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val sample = computeSampleSize(info.size.width, info.size.height, targetPx)
                if (sample > 1) decoder.setTargetSampleSize(sample)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(cleanPath).use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, targetPx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.assets.open(cleanPath).use { BitmapFactory.decodeStream(it, null, opts) }
        }
    }

    internal companion object {
        const val DEFAULT_MAX_CACHE_BYTES = 24 * 1024 * 1024

        fun computeSampleSize(width: Int, height: Int, targetPx: Int): Int {
            if (width <= 0 || height <= 0 || targetPx <= 0) return 1
            var sample = 1
            var w = width
            var h = height
            while (maxOf(w, h) / 2 >= targetPx && sample < 16) {
                sample *= 2
                w /= 2
                h /= 2
            }
            return sample
        }
    }

}
