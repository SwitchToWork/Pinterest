package com.pebblify.pinit.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Saves a pin's picture into the phone's Pictures/Pinit album. */
suspend fun savePinImage(context: Context, url: String): Boolean =
    withContext(Dispatchers.IO) {
        val client =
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
                }.build()
        val bytes =
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext false
                response.body?.bytes() ?: return@withContext false
            }
        val name = "pinit_${System.currentTimeMillis()}.jpg"
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Pinit")
                }
            }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
        resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return@withContext false
        true
    }
