package com.pebblify.pinit.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.ColorUtils
import com.pebblify.pinit.data.PinterestClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * The dominant colour of a Pin's picture — the colour a creative note is painted with, so the
 * note is the colour of what it holds, the way the demo's notes are.
 *
 * It is PebbleTube's artwork sampling: the picture is shrunk to 24×24, its pixels are bucketed by
 * hue in 15° steps with greys and near-whites dropped, and the heaviest bucket's mean colour wins.
 * A picture with no colour at all (a grey or black one) falls back to its own mean, and the result
 * is kept dark enough for white text to read on it.
 */
object PinColors {
    private val cache = ConcurrentHashMap<String, Int>()

    private val client =
        OkHttpClient
            .Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

    /** The colour of [url]'s picture, or null when it cannot be fetched or read. */
    suspend fun dominant(url: String): Color? =
        withContext(Dispatchers.IO) {
            cache[url]?.let { return@withContext Color(it) }
            val colour =
                runCatching {
                    val bytes =
                        client
                            .newCall(
                                Request
                                    .Builder()
                                    .url(url)
                                    .header("User-Agent", PinterestClient.USER_AGENT)
                                    .header("Referer", "https://www.pinterest.com/")
                                    .build(),
                            ).execute()
                            .use { response -> if (response.isSuccessful) response.body?.bytes() else null }
                            ?: return@runCatching null
                    val options = BitmapFactory.Options().apply { inSampleSize = 8 }
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return@runCatching null
                    compute(bitmap).also { bitmap.recycle() }
                }.getOrNull() ?: return@withContext null
            cache[url] = colour
            Color(colour)
        }

    private fun compute(bitmap: Bitmap): Int {
        val size = 24
        val scaled = Bitmap.createScaledBitmap(bitmap, size, size, true)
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
        val tuned =
            if (hsl[1] < 0.18f) {
                // A grey picture gets a dark, slightly cool note rather than a pale one.
                hsl[2] = hsl[2].coerceIn(0.22f, 0.36f)
                hsl[1] = 0.12f
                hsl
            } else {
                hsl[2] = hsl[2].coerceIn(0.28f, 0.52f)
                hsl[1] = hsl[1].coerceIn(0.28f, 0.72f)
                hsl
            }
        return ColorUtils.HSLToColor(tuned)
    }
}
