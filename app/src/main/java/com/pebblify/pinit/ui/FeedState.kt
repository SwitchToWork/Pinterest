package com.pebblify.pinit.ui

import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pebblify.pinit.data.Page

/**
 * A paginated feed held as Compose state: the items so far, the cursor for the
 * next page, whether a call is in flight, and the last error.
 */
class FeedState<T>(
    private val key: (T) -> String,
    private val loader: suspend (String?) -> Page<T>,
) {
    var items by mutableStateOf<List<T>>(emptyList())
        private set

    var bookmark by mutableStateOf<String?>(null)
        private set

    var loading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var end by mutableStateOf(false)
        private set

    var started by mutableStateOf(false)
        private set

    /** First page: replaces what is on screen. */
    suspend fun refresh() {
        loading = true
        error = null
        started = true
        try {
            val page = loader(null)
            items = page.items
            bookmark = page.bookmark
            end = page.bookmark == null || page.items.isEmpty()
        } catch (e: CancellationException) {
            // Leaving the screen cancels the load; that is not a failure to show the reader.
            loading = false
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Something went wrong"
        }
        loading = false
    }

    /** Throws away the list and loads the first page again (a new search). */
    suspend fun startFresh() {
        items = emptyList()
        bookmark = null
        end = false
        error = null
        started = false
        refresh()
    }

    /** Next page, appended without duplicates. */
    suspend fun loadMore() {
        if (loading || end || !started) return
        loading = true
        try {
            val page = loader(bookmark)
            val known = items.map(key).toSet()
            items = items + page.items.filter { key(it) !in known }
            bookmark = page.bookmark
            if (page.bookmark == null || page.items.isEmpty()) end = true
        } catch (e: CancellationException) {
            loading = false
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Something went wrong"
        }
        loading = false
    }
}
