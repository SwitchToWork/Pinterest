package com.pebblify.pinit.data

import com.pebblify.pinit.ui.components.slides
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** What a download ended up saving. */
data class DownloadOutcome(
    val ok: Boolean,
    val message: String,
    val uri: String? = null,
    val type: String = "photo",
    val title: String = "",
)

private val mediaClient: OkHttpClient by lazy {
    OkHttpClient
        .Builder()
        .addInterceptor { chain ->
            val request =
                chain
                    .request()
                    .newBuilder()
                    .header("Referer", "https://www.pinterest.com/")
                    .header("User-Agent", PinterestClient.USER_AGENT)
                    .build()
            chain.proceed(request)
        }.connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
}

private fun fetchText(url: String): String? =
    runCatching {
        mediaClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) return@use null
            response.body?.string()
        }
    }.getOrNull()

/** The bytes, or null; [lastError] then says what the server answered. */
private var lastError: String? = null

private fun fetchBytes(url: String): ByteArray? =
    runCatching {
        mediaClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) {
                lastError = "HTTP ${response.code}"
                return@use null
            }
            response.body?.bytes()
        }
    }.getOrNull()

private fun resolveUrl(base: String, relative: String): String? =
    runCatching { base.toHttpUrl().resolve(relative)?.toString() }.getOrNull()

/**
 * Pinterest hands video pins an HLS master playlist. Its segments are byte ranges of one
 * `.cmfv` file named by the playlist's `EXT-X-MAP`, so downloading that file whole and
 * naming it `.mp4` gives a normal playable video — no muxing needed.
 */
private fun resolveHls(masterUrl: String): ByteArray? {
    val master = fetchText(masterUrl) ?: return null
    val variant =
        master.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
            ?: return null
    val variantUrl = resolveUrl(masterUrl, variant) ?: return null
    val playlist = fetchText(variantUrl) ?: return null
    val mapUri = Regex("URI=\"([^\"]+)\"").find(playlist)?.groupValues?.getOrNull(1) ?: return null
    val fileUrl = resolveUrl(variantUrl, mapUri) ?: return null
    return fetchBytes(fileUrl)
}

private fun saveImage(context: Context, bytes: ByteArray, name: String): Uri? {
    val values =
        ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Pinit")
            }
        }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return null
    return uri
}

private fun saveVideo(context: Context, bytes: ByteArray, name: String): Uri? {
    val values =
        ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Pinit")
            }
        }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return null
    return uri
}

/**
 * Saves a pin to the phone: its video when it has one (direct MP4, or the HLS playlist
 * resolved to its backing file), otherwise its full-resolution picture. Files land in
 * Pictures/Pinit or Movies/Pinit and are listed on the Downloads page.
 */
suspend fun downloadPin(context: Context, pin: Pin): DownloadOutcome =
    withContext(Dispatchers.IO) {
        val title = pin.title.ifBlank { "pin_${pin.id}" }
        val stamp = System.currentTimeMillis()
        try {
            // Video first: a video pin's picture is only its poster frame.
            if (pin.videoUrl != null) {
                val bytes = fetchBytes(pin.videoUrl)
                if (bytes != null) {
                    val uri = saveVideo(context, bytes, "pinit_${stamp}.mp4")
                    if (uri != null) return@withContext record(context, pin, title, uri, "video")
                }
            }
            if (pin.isVideo && pin.hlsUrl != null) {
                val bytes = resolveHls(pin.hlsUrl)
                if (bytes != null) {
                    val uri = saveVideo(context, bytes, "pinit_${stamp}.mp4")
                    if (uri != null) return@withContext record(context, pin, title, uri, "video")
                }
            }
            // Every slide of the pin, not only the first: a carousel pin carries several pictures
            // and Pinterest's own app saves them all.
            val slides = pin.slides()
            var saved = 0
            var first: DownloadOutcome? = null
            slides.forEachIndexed { index, slide ->
                val bytes = fetchBytes(slide.url) ?: return@forEachIndexed
                val uri = saveImage(context, bytes, "pinit_${stamp}_${index + 1}.jpg") ?: return@forEachIndexed
                val outcome = record(context, pin, title, uri, "photo")
                if (first == null) first = outcome
                saved += 1
            }
            if (saved > 0) {
                if (saved == 1) {
                    first ?: DownloadOutcome(true, "Photo saved to Pictures/Pinit", type = "photo", title = title)
                } else {
                    DownloadOutcome(
                        ok = true,
                        message = "$saved photos saved to Pictures/Pinit",
                        uri = first?.uri,
                        type = "photo",
                        title = title,
                    )
                }
            } else {
                DownloadOutcome(false, "Could not download this pin")
            }
        } catch (e: Exception) {
            DownloadOutcome(false, e.message ?: "Could not download this pin")
        }
    }

private fun record(context: Context, pin: Pin, title: String, uri: Uri, type: String): DownloadOutcome {
    DownloadStore.add(
        context,
        SavedMedia(
            id = pin.id,
            title = title,
            uri = uri.toString(),
            type = type,
            time = System.currentTimeMillis(),
        ),
    )
    return DownloadOutcome(
        ok = true,
        message = if (type == "video") "Video saved to Movies/Pinit" else "Photo saved to Pictures/Pinit",
        uri = uri.toString(),
        type = type,
        title = title,
    )
}

/**
 * Saves one specific rendition of a pin — the quality the user picked on the download sheet.
 * A `.m3u8` playlist is resolved to its backing file first, so any entry can be downloaded.
 */
suspend fun downloadFrom(context: Context, pin: Pin, url: String, type: String): DownloadOutcome =
    withContext(Dispatchers.IO) {
        val title = pin.title.ifBlank { "pin_${pin.id}" }
        val stamp = System.currentTimeMillis()
        try {
            val bytes =
                if (url.contains(".m3u8")) resolveHls(url) else fetchBytes(url)
            if (bytes == null) {
                return@withContext DownloadOutcome(false, "Could not download this pin" + (lastError?.let { " ($it)" } ?: ""))
            }
            if (type == "video") {
                val uri = saveVideo(context, bytes, "pinit_${stamp}.mp4")
                if (uri != null) return@withContext record(context, pin, title, uri, "video")
            } else {
                val uri = saveImage(context, bytes, "pinit_${stamp}.jpg")
                if (uri != null) return@withContext record(context, pin, title, uri, "photo")
            }
            DownloadOutcome(false, "Could not download this pin")
        } catch (e: Exception) {
            DownloadOutcome(false, e.message ?: "Could not download this pin")
        }
    }

/**
 * Saves every slide of a pin at full size — the Download all of the slides panel. Each slide is
 * its own file, numbered in the pin's own order.
 */
suspend fun downloadAllSlides(context: Context, pin: Pin): DownloadOutcome =
    withContext(Dispatchers.IO) {
        val title = pin.title.ifBlank { "pin_${pin.id}" }
        val stamp = System.currentTimeMillis()
        val slides = pin.slides()
        var saved = 0
        var firstUri: String? = null
        try {
            slides.forEachIndexed { index, slide ->
                val bytes = fetchBytes(slide.url) ?: return@forEachIndexed
                val uri = saveImage(context, bytes, "pinit_${stamp}_${index + 1}.jpg") ?: return@forEachIndexed
                val outcome = record(context, pin, title, uri, "photo")
                if (firstUri == null) firstUri = outcome.uri
                saved += 1
            }
        } catch (e: Exception) {
            return@withContext DownloadOutcome(false, e.message ?: "Could not download this pin")
        }
        if (saved > 0) {
            DownloadOutcome(
                ok = true,
                message = if (saved == 1) "Photo saved to Pictures/Pinit" else "$saved photos saved to Pictures/Pinit",
                uri = firstUri,
                type = "photo",
                title = title,
            )
        } else {
            DownloadOutcome(false, "Could not download this pin" + (lastError?.let { " ($it)" } ?: ""))
        }
    }
