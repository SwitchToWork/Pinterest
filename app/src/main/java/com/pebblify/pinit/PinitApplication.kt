package com.pebblify.pinit

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.pebblify.pinit.data.PinitSession
import com.pebblify.pinit.data.PinterestClient
import com.pebblify.pinit.ui.theme.ThemeChoice
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/** The app's few long-lived objects, wired by hand instead of a DI framework. */
class PinitGraph(context: Context) {
    private val prefs = context.getSharedPreferences("pinit", Context.MODE_PRIVATE)

    val session = PinitSession(prefs)
    val client = PinterestClient(session)

    var themeChoice by mutableStateOf(ThemeChoice.fromName(prefs.getString(KEY_THEME, null)))
        private set

    var loggedIn by mutableStateOf(session.isLoggedIn())

    /** Recent searches, newest first. */
    fun recentSearches(): List<String> =
        prefs.getString(KEY_RECENT, "").orEmpty().split("\n").filter { it.isNotBlank() }

    fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        val next = (listOf(clean) + recentSearches().filter { it != clean }).take(10)
        prefs.edit().putString(KEY_RECENT, next.joinToString("\n")).apply()
    }

    fun clearRecentSearches() {
        prefs.edit().remove(KEY_RECENT).apply()
    }

    fun setTheme(choice: ThemeChoice) {
        themeChoice = choice
        prefs.edit().putString(KEY_THEME, choice.name).apply()
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_RECENT = "recent_searches"
    }
}

class PinitApplication : Application(), SingletonImageLoader.Factory {
    lateinit var graph: PinitGraph
        private set

    /**
     * Images come off i.pinimg.com, which answers 403 without the Pinterest
     * referer. A dedicated client adds it so Coil can load every pin.
     */
    private val imageClient: OkHttpClient by lazy {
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
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        graph = PinitGraph(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { imageClient })) }
            .crossfade(true)
            .build()
}
