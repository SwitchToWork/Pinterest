package com.pebblify.pinit.ui

import com.pebblify.pinit.data.Pin

/**
 * The pins already on screen, by id. Opening one uses this copy when Pinterest refuses the
 * closeup call — which is what happens signed out, where `PinResource/get` answers HTTP 404 —
 * so a pin from the feed still opens with its picture, title, description and save count.
 */
object PinCache {
    private val pins = LinkedHashMap<String, Pin>()

    fun put(pin: Pin) {
        if (pin.id.isBlank()) return
        pins.remove(pin.id)
        pins[pin.id] = pin
        // Keep the map small: the newest 200 pins is more than a scroll ever shows again.
        while (pins.size > 200) {
            val oldest = pins.keys.firstOrNull() ?: break
            pins.remove(oldest)
        }
    }

    fun get(id: String): Pin? = pins[id]
}
