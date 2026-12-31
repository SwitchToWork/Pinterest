package com.pebblify.pinit.ui.components

import coil3.request.allowHardware
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * The dominant colour of a Pin's picture — the colour a creative note is painted with, so the
 * note is the colour of what it holds, the way the demo's notes are.
 *
 * The picture is read through the app's own image loader (Coil), at 24×24, so it comes out of the
 * same disk and memory cache the picture on screen came from: no second download, no connection of
 * its own, and nothing that competes with the scroll. Its pixels are bucketed by hue in 15° steps
 * with greys and near-whites dropped, and the heaviest bucket's mean colour wins — PebbleTube's
 * artwork sampling. A picture with no colour at all falls back to its own mean, and the result is
 * kept in the band where white text reads on it.
 */
object PinColors {
    private val cache = ConcurrentHashMap<String, Int>()

    /** The colour of [url]'s picture, or null when it cannot be fetched or read. */
    suspend fun dominant(context: Context, url: String): Color? =
        withContext(Dispatchers.IO) {
            cache[url]?.let { return@withContext Color(it) }
            val colour =
                runCatching {
                    val request =
                        ImageRequest
                            .Builder(context)
                            .data(url)
                            .size(24)
                            .allowHardware(false)
                            .build()
                    val image = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image
                        ?: return@runCatching null
                    val bitmap = image.toBitmap()
                    compute(bitmap).also { bitmap.recycle() }
                }.getOrNull() ?: return@withContext null
            cache[url] = colour
            Color(colour)
        }

    private fun compute(bitmap: Bitmap): Int {
        val size = 24
        val scaled = if (bitmap.width == size && bitmap.height == size) bitmap else Bitmap.createScaledBitmap(bitmap, size, size, true)
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        if (scaled !== bitmap) scaled.recycle()

        val buckets = HashMap<Int, LongArray>()
        val hsl = FloatArray(3)
        var rAll = 0L
        var gAll = 0L
        var bAll = 0L
        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            rAll += r
            gAll += g
            bAll += b
            ColorUtils.RGBToHSL(r, g, b, hsl)
            if (hsl[2] > 0.92f || hsl[1] < 0.18f) continue // near-white and greys carry no hue
            val bucket = (hsl[0] / 15f).toInt()
            val sum = buckets.getOrPut(bucket) { LongArray(4) }
            sum[0] += r
            sum[1] += g
            sum[2] += b
            sum[3] += 1
        }
        val heaviest = buckets.values.maxByOrNull { it[3] }
        val rgb =
            if (heaviest != null) {
                val n = heaviest[3].coerceAtLeast(1)
                intArrayOf((heaviest[0] / n).toInt(), (heaviest[1] / n).toInt(), (heaviest[2] / n).toInt())
            } else {
                val n = pixels.size.coerceAtLeast(1)
                intArrayOf((rAll / n).toInt(), (gAll / n).toInt(), (bAll / n).toInt())
            }
        // White text sits on the note, so the colour is kept in the band where it reads.
        ColorUtils.RGBToHSL(rgb[0], rgb[1], rgb[2], hsl)
        if (hsl[1] < 0.18f) {
            // A grey picture gets a dark, slightly cool note rather than a pale one.
            hsl[1] = 0.12f
            hsl[2] = hsl[2].coerceIn(0.22f, 0.36f)
        } else {
            hsl[1] = hsl[1].coerceIn(0.28f, 0.72f)
            hsl[2] = hsl[2].coerceIn(0.28f, 0.52f)
        }
        return ColorUtils.HSLToColor(hsl)
    }
}
