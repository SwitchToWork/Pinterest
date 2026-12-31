package com.pebblify.pinit.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * Pinterest's resource API answers with loosely-typed JSON whose shape changes
 * between pin kinds (image pin, story pin, video pin). Reading it through small
 * named helpers keeps every field access safe and keeps the parsers short.
 */

internal fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.int(key: String): Int? = str(key)?.toIntOrNull()

internal fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

/** The `resource_response` block of an envelope. */
internal fun JsonObject.resourceResponse(): JsonObject? = this["resource_response"] as? JsonObject

/** The next-page cursor, when there is one. `-end-` and blanks mean the end. */
internal fun JsonObject.bookmark(): String? {
    val element = this["bookmark"] ?: return null
    val value =
        (element as? JsonPrimitive)?.contentOrNull
            ?: (element as? JsonArray)?.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }
    return value?.takeIf { it.isNotBlank() && it != "-end-" }
}

/** `#RRGGBB` to an ARGB long, or null when it is not one. */
internal fun parseHexColor(raw: String?): Long? {
    val clean = raw?.trim()?.removePrefix("#") ?: return null
    if (clean.length != 6) return null
    val value = clean.toLongOrNull(16) ?: return null
    return 0xFF000000L or value
}

internal fun JsonElement?.asObjectOrNull(): JsonObject? = this as? JsonObject

internal fun JsonElement?.asArrayOrNull(): JsonArray? = this as? JsonArray
