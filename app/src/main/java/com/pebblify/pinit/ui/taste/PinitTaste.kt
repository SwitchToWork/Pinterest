package com.pebblify.pinit.ui.taste

import com.pebblify.pinit.PinitGraph

/** One trait of the taste shape: its name and how strong it is, 0..1. */
data class TasteTrait(val name: String, val value: Float)

/** The persona the taste adds up to, with its glyph, name and one line. */
data class TastePersona(val icon: String, val title: String, val description: String)

/**
 * Pinit's taste profile, read from what the device has done — the topics picked in setup, the
 * pins saved, liked and viewed, the accounts followed and the searches typed. No account needed:
 * every signal is one the app already keeps locally.
 */
data class TasteProfile(
    val persona: TastePersona,
    /** How much there is to go on, 0..1: a fresh install is near zero. */
    val maturity: Float,
    /** The traits of the whole profile, one per interest category. */
    val traits: List<TasteTrait>,
    /** The same traits for the last few things looked at. */
    val recent: List<TasteTrait>,
    val variety: Float,
    val freshness: Float,
    val depth: Float,
    /** Topics the profile is built from, strongest first. */
    val topics: List<String>,
)

private val TRAIT_NAMES = listOf("Home", "Food", "Style", "Travel", "Creative", "Life")

/** Words that point at each trait, matched against titles, descriptions and searches. */
private val TRAIT_WORDS =
    mapOf(
        "Home" to listOf("home", "decor", "room", "kitchen", "bedroom", "plant", "interior", "house"),
        "Food" to listOf("food", "recipe", "cake", "coffee", "dessert", "bake", "eat", "meal"),
        "Style" to listOf("outfit", "style", "fashion", "hair", "nail", "sneaker", "wear", "dress"),
        "Travel" to listOf("travel", "beach", "mountain", "trip", "city", "nature", "sunset", "sea"),
        "Creative" to listOf("art", "draw", "photo", "diy", "craft", "tattoo", "design", "paint"),
        "Life" to listOf("quote", "motiv", "fit", "gym", "wellness", "book", "wallpaper", "mind"),
    )

/** The persona a dominant trait gives. */
private fun personaFor(dominant: String?, maturity: Float): TastePersona =
    when {
        maturity < 0.08f -> TastePersona("🧭", "The Explorer", "Just starting out. A bit of everything, and it will take shape as you save.")
        dominant == "Home" -> TastePersona("🏡", "The Homebody", "Warm rooms, plants and good light. Your boards feel lived in.")
        dominant == "Food" -> TastePersona("🍰", "The Feaster", "Recipes, bakes and a good cup of coffee. You save with your appetite.")
        dominant == "Style" -> TastePersona("👟", "The Stylist", "Outfits, hair and sneakers. You notice the details.")
        dominant == "Travel" -> TastePersona("🌍", "The Wanderer", "Coasts, mountains and city breaks. Always planning the next one.")
        dominant == "Creative" -> TastePersona("🎨", "The Maker", "Art, DIY and photography. You save what you want to make.")
        dominant == "Life" -> TastePersona("📖", "The Quiet One", "Quotes, fitness and wallpapers. The calm side of Pinterest.")
        else -> TastePersona("🧭", "The Explorer", "Chaotic and beautiful. A bit of everything.")
    }

/** Reads the device's own signals into a [TasteProfile]. */
fun readTaste(graph: PinitGraph): TasteProfile {
    val saves = graph.localSaves()
    val viewed = graph.recentPins()
    val likes = graph.localLikes()
    val follows = graph.localFollows()
    val searches = graph.recentSearches()
    val interests = graph.interests

    val scores = TRAIT_NAMES.associateWith { 0f }.toMutableMap()

    fun add(text: String, weight: Float) {
        val lower = text.lowercase()
        for ((trait, words) in TRAIT_WORDS) {
            if (words.any { lower.contains(it) }) scores[trait] = (scores[trait] ?: 0f) + weight
        }
    }

    interests.forEach { add(it, 3f) }
    saves.forEach { add(it.title, 2f) }
    viewed.forEach { add(it.title, 1f) }
    searches.forEach { add(it, 1.5f) }
    follows.forEach { add(it, 1f) }
    likes.forEach { add(it, 1f) }

    val total = scores.values.sum()
    val traits =
        TRAIT_NAMES.map { name ->
            TasteTrait(name, if (total > 0f) (scores[name] ?: 0f) / total else 0f)
        }

    // "Now": what the last few things looked at say, so the shape can be compared with the whole.
    val recentScores = TRAIT_NAMES.associateWith { 0f }.toMutableMap()
    viewed.take(6).forEach { pin ->
        val lower = pin.title.lowercase()
        for ((trait, words) in TRAIT_WORDS) {
            if (words.any { lower.contains(it) }) recentScores[trait] = (recentScores[trait] ?: 0f) + 1f
        }
    }
    val recentTotal = recentScores.values.sum()
    val recent =
        TRAIT_NAMES.map { name ->
            TasteTrait(name, if (recentTotal > 0f) (recentScores[name] ?: 0f) / recentTotal else (scores[name] ?: 0f) / (total.coerceAtLeast(1f)))
        }

    val signals = (saves.size + viewed.size + searches.size + interests.size + follows.size).toFloat()
    val maturity = (signals / 60f).coerceIn(0f, 1f)

    // Variety: how many traits have something in them, out of the six.
    val variety = (traits.count { it.value > 0.05f }.toFloat() / TRAIT_NAMES.size).coerceIn(0f, 1f)
    // Freshness: how much of what is saved came in the recent things looked at.
    val freshness = if (viewed.isEmpty()) 0f else (viewed.size.toFloat() / (viewed.size + saves.size).coerceAtLeast(1)).coerceIn(0f, 1f)
    // Depth: saves against views — how much of what is seen gets kept.
    val depth = if (viewed.isEmpty()) 0f else (saves.size.toFloat() / viewed.size.coerceAtLeast(1)).coerceIn(0f, 1f)

    val dominant = traits.maxByOrNull { it.value }?.takeIf { it.value > 0.12f }?.name
    val topics = interests.toList().ifEmpty { traits.sortedByDescending { it.value }.map { it.name } }

    return TasteProfile(
        persona = personaFor(dominant, maturity),
        maturity = maturity,
        traits = traits,
        recent = recent,
        variety = variety,
        freshness = freshness,
        depth = depth,
        topics = topics.take(8),
    )
}
