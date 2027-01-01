package com.pebblify.pinit.data

import kotlinx.serialization.json.JsonObjectBuilder
import java.util.UUID
import kotlinx.coroutines.delay
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** A Pinterest call that did not come back with data, with the reason to show. */
class PinitException(message: String) : Exception(message)

/**
 * The Pinterest web client's own resource API, spoken from the app.
 *
 * Every call is `GET|POST https://www.pinterest.com/resource/<Name>/<action>/`
 * with a `data` parameter holding `{options, context}`. The session lives in
 * cookies (see [PinitSession]); the `x-csrftoken` header mirrors the
 * `csrftoken` cookie, and the web client's own headers ride along so the
 * requests look like the page they would have come from.
 */
class PinterestClient(private val session: PinitSession) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** For the S3 upload: Pinterest's cookies must not travel to the bucket. */
    private val uploadHttp: OkHttpClient = OkHttpClient()

    private val http: OkHttpClient =
        OkHttpClient
            .Builder()
            .addInterceptor { chain ->
                val original = chain.request()
                val builder =
                    original
                        .newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json, text/javascript, */*, q=0.01")
                        .header("Accept-Language", "en-US,en;q=0.9")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("X-Pinterest-AppState", "active")
                        .header("X-Pinterest-PWS-Handler", "www/index.js")
                        .header("X-App-Version", session.appVersion)
                        .header("Referer", "https://www.pinterest.com/")
                        .header("Origin", "https://www.pinterest.com")
                val cookie = session.jar.header()
                if (cookie.isNotEmpty()) builder.header("Cookie", cookie)
                val csrf = session.csrf()
                if (csrf.isNotEmpty()) builder.header("X-CSRFToken", csrf)
                val response = chain.proceed(builder.build())
                session.jar.capture(response.headers("Set-Cookie"))
                response
            }.connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

    /**
     * Loads the Pinterest home page once so the session gets its `csrftoken`
     * cookie, and reads the live app version hash out of the page.
     */
    suspend fun bootstrap() =
        withContext(Dispatchers.IO) {
            runCatching {
                val request =
                    Request
                        .Builder()
                        .url("https://www.pinterest.com/")
                        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        .build()
                http.newCall(request).execute().use { response ->
                    val html = response.body?.string().orEmpty()
                    Regex("\"appVersion\"\\s*:\\s*\"([^\"]+)\"")
                        .find(html)
                        ?.groupValues
                        ?.getOrNull(1)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { session.appVersion = it }
                }
            }
            session.persistCookies()
        }

    /** The home feed field set that last carried the pin stats; starts with the web client's. */
    private var homeFeedFieldSet: String = HOME_FEED_FIELD_SETS.first()

    // ---------------------------------------------------------------- feeds

    /**
     * The home feed. Pinterest's own web client asks with `field_set_key: "hf_grid"`, and that
     * field set can leave the pin's aggregated stats (saves, comments) out — every card then has
     * no save count at all. When a page comes back with no stats on any pin, the same page is
     * asked for once more under each other known field set, and the first that carries the stats
     * is kept for the rest of the session.
     */
    suspend fun homeFeed(bookmark: String? = null): Page<Pin> {
        val (page, hasStats) = homeFeedPage(bookmark, homeFeedFieldSet)
        if (bookmark == null && !hasStats) {
            for (candidate in HOME_FEED_FIELD_SETS) {
                if (candidate == homeFeedFieldSet) continue
                val next = runCatching { homeFeedPage(null, candidate) }.getOrNull() ?: continue
                if (next.second) {
                    homeFeedFieldSet = candidate
                    return next.first
                }
            }
        }
        return page
    }

    private suspend fun homeFeedPage(bookmark: String?, fieldSet: String): Pair<Page<Pin>, Boolean> {
        val options =
            buildJsonObject {
                put("field_set_key", fieldSet)
                put("in_nux", false)
                put("in_news_hub", false)
                put("static_feed", false)
                put("page_size", 25)
                if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
            }
        val response = resource("UserHomefeedResource", "get", options, "/")
        val data = response["data"]
        val hasStats =
            (data as? JsonArray)?.any { element ->
                val item = element as? JsonObject ?: return@any false
                val stats = item.obj("aggregated_pin_data")?.obj("aggregated_stats")
                stats?.containsKey("saves") == true || item.containsKey("repin_count")
            } ?: false
        return Page(pinsFrom(data), response.bookmark()) to hasStats
    }

    /** The public topics a signed-out feed is drawn from, one per pull. */
    private val guestTopics =
        listOf("ideas", "home decor", "fashion", "food", "travel", "art", "nature", "diy", "wallpaper", "outfits")

    private var guestTopicIndex = 0

    private var guestTopic: String? = null

    /**
     * The feed when nobody is signed in: Pinterest's public search feed for a topic, a different
     * one each time a fresh feed is asked for and the same one while its pages are followed.
     */
    suspend fun guestFeed(bookmark: String? = null, interests: List<String> = emptyList()): Page<Pin> {
        if (bookmark != null) return searchPins(guestTopic ?: guestTopics.first(), bookmark)
        // The topics chosen in setup come first; the built-in list fills the gaps. A topic
        // Pinterest has nothing for would leave the feed empty, so the next one is tried.
        val pool = interests.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { guestTopics }
        var last: Page<Pin>? = null
        var lastError: Exception? = null
        for (step in pool.indices) {
            val topic = pool[(guestTopicIndex + step) % pool.size]
            try {
                val page = searchPins(topic, null)
                last = page
                if (page.items.isNotEmpty()) {
                    guestTopic = topic
                    guestTopicIndex += step + 1
                    return page
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        guestTopic = pool.first()
        guestTopicIndex += 1
        lastError?.let { if (last == null) throw it }
        return last ?: Page(emptyList())
    }

    suspend fun searchPins(query: String, bookmark: String? = null): Page<Pin> {
        val options =
            buildJsonObject {
                put("query", query)
                put("scope", "pins")
                put("rs", "typed")
                put("page_size", 25)
                put("appliedProductFilters", "---")
                put("auto_correction_disabled", false)
                put("filter_genai", false)
                put("static_feed", false)
                put("seoDrawerEnabled", false)
                put("domains", null)
                put("filters", null)
                if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
            }
        val sourceUrl = "/search/pins/?q=${URLEncoder.encode(query, "UTF-8")}&rs=typed"
        val response = resource("BaseSearchResource", "get", options, sourceUrl, post = bookmark != null)
        return Page(pinsFrom(response["data"]), response.bookmark())
    }

    suspend fun searchBoards(query: String, bookmark: String? = null): Page<Board> {
        val options =
            buildJsonObject {
                put("query", query)
                put("scope", "boards")
                put("rs", "typed")
                put("page_size", 25)
                if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
            }
        val sourceUrl = "/search/boards/?q=${URLEncoder.encode(query, "UTF-8")}&rs=typed"
        val response = resource("BaseSearchResource", "get", options, sourceUrl, post = bookmark != null)
        return Page(boardsFrom(response["data"]), response.bookmark())
    }

    suspend fun searchUsers(query: String, bookmark: String? = null): Page<User> {
        val options =
            buildJsonObject {
                put("query", query)
                put("scope", "users")
                put("rs", "typed")
                put("page_size", 25)
                if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
            }
        val sourceUrl = "/search/users/?q=${URLEncoder.encode(query, "UTF-8")}&rs=typed"
        val response = resource("BaseSearchResource", "get", options, sourceUrl, post = bookmark != null)
        return Page(usersFrom(response["data"]), response.bookmark())
    }

    /** Search-box suggestions for a half-typed query. */
    suspend fun typeahead(term: String): List<String> {
        val options =
            buildJsonObject {
                put("term", term)
                put("pin_scope", "pins")
                put("autocomplete_request_surface", 0)
                put("count", 8)
                put("no_fetch_context_on_resource", false)
            }
        val response = resource("AdvancedTypeaheadResource", "get", options, "/")
        val data = response["data"] as? JsonObject ?: return emptyList()
        val out = mutableListOf<String>()
        // The resource answers with `items`: plain strings, or objects carrying a term or a query.
        data.arr("items")?.forEach { element ->
            when (element) {
                is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }?.let(out::add)
                is JsonObject ->
                    (element.str("term") ?: element.str("query") ?: element.str("text"))
                        ?.takeIf { it.isNotBlank() }?.let(out::add)
                else -> Unit
            }
        }
        if (out.isEmpty()) {
            for (key in listOf("suggested_queries", "typeahead_queries")) {
                data.arr(key)?.forEach { element ->
                    (element as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let(out::add)
                }
            }
        }
        return out.distinct().take(8)
    }

    // ----------------------------------------------------------------- pins

    suspend fun pin(id: String): Pin {
        // Pinterest answers 404 to the main field set for some pins (the newer e1_… id family in
        // particular); the other closeup field sets are tried before giving up.
        val fieldSets = listOf("auth_web_main_pin", "detailed", "unauth_react_main_pin", "default")
        var lastError: Exception? = null
        for (fieldSet in fieldSets) {
            val options =
                buildJsonObject {
                    put("id", id)
                    put("field_set_key", fieldSet)
                    put("add_fields", "pin.gen_ai_topics")
                    put("noCache", true)
                    put("fetch_visual_search_objects", false)
                    put("get_page_metadata", false)
                }
            try {
                val response = resource("PinResource", "get", options, "/pin/$id/")
                val data = response["data"] as? JsonObject ?: continue
                parsePin(data)?.let { return it }
            } catch (e: Exception) {
                lastError = e
            }
        }
        // The v3 REST proxy, the other surface Pinterest's web client talks to: it still knows
        // pins the resource endpoint answers 404 to.
        val viaV3 =
            runCatching {
                val options =
                    buildJsonObject {
                        put("url", "/v3/pins/$id/")
                        put(
                            "data",
                            buildJsonObject {
                                put("field_set_key", "auth_web_main_pin")
                                put("add_fields", "pin.gen_ai_topics")
                            },
                        )
                    }
                resource("ApiResource", "get", options, "/pin/$id/")
            }.getOrNull()
        val v3Data = viaV3?.get("data") as? JsonObject
        if (v3Data != null) parsePin(v3Data)?.let { return it }
        // Last resort: the pin's public page. Pinterest answers 404 to the resource for some
        // pins (and to every pin signed out), but the page itself still carries the picture, the
        // title and the description in its og: meta tags.
        pinFromPage(id)?.let { return it }
        throw lastError ?: PinitException("This pin could not be loaded")
    }

    /** Reads a pin from its public page's og: meta tags — the closeup's fallback when the API refuses. */
    private suspend fun pinFromPage(id: String): Pin? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request =
                    Request
                        .Builder()
                        .url("https://www.pinterest.com/pin/$id/")
                        .header("Accept", "text/html,application/xhtml+xml")
                        .header("Accept-Language", "en")
                        .build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val html = response.body?.string().orEmpty()
                    fun meta(name: String): String? =
                        Regex("<meta[^>]+(?:property|name)=\"$name\"[^>]*content=\"([^\"]*)\"")
                            .find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                            ?: Regex("<meta[^>]+content=\"([^\"]*)\"[^>]*(?:property|name)=\"$name\"")
                                .find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
                    val image = meta("og:image") ?: return@use null
                    val title = meta("og:title").orEmpty().substringBefore(" | Pinterest").trim()
                    val description = meta("og:description").orEmpty().trim()
                    Pin(
                        id = id,
                        title = title,
                        description = description,
                        imageUrl = image,
                        originalUrl = image,
                        width = 0,
                        height = 0,
                        link = null,
                        color = null,
                        pinnerName = "",
                        pinnerUsername = "",
                        pinnerAvatar = null,
                        boardName = null,
                        saves = 0,
                        comments = 0,
                        aggregatedPinId = null,
                        isVideo = false,
                    )
                }
            }.getOrNull()
        }

    /** The "More like this" pins under a closeup. */
    /**
     * "More to explore": the pins Pinterest puts under a pin. The web client asks for them with
     * `source: deep_linking` and gets a list whose entries are each a pin (`type == "pin"`), so
     * anything else in the list — stories, shopping modules — is skipped.
     */
    suspend fun related(pinId: String, bookmark: String? = null): Page<Pin> {
        val options =
            buildJsonObject {
                put("additional_fields", buildJsonArray { add(JsonPrimitive("pin.gen_ai_topics")) })
                put("pin_id", pinId)
                put("context_pin_ids", buildJsonArray { })
                put("page_size", 25)
                put("search_query", "")
                put("source", "deep_linking")
                put("top_level_source", "deep_linking")
                put("top_level_source_depth", 1)
                put("is_pdp", false)
                if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
            }
        val response = resource("RelatedModulesResource", "get", options, "/pin/$pinId/", post = bookmark != null)
        val data = response["data"]
        val items: JsonArray =
            when (data) {
                is JsonArray -> data
                is JsonObject -> data.arr("results") ?: buildJsonArray { }
                else -> buildJsonArray { }
            }
        val pins = mutableListOf<Pin>()
        for (element in items) {
            val module = element as? JsonObject ?: continue
            val type = module.str("type")
            if (type != null && type != "pin" && type != "story") continue
            val nested = module.arr("items")
            if (nested != null) {
                for (item in nested) (item as? JsonObject)?.let(::parsePin)?.let(pins::add)
            } else {
                parsePin(module)?.let(pins::add)
            }
        }
        return Page(pins.filter { it.id != pinId }.distinctBy { it.id }, response.bookmark())
    }

    suspend fun comments(aggregatedPinId: String, pinId: String? = null): List<Comment> {
        val options =
            buildJsonObject {
                put("aggregated_pin_id", aggregatedPinId)
                put("comment_featured_ids", buildJsonArray { })
                put("page_size", 25)
                put("redux_normalize_feed", true)
                put("is_reversed", false)
                put("bookmarks", buildJsonArray { add(JsonPrimitive("-end-")) })
            }
        // The web client asks from the pin's own page; the bare "/" is refused.
        val source = if (pinId.isNullOrBlank()) "/" else "/pin/$pinId/"
        val response =
            try {
                resource("UnifiedCommentsResource", "get", options, source)
            } catch (e: Exception) {
                // The older comments feed, keyed by the same aggregated id.
                val older =
                    buildJsonObject {
                        put("objectId", aggregatedPinId)
                        put("page_size", 25)
                    }
                resource("AggregatedCommentFeedResource", "get", older, source)
            }
        val data = response["data"]
        val items =
            when (data) {
                is JsonArray -> data
                is JsonObject -> data.arr("items") ?: data.arr("comments") ?: buildJsonArray { }
                else -> buildJsonArray { }
            }
        return items.mapNotNull { (it as? JsonObject)?.let(::parseComment) }
    }

    suspend fun addComment(pinId: String, aggregatedPinId: String, text: String) {
        val options =
            buildJsonObject {
                put("force", true)
                put("objectId", aggregatedPinId)
                put("pinId", pinId)
                put("tags", "[]")
                put("text", text)
            }
        resource("AggregatedCommentResource", "create", options, "/pin/$pinId/", post = true)
    }

    /** Saves (repins) a pin to one of the account's boards, or to Quick saves when [boardId] is null. */
    suspend fun savePin(pinId: String, boardId: String?) {
        val options =
            buildJsonObject {
                put("pin_id", pinId)
                if (boardId != null) put("board_id", boardId)
                put("section", null as String?)
                put("is_buyable_pin", false)
            }
        resource("RepinResource", "create", options, "/pin/$pinId/", post = true)
    }

    // --------------------------------------------------------------- boards

    suspend fun boards(username: String): List<Board> {
        // py3-pinterest's working option set for the profile's board grid: without the field set
        // and the redux feed flags Pinterest answers an empty list for an account that has boards.
        val options =
            buildJsonObject {
                put("page_size", 50)
                put("privacy_filter", "all")
                put("sort", "custom")
                put("username", username)
                put("isPrefetch", false)
                put("include_archived", true)
                put("field_set_key", "profile_grid_item")
                put("group_by", "visibility")
                put("redux_normalize_feed", true)
                put("bookmarks", buildJsonArray { })
            }
        val response = resource("BoardsResource", "get", options, "/$username/boards/")
        return boardsFrom(response["data"])
    }

    suspend fun board(username: String, slug: String): Board {
        val options =
            buildJsonObject {
                put("username", username)
                put("slug", slug)
                put("field_set_key", "detailed")
            }
        val response = resource("BoardResource", "get", options, "/$username/$slug/")
        val data = response["data"] as? JsonObject ?: throw PinitException("This board could not be loaded")
        return parseBoard(data) ?: throw PinitException("This board could not be loaded")
    }

    suspend fun boardPins(boardId: String, boardUrl: String, bookmark: String? = null): Page<Pin> {
        val options =
            buildJsonObject {
                put("board_id", boardId)
                put("board_url", boardUrl)
                put("currentFilter", -1)
                put("field_set_key", "react_grid_pin")
                put("filter_section_pins", false)
                put("sort", "default")
                put("layout", "default")
                put("page_size", 25)
                put("redux_normalize_feed", true)
                if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
            }
        val response = resource("BoardFeedResource", "get", options, boardUrl)
        return Page(pinsFrom(response["data"]), response.bookmark())
    }

    suspend fun createBoard(name: String, description: String = "", isPrivate: Boolean = false): Board {
        val options =
            buildJsonObject {
                put("name", name)
                put("description", description)
                put("privacy", if (isPrivate) "private" else "public")
                put("collab_board_email", true)
                put("aux_data", buildJsonObject { put("source", "board_picker") })
            }
        val response = resource("BoardResource", "create", options, "/pin-creation-tool/", post = true)
        val data = response["data"] as? JsonObject ?: throw PinitException("The board could not be created")
        return parseBoard(data) ?: throw PinitException("The board could not be created")
    }

    // ---------------------------------------------------------------- account

    /**
     * The signed-in account's own settings, the page Pinterest's settings screen edits
     * (`UserSettingsResource/get`): name, username, about, location, website and the rest.
     */
    suspend fun userSettings(): UserSettings {
        val response = resource("UserSettingsResource", "get", buildJsonObject { }, "/settings/profile/")
        val data = response["data"] as? JsonObject
            ?: throw PinitException("Pinterest did not send your account settings")
        return parseUserSettings(data)
    }

    /**
     * Saves the profile back through `UserSettingsResource/update`, the call Pinterest's own
     * settings form makes. Only the fields given are sent, so an untouched one keeps its value.
     */
    suspend fun updateProfile(
        firstName: String? = null,
        lastName: String? = null,
        username: String? = null,
        about: String? = null,
        location: String? = null,
        website: String? = null,
        excludeFromSearch: Boolean? = null,
        email: String? = null,
        profileImageUrl: String? = null,
    ): UserSettings {
        // Pinterest's settings form posts the whole object, not the changed fields: a partial one
        // comes back HTTP 400. So the current settings are read first and the changes laid over
        // them, in the shape php-pinterest-bot's profile form sends (locale and account type
        // included, the picture under `profile_image`).
        val current = runCatching { userSettings() }.getOrNull()
        fun payload(withEmail: Boolean, withPhoto: Boolean) =
            buildJsonObject {
                put("first_name", firstName ?: current?.firstName.orEmpty())
                put("last_name", lastName ?: current?.lastName.orEmpty())
                put("username", username ?: current?.username.orEmpty())
                put("about", about ?: current?.about.orEmpty())
                put("location", location ?: current?.location.orEmpty())
                put("website_url", website ?: current?.website.orEmpty())
                put("locale", current?.locale.orEmpty())
                put("account_type", current?.accountType.orEmpty())
                put("exclude_from_search", excludeFromSearch ?: current?.excludeFromSearch ?: false)
                if (withEmail && email != null) put("email", email)
                if (withPhoto && profileImageUrl != null) put("profile_image", profileImageUrl)
            }

        val attempts =
            buildList {
                add(payload(withEmail = email != null, withPhoto = profileImageUrl != null))
                if (email != null || profileImageUrl != null) {
                    // The email and the picture are the two fields Pinterest may refuse on their
                    // own; the rest of the edit still goes through without them.
                    add(payload(withEmail = false, withPhoto = profileImageUrl != null))
                    add(payload(withEmail = false, withPhoto = false))
                }
            }
        var lastError: Exception? = null
        for (options in attempts) {
            try {
                val response = resource("UserSettingsResource", "update", options, "/settings/profile/", post = true)
                val data = response["data"] as? JsonObject
                    ?: throw PinitException("Pinterest did not confirm the change")
                return parseUserSettings(data)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: PinitException("Pinterest refused the change")
    }

    // ---------------------------------------------------------------- users

    suspend fun user(username: String): User {
        val options =
            buildJsonObject {
                put("username", username)
                put("field_set_key", "profile")
            }
        val response = resource("UserResource", "get", options, "/$username/")
        val data = response["data"] as? JsonObject ?: throw PinitException("This profile could not be loaded")
        return parseUser(data).withCounts(username)
    }

    /**
     * The profile field set often leaves `follower_count` and `following_count` out, which showed
     * 0 on a profile that plainly has followers. When they are missing the public page is read:
     * it embeds both numbers in its JSON.
     */
    private suspend fun User.withCounts(username: String): User {
        var f = followers
        var g = following
        // The list itself is the truth when it can be read: a page's JSON carries the counts of
        // every user on it, so the first number found need not be this profile's.
        if (g == 0) {
            runCatching { following(username).size }.getOrNull()?.let { if (it > 0) g = it }
        }
        if (f == 0 || g == 0) {
            profileCounts(username)?.let { (pf, pg) ->
                if (f == 0) f = pf
                if (g == 0) g = pg
            }
        }
        return if (f == followers && g == following) this else copy(followers = f, following = g)
    }

    /** Follower and following counts from the public profile page's embedded JSON. */
    suspend fun profileCounts(username: String): Pair<Int, Int>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request =
                    Request
                        .Builder()
                        .url("https://www.pinterest.com/$username/")
                        .header("Accept", "text/html,application/xhtml+xml")
                        .header("Accept-Language", "en")
                        .build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val html = response.body?.string().orEmpty()
                    // The page embeds every user it shows, so the counts are read from the window
                    // around this profile's own handle instead of the first pair in the document.
                    val at = html.indexOf("\"username\":\"$username\"")
                    val window = if (at >= 0) html.substring(at, (at + 4000).coerceAtMost(html.length)) else html
                    val followers = Regex("\"follower_count\":\\s*(\\d+)").find(window)?.groupValues?.get(1)?.toIntOrNull()
                    val following = Regex("\"following_count\":\\s*(\\d+)").find(window)?.groupValues?.get(1)?.toIntOrNull()
                    if (followers == null && following == null) null else (followers ?: 0) to (following ?: 0)
                }
            }.getOrNull()
        }

    /** The signed-in account, read through the `/v3/users/me/` proxy. */
    suspend fun me(): User {
        val options =
            buildJsonObject {
                put("url", "/v3/users/me/")
                put(
                    "data",
                    buildJsonObject {
                        put(
                            "fields",
                            buildJsonArray {
                                add(JsonPrimitive("user.id"))
                                add(JsonPrimitive("user.username"))
                                add(JsonPrimitive("user.full_name"))
                                add(JsonPrimitive("user.image_xlarge_url"))
                                add(JsonPrimitive("user.pin_count"))
                            },
                        )
                    },
                )
            }
        val root = envelope("ApiResource", "get", options, "/", post = false)
        val fromContext = root["client_context"]?.jsonObject?.get("user")?.jsonObject
        if (fromContext != null) {
            val parsed = parseUser(fromContext)
            return parsed.withCounts(parsed.username)
        }
        val data = root.resourceResponse()?.get("data") as? JsonObject ?: throw PinitException("Not signed in")
        val parsed = parseUser(data)
        return parsed.withCounts(parsed.username)
    }

    // ------------------------------------------------------------- actions

    /** Follows or unfollows a user. */
    suspend fun followUser(userId: String, follow: Boolean) {
        val options = buildJsonObject { put("user_id", userId) }
        resource("UserFollowResource", if (follow) "create" else "delete", options, "/", post = true)
    }

    /** Likes or unlikes a pin. */
    suspend fun likePin(pinId: String, like: Boolean) {
        val options = buildJsonObject { put("pin_id", pinId) }
        resource("PinLikeResource", if (like) "create" else "delete", options, "/pin/$pinId/", post = true)
    }

    suspend fun deletePin(pinId: String) {
        val options = buildJsonObject { put("id", pinId) }
        resource("PinResource", "delete", options, "/pin/$pinId/", post = true)
    }

    /** Edits a pin's text, link and, when [boardId] is given, moves it to that board. */
    suspend fun updatePin(
        pinId: String,
        title: String,
        description: String,
        boardId: String?,
        link: String? = null,
    ) {
        val options =
            buildJsonObject {
                put("id", pinId)
                put("title", title)
                put("description", description)
                if (boardId != null) put("board_id", boardId)
                if (link != null) put("link", link)
            }
        resource("PinResource", "update", options, "/pin/$pinId/", post = true)
    }

    /** Deletes one of your own comments (`AggregatedCommentResource/delete`). */
    suspend fun deleteComment(pinId: String, commentId: String) {
        val options = buildJsonObject { put("commentId", commentId) }
        resource("AggregatedCommentResource", "delete", options, "/pin/$pinId/", post = true)
    }

    /**
     * Follows or unfollows a board — py3-pinterest's calls: `ApiResource/update` to follow and
     * `ApiResource/delete` to unfollow, both against `/v3/boards/<id>/follow/`.
     */
    suspend fun followBoard(boardId: String, follow: Boolean) {
        val options = buildJsonObject { put("url", "/v3/boards/$boardId/follow/") }
        resource("ApiResource", if (follow) "update" else "delete", options, "/", post = true)
    }

    /** Creates a pin on a board from an image link. */
    /**
     * Creates a pin from an image URL — py3-pinterest's working option set: the scrape metric and
     * the `uploaded` method, the link falling back to the image, alt text, and an optional board
     * section.
     */
    suspend fun createPin(
        imageUrl: String,
        title: String,
        description: String,
        link: String?,
        boardId: String,
        altText: String = "",
        sectionId: String? = null,
    ) {
        val options =
            buildJsonObject {
                put("board_id", boardId)
                put("image_url", imageUrl)
                put("description", description)
                put("link", link?.takeIf { it.isNotBlank() } ?: imageUrl)
                put("scrape_metric", buildJsonObject { put("source", "www_url_scrape") })
                put("method", "uploaded")
                put("title", title)
                put("alt_text", altText)
                if (!sectionId.isNullOrBlank()) put("section", sectionId)
            }
        val sourceUrl = "/pin/find/?url=${URLEncoder.encode(imageUrl, "UTF-8")}"
        resource("PinResource", "create", options, sourceUrl, post = true)
    }

    /**
     * Uploads a picture from the phone to Pinterest, the way its own pin builder does it: register
     * a media upload (`/v3/media/uploads/register/batch/`), post the bytes to the S3 bucket with
     * the parameters Pinterest hands back, then poll `VIPResource` until the picture is processed
     * and Pinterest returns its signature. The pair goes into [createPinFromUpload].
     */
    suspend fun uploadImage(bytes: ByteArray, mimeType: String = "image/jpeg"): Pair<Long, String> =
        withContext(Dispatchers.IO) {
            val uploadId = UUID.randomUUID().toString()
            val mediaInfo =
                buildJsonObject {
                    put("id", uploadId)
                    put("media_type", "image-story-pin")
                }
            val registerOptions =
                buildJsonObject {
                    put("url", "/v3/media/uploads/register/batch/")
                    // Pinterest wants a JSON *string* whose content is an array of media-info
                    // objects. Wrapping the object's own text in a string made it a string inside
                    // an array, and the register call answered HTTP 400.
                    put("data", buildJsonObject { put("media_info_list", buildJsonArray { add(mediaInfo) }.toString()) })
                }
            val registered = resource("ApiResource", "create", registerOptions, "/pin-creation-tool/", post = true)
            val data = registered["data"] as? JsonObject ?: throw PinitException("Pinterest did not open an upload")

            // The entry carries the S3 form fields under upload_parameters (or s3_upload_data).
            var entry: JsonObject? = null
            for ((_, value) in data) {
                val candidate = value as? JsonObject ?: continue
                if (candidate["upload_parameters"] != null || candidate["s3_upload_data"] != null) {
                    entry = candidate
                    break
                }
            }
            val upload = entry ?: throw PinitException("Pinterest did not say where to upload the picture")
            val params = upload.obj("upload_parameters") ?: upload.obj("s3_upload_data")
            val uploadUrl = upload.str("upload_url") ?: S3_UPLOAD_URL
            val id = upload.str("upload_id") ?: uploadId

            // The form goes to S3, not to Pinterest: no Pinterest cookies on this request.
            val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            if (params != null) {
                for ((key, value) in params) {
                    if (key == "file") continue
                    form.addFormDataPart(key, (value as? JsonPrimitive)?.contentOrNull ?: value.toString())
                }
            }
            form.addFormDataPart("file", "pinit-upload.jpg", bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
            val s3Request =
                Request
                    .Builder()
                    .url(uploadUrl)
                    .post(form.build())
                    .header("Origin", "https://www.pinterest.com")
                    .header("Referer", "https://www.pinterest.com/")
                    .build()
            uploadHttp.newCall(s3Request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw PinitException("The picture upload was refused (HTTP ${response.code})")
                }
            }

            // Wait for Pinterest to finish processing it and hand back the signature.
            var signature: String? = null
            var tries = 0
            while (signature == null && tries < 30) {
                val options =
                    buildJsonObject {
                        put("upload_ids", buildJsonArray { add(JsonPrimitive(id)) })
                    }
                val polled = runCatching { resource("VIPResource", "get", options, "/pin-creation-tool/") }.getOrNull()
                val info = polled?.let { response ->
                    val body = response["data"] as? JsonObject
                    body?.obj(id) ?: body
                }
                signature = info?.str("signature") ?: info?.str("image_signature")
                if (signature == null) {
                    delay(1500)
                    tries += 1
                }
            }
            val found = signature ?: throw PinitException("Pinterest did not finish the picture upload")
            val numericId = id.toLongOrNull() ?: throw PinitException("Pinterest sent an upload id Pinit could not read")
            numericId to found
        }

    /** Creates a pin from a picture already uploaded with [uploadImage]. */
    suspend fun createPinFromUpload(
        uploadId: Long,
        imageSignature: String,
        title: String,
        description: String,
        link: String?,
        boardId: String,
        altText: String = "",
        sectionId: String? = null,
    ) {
        val options =
            buildJsonObject {
                put("board_id", boardId)
                put("description", description)
                put("link", link?.takeIf { it.isNotBlank() } ?: "")
                put("title", title)
                put("alt_text", altText)
                put("upload_id", uploadId)
                put("image_signature", imageSignature)
                put("method", "uploaded")
                put("scrape_metric", buildJsonObject { put("source", "www_url_scrape") })
                if (!sectionId.isNullOrBlank()) put("section", sectionId)
            }
        resource("PinResource", "create", options, "/pin-creation-tool/", post = true)
    }

    /**
     * Changes the profile picture: the photo is uploaded the way a pin's picture is, and the URL
     * its signature stands for is set as `profile_image_url` — php-pinterest-bot's own "change
     * avatar" call.
     */
    suspend fun uploadProfilePhoto(bytes: ByteArray, mimeType: String = "image/jpeg"): UserSettings {
        // The pin builder's upload (register → S3 → poll) is the flow Pinterest's web client
        // uses; the classic /upload-image/ post is the fallback for a day it stops answering.
        val url =
            runCatching { uploadImage(bytes, mimeType).let { (_, signature) -> imageUrlFromSignature(signature) } }
                .getOrNull()
                ?: uploadImageClassic(bytes, mimeType)
        return updateProfile(profileImageUrl = url)
    }

    /**
     * The classic upload: the picture in the "img" field, the address of the picture back. It is
     * what the pin builder and the profile both use, since the media register call
     * (`/v3/media/uploads/register/batch/`) answers HTTP 400 for this account.
     */
    suspend fun uploadPhotoUrl(bytes: ByteArray, mimeType: String = "image/jpeg"): String? =
        uploadImageClassic(bytes, mimeType)

    private suspend fun uploadImageClassic(bytes: ByteArray, mimeType: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val form =
                    MultipartBody
                        .Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("img", "pinit-profile.jpg", bytes.toRequestBody(mimeType.toMediaTypeOrNull()))
                        .build()
                val request =
                    Request
                        .Builder()
                        .url("https://www.pinterest.com/upload-image/")
                        .post(form)
                        .header("Accept", "application/json, text/javascript, */*; q=0.01")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("X-Pinterest-AppState", "active")
                        .header("Referer", "https://www.pinterest.com/settings/profile/")
                        .header("Origin", "https://www.pinterest.com")
                        .build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = org.json.JSONObject(response.body?.string().orEmpty())
                    val data = body.optJSONObject("data") ?: body
                    data.optString("image_url").takeIf { it.isNotBlank() }
                        ?: data.optString("url").takeIf { it.isNotBlank() }
                }
            }.getOrNull()
        }

    /** The i.pinimg.com URL a signature stands for: `ab/cd/ef/abcdef….jpg`. */
    fun imageUrlFromSignature(signature: String): String {
        val s = signature.trim()
        return if (s.length >= 6) {
            "https://i.pinimg.com/originals/${s.substring(0, 2)}/${s.substring(2, 4)}/${s.substring(4, 6)}/$s.jpg"
        } else {
            "https://i.pinimg.com/originals/$s.jpg"
        }
    }

    suspend fun updateBoard(
        boardId: String,
        name: String,
        description: String,
        secret: Boolean? = null,
    ) {
        val options =
            buildJsonObject {
                put("board_id", boardId)
                put("name", name)
                put("description", description)
                if (secret != null) put("privacy", if (secret) "secret" else "public")
            }
        resource("BoardResource", "update", options, "/", post = true)
    }

    /**
     * A new section on a board you own — py3-pinterest's own option set for
     * `BoardSectionResource/create`.
     */
    suspend fun createBoardSection(boardId: String, name: String): BoardSection? {
        val options =
            buildJsonObject {
                put("board_id", boardId)
                put("initial_pins", buildJsonArray { })
                put("name", name)
                put("name_source", 0)
            }
        val response = resource("BoardSectionResource", "create", options, "/", post = true)
        return (response["data"] as? JsonObject)?.let(::parseSection)
    }

    /** Removes a section from a board you own (`BoardSectionEditResource/delete`). */
    suspend fun deleteBoardSection(sectionId: String) {
        val options = buildJsonObject { put("section_id", sectionId) }
        resource("BoardSectionEditResource", "delete", options, "/", post = true)
    }

    suspend fun deleteBoard(boardId: String) {
        val options = buildJsonObject { put("board_id", boardId) }
        resource("BoardResource", "delete", options, "/", post = true)
    }

    suspend fun boardSections(boardId: String): List<BoardSection> {
        val options =
            buildJsonObject {
                put("isPrefetch", false)
                put("board_id", boardId)
                put("page_size", 25)
                put("redux_normalize_feed", true)
                put("bookmarks", buildJsonArray { })
            }
        val response = resource("BoardSectionsResource", "get", options, "/")
        val items = response["data"] as? JsonArray ?: return emptyList()
        return items.mapNotNull { (it as? JsonObject)?.let(::parseSection) }
    }

    /**
     * The pins in one section of a board — py3-pinterest's option set for
     * `BoardSectionPinsResource/get`.
     */
    suspend fun sectionPins(sectionId: String, bookmark: String? = null): Page<Pin> {
        val options =
            buildJsonObject {
                put("currentFilter", -1)
                put("field_set_key", "react_grid_pin")
                put("is_own_profile_pins", true)
                put("page_size", 25)
                put("redux_normalize_feed", true)
                put("section_id", sectionId)
                put("orbac_subject_id", "")
                if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
            }
        val response = resource("BoardSectionPinsResource", "get", options, "/")
        return Page(pinsFrom(response["data"]), response.bookmark())
    }

    /** The pins on a profile's grid. */
    suspend fun userPins(username: String, bookmark: String? = null, userId: String? = null): Page<Pin> {
        val options =
            buildJsonObject {
                put("username", username)
                put("field_set_key", "grid_item")
                put("is_own_profile_pins", username == session.username)
                put("page_size", 25)
                if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
            }
        val response =
            try {
                resource("UserPinsResource", "get", options, "/$username/")
            } catch (e: PinitException) {
                // The newer profile grid: UserActivityPinsResource, keyed by the account's id.
                val alt =
                    buildJsonObject {
                        put("username", username)
                        put("field_set_key", "grid_item")
                        put("is_own_profile_pins", username == session.username)
                        put("exclude_add_pin_rep", true)
                        put("page_size", 25)
                        if (userId != null) put("user_id", userId)
                        if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
                    }
                resource("UserActivityPinsResource", "get", alt, "/$username/")
            }
        return Page(pinsFrom(response["data"]), response.bookmark())
    }

    /**
     * Reads a people list page by page. Pinterest answers one page at a time and hands a cursor
     * back in the echoed options; a single page is why a profile could say four following while
     * the list showed two.
     */
    private suspend fun pagedUsers(
        name: String,
        source: String,
        extra: JsonObjectBuilder.() -> Unit,
    ): List<User> {
        val out = LinkedHashMap<String, User>()
        var cursor: String? = null
        var pages = 0
        while (pages < 12) {
            val options =
                buildJsonObject {
                    put("isPrefetch", false)
                    put("page_size", 50)
                    // A one-element array, as the web client sends: an empty one is refused.
                    put("bookmarks", buildJsonArray { add(JsonPrimitive(cursor ?: "")) })
                    extra()
                }
            val response = resource(name, "get", options, source)
            val page = usersFrom(response["data"])
            page.forEach { out[it.username.ifBlank { it.id }] = it }
            val next = response.bookmark()
            if (next.isNullOrBlank() || page.isEmpty()) break
            cursor = next
            pages += 1
        }
        return out.values.toList()
    }

    suspend fun followers(username: String): List<User> {
        val id = runCatching { user(username).id }.getOrNull()
        // The shape the web client is known to send comes first; the numeric id shapes follow.
        val attempts = mutableListOf<Pair<String, Pair<String, String>>>()
        attempts += "/$username/_followers/" to ("username" to username)
        attempts += "/$username/followers/" to ("username" to username)
        if (!id.isNullOrBlank()) attempts += "/$username/_followers/" to ("user_id" to id)
        var lastError: Exception? = null
        for ((source, keyValue) in attempts) {
            try {
                return pagedUsers("UserFollowersResource", source) {
                    put("hide_find_friends_rep", true)
                    put(keyValue.first, keyValue.second)
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        // The v3 REST proxy, the other surface Pinterest's web client talks to.
        val v3 =
            runCatching {
                val key = if (!id.isNullOrBlank()) id else username
                val options =
                    buildJsonObject {
                        put("url", "/v3/users/$key/followers/")
                        put("data", buildJsonObject { put("page_size", 50) })
                    }
                resource("ApiResource", "get", options, "/$username/followers/")
            }.getOrNull()
        if (v3 != null) {
            val data = v3["data"]
            if (data != null) return usersFrom(data)
        }
        // The message says what was tried, so a 404 here can be told apart from the older build's.
        throw PinitException(
            (lastError?.message ?: "Pinterest refused the followers list") +
                " — tried the user id, the handle and the v3 proxy",
        )
    }

    suspend fun following(username: String): List<User> {
        var lastError: Exception? = null
        for (source in listOf("/$username/_following/", "/$username/following/")) {
            try {
                return pagedUsers("UserFollowingResource", source) {
                    put("hide_find_friends_rep", false)
                    put("username", username)
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: PinitException("Pinterest refused the following list")
    }

    /**
     * Pinterest's "Following" feed: the newest pins of the accounts this account follows, newest
     * accounts first, one page of each, deduplicated.
     */
    suspend fun followingFeed(username: String): Page<Pin> {
        val people = following(username).take(8)
        val pins =
            people.flatMap { person ->
                runCatching { userPins(person.username).items }.getOrDefault(emptyList())
            }
        return Page(pins.distinctBy { it.id })
    }

    /** The newest pins of a few accounts, one page each, deduplicated — used for local follows. */
    suspend fun pinsOf(usernames: List<String>): Page<Pin> {
        val pins = usernames.take(8).flatMap { runCatching { userPins(it).items }.getOrDefault(emptyList()) }
        return Page(pins.distinctBy { it.id })
    }

    /** The account's notifications feed. */
    suspend fun notifications(bookmark: String? = null): Page<PinitNotification> {
        val options =
            buildJsonObject {
                put("field_set_key", "default")
                put("page_size", 25)
                if (bookmark != null) put("bookmarks", buildJsonArray { add(JsonPrimitive(bookmark)) })
            }
        // Both names are real (NewsHubResource is the classic one, AggregatedActivityFeedResource
        // the activity feed); the feed is refused for some accounts and always signed out. A
        // refusal is an empty page, never an error screen.
        var response: JsonObject? = null
        for (name in listOf("NewsHubResource", "AggregatedActivityFeedResource")) {
            val answer =
                runCatching { resource(name, "get", options, "/notifications/") }
                    .getOrNull()
            if (answer != null) {
                response = answer
                break
            }
        }
        val answer = response ?: return Page(emptyList())
        val data = answer["data"]
        val items =
            when (data) {
                is JsonArray -> data
                is JsonObject -> data.arr("results") ?: data.arr("notifications") ?: data.arr("activity") ?: buildJsonArray { }
                else -> buildJsonArray { }
            }
        return Page(items.mapNotNull { (it as? JsonObject)?.let(::parseNotification) }, answer.bookmark())
    }

    // ------------------------------------------------------------- plumbing

    private suspend fun resource(
        name: String,
        action: String,
        options: JsonObject,
        sourceUrl: String,
        post: Boolean = false,
    ): JsonObject {
        val root = envelope(name, action, options, sourceUrl, post)
        return root.resourceResponse() ?: throw PinitException("Pinterest sent an answer Pinit could not read")
    }

    private suspend fun envelope(
        name: String,
        action: String,
        options: JsonObject,
        sourceUrl: String,
        post: Boolean,
    ): JsonObject =
        withContext(Dispatchers.IO) {
            val data =
                buildJsonObject {
                    put("options", options)
                    put("context", buildJsonObject { })
                }.toString()
            val endpoint = "https://www.pinterest.com/resource/$name/$action/"
            val request =
                if (post) {
                    Request
                        .Builder()
                        .url(endpoint)
                        .post(FormBody.Builder().add("source_url", sourceUrl).add("data", data).build())
                        .header("X-Pinterest-Source-Url", sourceUrl)
                        .build()
                } else {
                    val url =
                        endpoint
                            .toHttpUrl()
                            .newBuilder()
                            .addQueryParameter("source_url", sourceUrl)
                            .addQueryParameter("data", data)
                            .addQueryParameter("_", System.currentTimeMillis().toString())
                            .build()
                    Request
                        .Builder()
                        .url(url)
                        .header("X-Pinterest-Source-Url", sourceUrl)
                        .build()
                }
            http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    // Pinterest's own words, when it gives any, so a refusal names itself.
                    val said =
                        runCatching {
                            val root = json.parseToJsonElement(body).jsonObject
                            (root["message"] as? JsonPrimitive)?.contentOrNull
                                ?: (root.resourceResponse()?.get("message") as? JsonPrimitive)?.contentOrNull
                        }.getOrNull()?.takeIf { it.isNotBlank() }
                    throw PinitException(
                        "$name/$action answered HTTP ${response.code}" + (said?.let { ": $it" } ?: ""),
                    )
                }
                val root =
                    runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                        ?: throw PinitException("Pinterest sent a response Pinit could not read")
                val resourceResponse = root.resourceResponse()
                val status = resourceResponse?.get("status")?.let { (it as? JsonPrimitive)?.contentOrNull }
                if (status != null && status != "success") {
                    val message = (resourceResponse["message"] as? JsonPrimitive)?.contentOrNull
                    throw PinitException(message?.takeIf { it.isNotBlank() } ?: "Pinterest refused the request")
                }
                if (resourceResponse == null) {
                    val message = (root["message"] as? JsonPrimitive)?.contentOrNull
                    throw PinitException(message?.takeIf { it.isNotBlank() } ?: "Pinterest sent no data")
                }
                root
            }
        }

    companion object {
        private const val S3_UPLOAD_URL = "https://pinterest-media-upload.s3-accelerate.amazonaws.com/"

        /** Home feed field sets to try, in order, until one carries the pin's save count. */
        private val HOME_FEED_FIELD_SETS = listOf("hf_grid", "hifi", "hf_grid_partner")

        /** Chrome on Windows, the same identity the captured web client uses. */
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/152.0.0.0 Safari/537.36"
    }
}
