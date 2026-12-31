package com.pebblify.pinit.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** One page of a paginated feed, with the cursor for the next one. */
data class Page<T>(
    val items: List<T>,
    val bookmark: String? = null,
)

/** A pin, in the small shape every grid and closeup needs. */
@Immutable
data class Pin(
    val id: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val originalUrl: String,
    val width: Int,
    val height: Int,
    val link: String?,
    val color: Long?,
    val pinnerName: String,
    val pinnerUsername: String,
    val pinnerAvatar: String?,
    val boardName: String?,
    val saves: Int,
    val comments: Int,
    val aggregatedPinId: String?,
    val isVideo: Boolean,
    val liked: Boolean = false,
    val reactions: Int = 0,
    val videoUrl: String? = null,
    val hlsUrl: String? = null,
    /** Every slide of a multi-image pin, in order; a single-image pin has one. */
    val images: List<PinImage> = emptyList(),
    /** The picture sizes Pinterest offers for this pin, largest first. */
    val qualities: List<PinQuality> = emptyList(),
    /** The video renditions Pinterest offers, best first. */
    val videoQualities: List<PinQuality> = emptyList(),
    /**
     * Whether Pinterest actually sent a save count for this pin. Feeds such as the home feed send
     * pins without their stats, so a 0 there means "not given", not "nobody saved it".
     */
    val savesKnown: Boolean = false,
) {
    /** Width over height, clamped so a broken image cannot collapse a card. */
    val ratio: Float
        get() = if (width > 0 && height > 0) (width.toFloat() / height.toFloat()).coerceIn(0.5f, 1.9f) else 0.75f

    val webUrl: String get() = "https://www.pinterest.com/pin/$id/"
}

/** The signed-in account's own settings — what Pinterest's settings page edits. */
data class UserSettings(
    val username: String,
    val firstName: String,
    val lastName: String,
    val about: String,
    val location: String,
    val website: String,
    val country: String,
    val locale: String,
    val email: String,
    val excludeFromSearch: Boolean,
    val accountType: String,
) {
    val fullName: String get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
}

internal fun parseUserSettings(o: JsonObject): UserSettings =
    UserSettings(
        username = o.str("username").orEmpty(),
        firstName = o.str("first_name").orEmpty(),
        lastName = o.str("last_name").orEmpty(),
        about = o.str("about").orEmpty(),
        location = o.str("location").orEmpty(),
        website = o.str("website_url")?.takeIf { it.isNotBlank() } ?: o.str("domain_url").orEmpty(),
        country = o.str("country").orEmpty(),
        locale = o.str("locale").orEmpty(),
        email = o.str("email").orEmpty(),
        excludeFromSearch = o.bool("exclude_from_search") ?: false,
        accountType = o.str("account_type").orEmpty(),
    )

data class Board(
    val id: String,
    val name: String,
    val description: String,
    val pinCount: Int,
    val coverUrl: String?,
    val url: String,
    val ownerUsername: String,
    val isSecret: Boolean,
) {
    /** The board path without slashes: `username/slug`. */
    val slug: String get() = url.trim('/').split('/').lastOrNull().orEmpty()
}

data class User(
    val id: String = "",
    val username: String,
    val fullName: String,
    val avatar: String?,
    val followers: Int,
    val following: Int,
    val pins: Int,
    val about: String,
    val boardCount: Int,
) {
    val displayName: String get() = fullName.ifBlank { username }
}

data class Comment(
    val id: String,
    val text: String,
    val username: String,
    val fullName: String,
    val avatar: String?,
    val createdAt: String,
)

/** An image bucket from `images`, with its own pixel size. */
private data class ImageRef(val url: String, val width: Int, val height: Int)

/** One slide of a pin: the feed-sized picture and the original behind it. */
data class PinImage(
    val url: String,
    val originalUrl: String,
    val width: Int,
    val height: Int,
)

/** One download choice: a size Pinterest offers, with its label and URL. */
data class PinQuality(
    val label: String,
    val url: String,
    val width: Int = 0,
    val height: Int = 0,
)

private val FEED_BUCKETS = listOf("474x", "564x", "736x", "236x", "orig")
private val DETAIL_BUCKETS = listOf("orig", "736x", "564x", "474x", "236x")

private fun pickImage(images: JsonObject?, buckets: List<String>): ImageRef? {
    if (images == null) return null
    for (key in buckets) {
        val image = images.obj(key) ?: continue
        val url = image.str("url")?.takeIf { it.isNotBlank() } ?: continue
        return ImageRef(url, image.int("width") ?: 0, image.int("height") ?: 0)
    }
    return null
}

/** Turns one pin object from any feed into a [Pin], or null when it has no image. */
fun parsePin(o: JsonObject): Pin? {
    val id = o.str("id")?.takeIf { it.isNotBlank() } ?: return null
    val images = o.obj("images")
    val slides = slidesOf(o)
    val feed =
        pickImage(images, FEED_BUCKETS)
            ?: slides.firstOrNull()?.let { ImageRef(it.url, it.width, it.height) }
            ?: return null
    val original = pickImage(images, DETAIL_BUCKETS) ?: feed
    val pinner = o.obj("pinner")
    val aggregated = o.obj("aggregated_pin_data")
    val stats = aggregated?.obj("aggregated_stats")
    val saves = stats?.int("saves") ?: o.int("repin_count") ?: 0
    val savesKnown = stats?.containsKey("saves") == true || o.int("repin_count") != null
    val comments = aggregated?.int("comment_count") ?: o.int("comment_count") ?: 0
    val title = o.str("title")?.takeIf { it.isNotBlank() } ?: o.str("grid_title").orEmpty()
    val description = o.str("description")?.takeIf { it.isNotBlank() } ?: o.str("closeup_description").orEmpty()
    return Pin(
        id = id,
        title = title,
        description = description,
        imageUrl = feed.url,
        originalUrl = original.url,
        width = feed.width,
        height = feed.height,
        link = o.str("link")?.takeIf { it.isNotBlank() },
        color = parseHexColor(o.str("dominant_color")),
        pinnerName = pinner?.str("full_name").orEmpty(),
        pinnerUsername = pinner?.str("username").orEmpty(),
        pinnerAvatar = pinner?.str("image_small_url") ?: pinner?.str("image_xlarge_url"),
        boardName = o.obj("board")?.str("name"),
        saves = saves,
        savesKnown = savesKnown,
        comments = comments,
        aggregatedPinId = aggregated?.str("id"),
        isVideo = o.bool("is_video") == true || o["videos"] != null,
        videoUrl = videoUrls(o).first,
        hlsUrl = videoUrls(o).second,
        liked = (o.int("reaction_by_me") ?: 0) > 0,
        reactions = o.int("total_reaction_count") ?: reactionTotal(o),
        images = slides,
        qualities = qualitiesOf(images),
        videoQualities = videoQualitiesOf(o),
    )
}

/** Every slide of a pin: a carousel's slots, a story pin's pages, or the one picture. */
private fun slidesOf(o: JsonObject): List<PinImage> {
    val out = mutableListOf<PinImage>()
    val slots = o.obj("carousel_data")?.arr("carousel_slots")
    if (slots != null) {
        for (slot in slots) {
            val images = (slot as? JsonObject)?.obj("images") ?: continue
            val feed = pickImage(images, FEED_BUCKETS) ?: continue
            val original = pickImage(images, DETAIL_BUCKETS) ?: feed
            out.add(PinImage(url = feed.url, originalUrl = original.url, width = feed.width, height = feed.height))
        }
    }
    if (out.isEmpty()) {
        val pages = o.obj("story_pin_data")?.arr("pages")
        if (pages != null) {
            for (page in pages) {
                val blocks = (page as? JsonObject)?.arr("blocks") ?: continue
                for (block in blocks) {
                    val images = (block as? JsonObject)?.obj("image")?.obj("images") ?: continue
                    val feed = pickImage(images, FEED_BUCKETS) ?: continue
                    val original = pickImage(images, DETAIL_BUCKETS) ?: feed
                    out.add(PinImage(url = feed.url, originalUrl = original.url, width = feed.width, height = feed.height))
                    break
                }
            }
        }
    }
    if (out.isEmpty()) {
        val images = o.obj("images")
        val feed = pickImage(images, FEED_BUCKETS) ?: return emptyList()
        val original = pickImage(images, DETAIL_BUCKETS) ?: feed
        out.add(PinImage(url = feed.url, originalUrl = original.url, width = feed.width, height = feed.height))
    }
    return out
}

/** The picture sizes the `images` map carries, largest first, labelled with their pixel size. */
private fun qualitiesOf(images: JsonObject?): List<PinQuality> {
    if (images == null) return emptyList()
    val out = mutableListOf<PinQuality>()
    for ((key, value) in images) {
        val image = value as? JsonObject ?: continue
        val url = image.str("url")?.takeIf { it.isNotBlank() } ?: continue
        val width = image.int("width") ?: 0
        val height = image.int("height") ?: 0
        val label =
            when (key) {
                "orig" -> if (width > 0) "Original · $width × $height" else "Original"
                else -> if (width > 0) "$width × $height" else key
            }
        out.add(PinQuality(label = label, url = url, width = width, height = height))
    }
    return out.sortedByDescending { it.width * it.height }
}

/** The video renditions the `video_list` carries, best first. */
private fun videoQualitiesOf(o: JsonObject): List<PinQuality> {
    val list = o.obj("videos")?.obj("video_list") ?: return emptyList()
    val out = mutableListOf<PinQuality>()
    for ((key, value) in list) {
        val entry = value as? JsonObject ?: continue
        val url = entry.str("url")?.takeIf { it.isNotBlank() } ?: continue
        if (key.contains("HLS")) continue
        val width = entry.int("width") ?: 0
        val height = entry.int("height") ?: 0
        val label = if (height > 0) "$height" + "p" else key.removePrefix("V_")
        out.add(PinQuality(label = label, url = url, width = width, height = height))
    }
    return out.sortedByDescending { it.height }
}

fun parseBoard(o: JsonObject): Board? {
    val id = o.str("id")?.takeIf { it.isNotBlank() } ?: return null
    val name = o.str("name")?.takeIf { it.isNotBlank() } ?: return null
    val cover =
        o.str("image_cover_url")
            ?: o.obj("cover")?.obj("images")?.let { pickImage(it, FEED_BUCKETS)?.url }
            ?: o.str("image_cover_hd_url")
    return Board(
        id = id,
        name = name,
        description = o.str("description").orEmpty(),
        pinCount = o.int("pin_count") ?: 0,
        coverUrl = cover,
        url = o.str("url").orEmpty(),
        ownerUsername = o.obj("owner")?.str("username").orEmpty(),
        isSecret = o.bool("is_secret") == true,
    )
}

fun parseUser(o: JsonObject): User =
    User(
        id = o.str("id").orEmpty(),
        username = o.str("username").orEmpty(),
        fullName = o.str("full_name").orEmpty(),
        avatar =
            o.str("image_xlarge_url")
                ?: o.str("image_large_url")
                ?: o.str("image_medium_url")
                ?: o.str("image_small_url"),
        followers = o.int("follower_count") ?: 0,
        following = o.int("following_count") ?: 0,
        pins = o.int("pin_count") ?: 0,
        about = o.str("about").orEmpty(),
        boardCount = o.int("board_count") ?: 0,
    )

fun parseComment(o: JsonObject): Comment? {
    val text = o.str("text")?.takeIf { it.isNotBlank() } ?: return null
    val user = o.obj("user")
    return Comment(
        id = o.str("id") ?: o.str("node_id") ?: text.hashCode().toString(),
        text = text,
        username = user?.str("username").orEmpty(),
        fullName = user?.str("full_name").orEmpty(),
        avatar = user?.str("image_small_url") ?: user?.str("image_xlarge_url"),
        createdAt = o.str("created_at").orEmpty(),
    )
}

/** Pins from `data`, which is an array on feeds and `{results: [...]}` on search. */
internal fun pinsFrom(data: JsonElement?): List<Pin> =
    when (data) {
        is JsonArray -> data.mapNotNull { (it as? JsonObject)?.let(::parsePin) }
        is JsonObject -> data.arr("results")?.mapNotNull { (it as? JsonObject)?.let(::parsePin) }.orEmpty()
        else -> emptyList()
    }

internal fun boardsFrom(data: JsonElement?): List<Board> =
    when (data) {
        is JsonArray -> data.mapNotNull { (it as? JsonObject)?.let(::parseBoard) }
        is JsonObject -> data.arr("results")?.mapNotNull { (it as? JsonObject)?.let(::parseBoard) }.orEmpty()
        else -> emptyList()
    }

internal fun usersFrom(data: JsonElement?): List<User> =
    when (data) {
        is JsonArray -> data.mapNotNull { (it as? JsonObject)?.let(::parseUser) }
        is JsonObject -> data.arr("results")?.mapNotNull { (it as? JsonObject)?.let(::parseUser) }.orEmpty()
        else -> emptyList()
    }

/** The direct MP4 of a video pin, when Pinterest offers one, and its HLS playlist as a fallback. */
private fun videoUrls(o: JsonObject): Pair<String?, String?> {
    val list = o.obj("videos")?.obj("video_list") ?: return null to null
    var mp4: String? = null
    for (key in listOf("V_720P", "V_540P", "V_480P", "V_EXP7", "V_EXP6", "V_EXP5", "V_EXP4", "V_EXP3")) {
        list.obj(key)?.str("url")?.takeIf { it.isNotBlank() }?.let { mp4 = it; break }
    }
    var hls: String? = null
    for (key in listOf("V_HLSV4", "V_HLSV3_MOBILE", "V_HLSV3_WEB")) {
        list.obj(key)?.str("url")?.takeIf { it.isNotBlank() }?.let { hls = it; break }
    }
    if (hls == null) {
        for ((key, value) in list) {
            if (key.contains("HLS")) {
                (value as? JsonObject)?.str("url")?.takeIf { it.isNotBlank() }?.let { hls = it; break }
            }
        }
    }
    return mp4 to hls
}

/** The sum of every reaction type Pinterest counts on a pin. */
private fun reactionTotal(o: JsonObject): Int {
    val counts = o.obj("reaction_counts") ?: return 0
    return counts.values.sumOf { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: 0 }
}

/** One entry of the notifications feed. */
data class PinitNotification(
    val id: String,
    val type: String,
    val text: String,
    val actorName: String,
    val actorUsername: String,
    val actorAvatar: String?,
    val pinId: String?,
    val createdAt: String,
)

fun parseNotification(o: JsonObject): PinitNotification? {
    val id = o.str("id") ?: o.str("notification_id") ?: return null
    val type = o.str("type") ?: o.str("news_type") ?: ""
    val text =
        o.str("text")
            ?: o.str("message")
            ?: o.str("title")
            ?: o.str("description")
            ?: ""
    val user = o.obj("user") ?: o.arr("actors")?.firstOrNull()?.let { it as? JsonObject }
    val pin = o.obj("pin") ?: o.obj("target_pin")
    return PinitNotification(
        id = id,
        type = type,
        text = text,
        actorName = user?.str("full_name").orEmpty(),
        actorUsername = user?.str("username").orEmpty(),
        actorAvatar = user?.str("image_small_url") ?: user?.str("image_xlarge_url"),
        pinId = pin?.str("id") ?: o.str("pin_id") ?: o.obj("aggregated_pin_data")?.str("id"),
        createdAt = o.str("created_at") ?: o.str("timestamp").orEmpty(),
    )
}

/** A board section. */
data class BoardSection(
    val id: String,
    val name: String,
    val slug: String,
    val pinCount: Int,
)

fun parseSection(o: JsonObject): BoardSection? {
    val id = o.str("id") ?: return null
    return BoardSection(
        id = id,
        name = o.str("title") ?: o.str("name").orEmpty(),
        slug = o.str("slug").orEmpty(),
        pinCount = o.int("pin_count") ?: 0,
    )
}
