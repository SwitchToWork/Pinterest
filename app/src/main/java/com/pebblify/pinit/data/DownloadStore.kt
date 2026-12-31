package com.pebblify.pinit.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

/** One pin saved to the phone. */
data class SavedMedia(
    val id: String,
    val title: String,
    val uri: String,
    val type: String,
    val time: Long,
)

/** The list of pins saved to the device, kept on the device itself. */
object DownloadStore {
    private const val PREFS = "pinit_downloads"
    private const val KEY = "items"

    fun list(context: Context): List<SavedMedia> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val o = array.optJSONObject(index) ?: return@mapNotNull null
                SavedMedia(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    uri = o.optString("uri"),
                    type = o.optString("type", "photo"),
                    time = o.optLong("time"),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, item: SavedMedia) {
        val next = (listOf(item) + list(context).filter { it.uri != item.uri }).take(300)
        write(context, next)
    }

    fun remove(context: Context, uri: String) {
        write(context, list(context).filter { it.uri != uri })
        runCatching { context.contentResolver.delete(Uri.parse(uri), null, null) }
    }

    private fun write(context: Context, items: List<SavedMedia>) {
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("uri", item.uri)
                    .put("type", item.type)
                    .put("time", item.time),
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}
