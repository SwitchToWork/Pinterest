package com.pebblify.pinit.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** A release as GitHub describes it: its version, its notes, its APK and its page. */
data class GithubRelease(
    val tag: String,
    val name: String,
    val body: String,
    val url: String,
    val apkUrl: String? = null,
    val apkSize: Long = 0L,
)

/** Where the download of the newest release stands. */
sealed interface UpdateDownload {
    data object Idle : UpdateDownload

    /** [progress] runs 0..1, or is null while the size is not known yet. */
    data class Running(val progress: Float?) : UpdateDownload

    data object Ready : UpdateDownload

    data class Failed(val reason: String) : UpdateDownload
}

/**
 * PebbleTube's update path, kept to what Pinit needs: the newest GitHub release, its APK fetched
 * into the app's cache with progress, and Android's own installer opened on it.
 */
object PinitUpdater {
    private const val RELEASE_API = "https://api.github.com/repos/SwitchToWork/Pinterest/releases/latest"

    private val http: OkHttpClient by lazy {
        OkHttpClient
            .Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun latestRelease(): GithubRelease? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request =
                    Request
                        .Builder()
                        .url(RELEASE_API)
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "Pinit")
                        .build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val json = JSONObject(response.body?.string().orEmpty())
                    val assets = json.optJSONArray("assets")
                    var apkUrl: String? = null
                    var apkSize = 0L
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url")
                                apkSize = asset.optLong("size")
                                break
                            }
                        }
                    }
                    GithubRelease(
                        tag = json.optString("tag_name").removePrefix("v"),
                        name = json.optString("name"),
                        body = json.optString("body"),
                        url = json.optString("html_url"),
                        apkUrl = apkUrl,
                        apkSize = apkSize,
                    )
                }
            }.getOrNull()
        }

    private fun updateFile(context: Context): File =
        File(context.cacheDir, "update").apply { mkdirs() }.let { File(it, "Pinit-update.apk") }

    /**
     * Downloads [url] into the cache, reporting progress 0..1 where the size is known, and returns
     * the file. Nothing is installed here — [install] hands it to Android.
     */
    suspend fun download(
        context: Context,
        url: String,
        onProgress: (Float?) -> Unit,
    ): File =
        withContext(Dispatchers.IO) {
            val file = updateFile(context)
            val request = Request.Builder().url(url).header("User-Agent", "Pinit").build()
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("GitHub answered HTTP ${response.code}")
                val body = response.body ?: throw IllegalStateException("GitHub sent no file")
                val total = body.contentLength().takeIf { it > 0 }
                val temp = File(file.parentFile, file.name + ".part")
                body.byteStream().use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        var lastReport = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            done += read
                            if (total != null && done - lastReport > 256 * 1024) {
                                lastReport = done
                                onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                if (file.exists()) file.delete()
                temp.renameTo(file)
            }
            onProgress(1f)
            file
        }

    /** Whether Android will let Pinit ask to install a package. */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** The system page that lets Pinit install an update, when it is not allowed yet. */
    fun installPermissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    /** Hands the downloaded APK to Android's own installer. */
    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent =
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun cachedApk(context: Context): File? = updateFile(context).takeIf { it.exists() && it.length() > 0 }
}
