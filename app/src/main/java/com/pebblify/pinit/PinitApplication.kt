package com.pebblify.pinit

import com.pebblify.pinit.ui.PinViewStyle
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
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.data.PinitSession
import com.pebblify.pinit.data.PinterestClient
import com.pebblify.pinit.ui.FontChoice
import com.pebblify.pinit.ui.NavLabels
import com.pebblify.pinit.ui.NavStyle
import com.pebblify.pinit.ui.theme.ThemeMode
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/** The app's few long-lived objects, wired by hand instead of a DI framework. */
class PinitGraph(context: Context) {
    private val prefs = context.getSharedPreferences("pinit", Context.MODE_PRIVATE)

    val session = PinitSession(prefs)
    val client = PinterestClient(session)

    var themeMode by mutableStateOf(ThemeMode.fromName(prefs.getString(KEY_THEME, null)))
        private set

    var fontChoice by mutableStateOf(FontChoice.fromName(prefs.getString(KEY_FONT, null)))
        private set

    var navStyle by mutableStateOf(NavStyle.fromName(prefs.getString(KEY_NAV_STYLE, null)))
        private set

    var navLabels by mutableStateOf(NavLabels.fromName(prefs.getString(KEY_NAV_LABELS, null)))
        private set

    /** Creative mode: pins drawn as tilted sticky notes instead of the usual cards. */
    var pinView by mutableStateOf(PinViewStyle.fromName(prefs.getString(KEY_PIN_VIEW, null)))
        private set

    /** How fast the app's animations run: 1 is the curves' own speed. */
    var animSpeed by mutableStateOf(prefs.getFloat(KEY_ANIM_SPEED, 1f))
        private set

    var loggedIn by mutableStateOf(session.isLoggedIn())

    /** The local profile's name, the account that works without signing in. */
    var localName by mutableStateOf(prefs.getString(KEY_LOCAL_NAME, null)?.takeIf { it.isNotBlank() } ?: "You")
        private set

    fun renameLocalProfile(name: String) {
        val clean = name.trim().ifBlank { "You" }
        localName = clean
        prefs.edit().putString(KEY_LOCAL_NAME, clean).apply()
    }

    /** The topics chosen on the setup page: they steer the signed-out feed and the Home chips. */
    var interests by mutableStateOf(prefs.getStringSet(KEY_INTERESTS, emptySet()).orEmpty())
        private set

    fun chooseInterests(topics: Set<String>) {
        interests = topics
        prefs.edit().putStringSet(KEY_INTERESTS, topics).apply()
    }

    /** Whether the setup pages have been seen; they run once, on the first launch. */
    var onboarded by mutableStateOf(prefs.getBoolean(KEY_ONBOARDED, false))
        private set

    fun finishOnboarding() {
        onboarded = true
        prefs.edit().putBoolean(KEY_ONBOARDED, true).apply()
    }

    /** Browsing without a Pinterest account: the feed is public, the account tabs ask to sign in. */
    var guest by mutableStateOf(prefs.getBoolean(KEY_GUEST, false) && !loggedIn)

    fun browseAsGuest() {
        guest = true
        prefs.edit().putBoolean(KEY_GUEST, true).apply()
    }

    fun leaveGuest() {
        guest = false
        prefs.edit().putBoolean(KEY_GUEST, false).apply()
    }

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

    // ---------------------------------------------------------------- what works without an account

    /** Pins saved on this device while signed out: the Saved tab's own list. */
    fun localSaves(): List<Pin> =
        prefs
            .getString(KEY_LOCAL_SAVES, "")
            .orEmpty()
            .split("\n")
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val p = line.split("\t")
                if (p.size < 4) null else localPin(p[0], p[1], p[2], p[3])
            }

    fun isSavedLocally(id: String): Boolean = localSaves().any { it.id == id }

    /** Saves or unsaves a pin on the device; returns whether it is saved now. */
    fun toggleLocalSave(pin: Pin): Boolean {
        val current = localSaves()
        val saved = current.any { it.id == pin.id }
        val next =
            if (saved) {
                current.filterNot { it.id == pin.id }
            } else {
                listOf(pin) + current
            }
        prefs
            .edit()
            .putString(
                KEY_LOCAL_SAVES,
                next.joinToString("\n") { "${it.id}\t${it.imageUrl}\t${it.title}\t${it.pinnerUsername}" },
            ).apply()
        return !saved
    }

    // ---------------------------------------------------------------- local boards

    /** Boards kept on the device while signed out: name, description and the pins in them. */
    fun localBoards(): List<LocalBoard> =
        runCatching {
            val raw = prefs.getString(KEY_LOCAL_BOARDS, null) ?: return@runCatching emptyList()
            val array = org.json.JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val board = array.optJSONObject(index) ?: return@mapNotNull null
                val pins = board.optJSONArray("pins") ?: org.json.JSONArray()
                LocalBoard(
                    id = board.optString("id"),
                    name = board.optString("name"),
                    description = board.optString("description"),
                    pins =
                        (0 until pins.length()).mapNotNull { p ->
                            val pin = pins.optJSONObject(p) ?: return@mapNotNull null
                            localPin(
                                pin.optString("id"),
                                pin.optString("imageUrl"),
                                pin.optString("title"),
                                pin.optString("pinner"),
                            )
                        },
                )
            }
        }.getOrDefault(emptyList())

    fun localBoard(id: String): LocalBoard? = localBoards().firstOrNull { it.id == id }

    private fun saveLocalBoards(boards: List<LocalBoard>) {
        val array = org.json.JSONArray()
        boards.forEach { board ->
            val json = org.json.JSONObject()
            json.put("id", board.id)
            json.put("name", board.name)
            json.put("description", board.description)
            val pins = org.json.JSONArray()
            board.pins.forEach { pin ->
                val item = org.json.JSONObject()
                item.put("id", pin.id)
                item.put("imageUrl", pin.imageUrl)
                item.put("title", pin.title)
                item.put("pinner", pin.pinnerUsername)
                pins.put(item)
            }
            json.put("pins", pins)
            array.put(json)
        }
        prefs.edit().putString(KEY_LOCAL_BOARDS, array.toString()).apply()
    }

    fun createLocalBoard(name: String, description: String = ""): LocalBoard {
        val board =
            LocalBoard(
                id = "local-" + System.currentTimeMillis().toString(36),
                name = name.trim().ifBlank { "Untitled board" },
                description = description.trim(),
                pins = emptyList(),
            )
        saveLocalBoards(localBoards() + board)
        return board
    }

    fun renameLocalBoard(id: String, name: String, description: String) {
        saveLocalBoards(
            localBoards().map {
                if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }, description = description.trim()) else it
            },
        )
    }

    fun deleteLocalBoard(id: String) {
        saveLocalBoards(localBoards().filterNot { it.id == id })
    }

    /** Adds or removes a pin on a local board; returns whether it is on the board now. */
    fun togglePinOnLocalBoard(boardId: String, pin: Pin): Boolean {
        var now = false
        saveLocalBoards(
            localBoards().map { board ->
                if (board.id != boardId) {
                    board
                } else {
                    val has = board.pins.any { it.id == pin.id }
                    now = !has
                    board.copy(pins = if (has) board.pins.filterNot { it.id == pin.id } else listOf(pin) + board.pins)
                }
            },
        )
        return now
    }

    /** Pins liked on this device while signed out. */
    fun localLikes(): Set<String> = prefs.getStringSet(KEY_LOCAL_LIKES, emptySet()).orEmpty()

    fun toggleLocalLike(id: String): Boolean {
        val likes = localLikes().toMutableSet()
        val liked = if (id in likes) !likes.remove(id) else likes.add(id)
        prefs.edit().putStringSet(KEY_LOCAL_LIKES, likes).apply()
        return liked
    }

    /** Accounts followed on this device while signed out. */
    fun localFollows(): Set<String> = prefs.getStringSet(KEY_LOCAL_FOLLOWS, emptySet()).orEmpty()

    fun toggleLocalFollow(username: String): Boolean {
        val follows = localFollows().toMutableSet()
        val now = if (username in follows) !follows.remove(username) else follows.add(username)
        prefs.edit().putStringSet(KEY_LOCAL_FOLLOWS, follows).apply()
        return now
    }

    private fun localPin(id: String, imageUrl: String, title: String, pinner: String): Pin =
        Pin(
            id = id,
            title = title,
            description = "",
            imageUrl = imageUrl,
            originalUrl = imageUrl,
            width = 0,
            height = 0,
            link = null,
            color = null,
            pinnerName = pinner,
            pinnerUsername = pinner,
            pinnerAvatar = null,
            boardName = null,
            saves = 0,
            comments = 0,
            aggregatedPinId = null,
            isVideo = false,
        )

    /** The pins this device has opened, newest first — Pinterest's "Recently viewed". */
    fun recentPins(): List<RecentPin> =
        prefs
            .getString(KEY_RECENT_PINS, "")
            .orEmpty()
            .split("\n")
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split("\t")
                if (parts.size < 3) null else RecentPin(parts[0], parts[1], parts[2])
            }

    fun addRecentPin(pin: Pin) {
        if (pin.id.isBlank()) return
        val clean = RecentPin(pin.id, pin.imageUrl, pin.title.ifBlank { pin.description }).let {
            RecentPin(it.id, it.imageUrl.replace("\t", " ").replace("\n", " "), it.title.replace("\t", " ").replace("\n", " "))
        }
        val next = (listOf(clean) + recentPins().filter { it.id != clean.id }).take(30)
        prefs
            .edit()
            .putString(KEY_RECENT_PINS, next.joinToString("\n") { "${it.id}\t${it.imageUrl}\t${it.title}" })
            .apply()
    }

    fun clearRecentPins() {
        prefs.edit().remove(KEY_RECENT_PINS).apply()
    }

    fun setTheme(mode: ThemeMode) {
        themeMode = mode
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun setFont(choice: FontChoice) {
        fontChoice = choice
        prefs.edit().putString(KEY_FONT, choice.name).apply()
    }

    fun chooseNavStyle(style: NavStyle) {
        navStyle = style
        prefs.edit().putString(KEY_NAV_STYLE, style.name).apply()
    }

    fun chooseNavLabels(labels: NavLabels) {
        navLabels = labels
        prefs.edit().putString(KEY_NAV_LABELS, labels.name).apply()
    }

    fun chooseAnimSpeed(speed: Float) {
        animSpeed = speed
        prefs.edit().putFloat(KEY_ANIM_SPEED, speed).apply()
    }

    fun choosePinView(style: PinViewStyle) {
        pinView = style
        prefs.edit().putString(KEY_PIN_VIEW, style.name).apply()
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_FONT = "font"
        const val KEY_NAV_STYLE = "nav_style"
        const val KEY_NAV_LABELS = "nav_labels"
        const val KEY_PIN_VIEW = "pin_view"
        const val KEY_ANIM_SPEED = "anim_speed"
        const val KEY_GUEST = "guest"
        const val KEY_RECENT_PINS = "recent_pins"
        const val KEY_ONBOARDED = "onboarded"
        const val KEY_INTERESTS = "interests"
        const val KEY_LOCAL_NAME = "local_name"
        const val KEY_LOCAL_SAVES = "local_saves"
        const val KEY_LOCAL_BOARDS = "local_boards"
        const val KEY_LOCAL_LIKES = "local_likes"
        const val KEY_LOCAL_FOLLOWS = "local_follows"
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

/** One pin the device has opened: enough to draw its tile and open it again. */
data class RecentPin(val id: String, val imageUrl: String, val title: String)

/** A board kept on the device while signed out. */
data class LocalBoard(
    val id: String,
    val name: String,
    val description: String,
    val pins: List<Pin>,
)
