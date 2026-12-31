package com.pebblify.pinit.ui

import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.pebblify.pinit.data.Pin

/**
 * The Home feed kept for the life of the app: the pins already loaded, where the grid was
 * scrolled, and which topic chip was chosen.
 *
 * Without it every push — opening a pin, the search page, settings — took the Home screen out of
 * composition and threw its feed away, so coming back asked Pinterest for a fresh home feed: the
 * same cards were replaced by a different, newly ordered set and the scroll position was gone.
 * Kept here, coming back lands on the same pins, in the same place.
 */
object HomeFeedCache {
    var state: FeedState<Pin>? = null
    var scroll: LazyStaggeredGridState? = null

    /** Whether the cached feed was built for a signed-in account or for a guest. */
    var signedIn: Boolean? = null
    var topic by mutableIntStateOf(0)

    /** Drops the feed — for a sign-out, so the next account starts clean. */
    fun clear() {
        state = null
        scroll = null
        signedIn = null
        topic = 0
    }
}
