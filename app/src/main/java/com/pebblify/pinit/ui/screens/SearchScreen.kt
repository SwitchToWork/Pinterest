@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.pebblify.pinit.ui.screens

import com.pebblify.pinit.ui.components.shared.PebbleChip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.Arrangement
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import com.pebblify.pinit.ui.pebble.PebblifyIcons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.data.User
import com.pebblify.pinit.ui.FeedState
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.FeedFooter
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.PinGridFor
import com.pebblify.pinit.ui.components.UserRow
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.pebble.PebbleSearchField
import com.pebblify.pinit.ui.pebble.PebbleSectionLabel
import com.pebblify.pinit.ui.pebble.PebbleSegmented
import com.pebblify.pinit.ui.pebble.PebbleTopAppBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SEARCH_TABS = listOf("Pins", "Boards", "People")

/** Search across pins, boards and people, with the search box's own suggestions. */
@Composable
fun SearchScreen(
    graph: PinitGraph,
    seed: String,
    onOpenPin: (Pin) -> Unit,
    onOpenBoard: (Board) -> Unit,
    onOpenUser: (User) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(0) }
    var suggestions by remember { mutableStateOf(listOf<String>()) }
    var recent by remember { mutableStateOf(graph.recentSearches()) }
    var recentPins by remember { mutableStateOf(graph.recentPins()) }
    val taste = remember { com.pebblify.pinit.ui.taste.readTaste(graph) }

    val pinState = remember { FeedState<Pin>({ it.id }) { bookmark -> graph.client.searchPins(submitted, bookmark) } }
    val boardState = remember { FeedState<Board>({ it.id }) { bookmark -> graph.client.searchBoards(submitted, bookmark) } }
    val userState = remember { FeedState<User>({ it.username }) { bookmark -> graph.client.searchUsers(submitted, bookmark) } }
    val scope = rememberCoroutineScope()

    fun submit() {
        submitted = query.trim()
        suggestions = emptyList()
        graph.addRecentSearch(submitted)
        recent = graph.recentSearches()
    }

    // A topic chip on Home arrives here as a ready-made query.
    LaunchedEffect(seed) {
        if (seed.isNotBlank() && seed != submitted) {
            query = seed
            submitted = seed
            suggestions = emptyList()
        }
    }

    LaunchedEffect(submitted, tab) {
        if (submitted.isBlank()) return@LaunchedEffect
        when (tab) {
            0 -> pinState.startFresh()
            1 -> boardState.startFresh()
            else -> userState.startFresh()
        }
    }

    LaunchedEffect(query) {
        if (query.isBlank() || query == submitted) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        suggestions = runCatching { graph.client.typeahead(query.trim()) }.getOrDefault(emptyList())
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopAppBar(title = "Search")
        PebbleSegmented(
            options = SEARCH_TABS,
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                submitted.isBlank() -> {
                    if (suggestions.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            // Keyed by the suggestion itself, so the rows are reused as the
                            // suggestions change instead of every row being rebuilt.
                            items(suggestions, key = { it }) { suggestion ->
                                PebbleNavRow(
                                    title = suggestion,
                                    icon = PebblifyIcons.Search,
                                    onClick = {
                                        query = suggestion
                                        submitted = suggestion
                                        suggestions = emptyList()
                                        graph.addRecentSearch(suggestion)
                                        recent = graph.recentSearches()
                                    },
                                )
                            }
                        }
                    } else if (recent.isNotEmpty() || recentPins.isNotEmpty() || taste.topics.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            // The topics the taste profile is built from, a tap away: the same
                            // "picked for you" the feed is made of, on the search page.
                            if (taste.topics.isNotEmpty()) {
                                item {
                                    PebbleSectionLabel(
                                        text = "Picked for you",
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                }
                                item {
                                    androidx.compose.foundation.layout.FlowRow(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        taste.topics.take(8).forEach { topic ->
                                            PebbleChip(
                                                label = topic,
                                                selected = false,
                                                onClick = {
                                                    query = topic
                                                    submitted = topic
                                                    graph.addRecentSearch(topic)
                                                    recent = graph.recentSearches()
                                                },
                                            )
                                        }
                                    }
                                }
                                item { Spacer(Modifier.height(8.dp)) }
                            }
                            if (recentPins.isNotEmpty()) {
                                item {
                                    PebbleSectionLabel(
                                        text = "Recently viewed",
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        trailing = {
                                            PebblePill(
                                                text = "Clear",
                                                onClick = {
                                                    graph.clearRecentPins()
                                                    recentPins = emptyList()
                                                },
                                            )
                                        },
                                    )
                                }
                                item {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        items(recentPins, key = { it.id }) { seen ->
                                            Column(
                                                modifier =
                                                    Modifier
                                                        .width(104.dp)
                                                        .clip(RoundedCornerShape(PebbleDim.card))
                                                        .clickable {
                                                            // Only the id matters: the closeup loads the pin itself.
                                                            val seenPin =
                                                                Pin(
                                                                    id = seen.id,
                                                                    title = seen.title,
                                                                    description = "",
                                                                    imageUrl = seen.imageUrl,
                                                                    originalUrl = seen.imageUrl,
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
                                                            // Kept, so a closeup Pinterest refuses still opens it.
                                                            com.pebblify.pinit.ui.PinCache.put(seenPin)
                                                            onOpenPin(seenPin)
                                                        },
                                            ) {
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .aspectRatio(0.78f)
                                                            .clip(RoundedCornerShape(PebbleDim.card))
                                                            .background(pebble.panel),
                                                ) {
                                                    if (seen.imageUrl.isNotBlank()) {
                                                        AsyncImage(
                                                            model = seen.imageUrl,
                                                            contentDescription = seen.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize(),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = seen.title.ifBlank { "Pin" },
                                                    style = PebbleType.caption,
                                                    color = pebble.ink,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                item { Spacer(Modifier.height(8.dp)) }
                            }
                            item {
                                PebbleSectionLabel(
                                    text = "Recent searches",
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    trailing = {
                                        PebblePill(
                                            text = "Clear",
                                            onClick = {
                                                graph.clearRecentSearches()
                                                recent = emptyList()
                                            },
                                        )
                                    },
                                )
                            }
                            items(recent, key = { it }) { term ->
                                PebbleNavRow(
                                    title = term,
                                    icon = PebblifyIcons.Clock,
                                    onClick = {
                                        query = term
                                        submitted = term
                                    },
                                )
                            }
                        }
                    } else {
                        EmptyBox(
                            title = "Search Pinterest",
                            message = "Find pins, boards and people from your own account.",
                        )
                    }
                }
                tab == 0 -> PinResults(graph, pinState, onOpenPin, scope)
                tab == 1 -> BoardResults(boardState, onOpenBoard, scope)
                else -> PeopleResults(userState, onOpenUser, scope)
            }
        }

        // The search field sits at the foot of the page, in thumb reach, above the navigation
        // bar — the way PebbleTube's search does it.
        PebbleSearchField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp + LocalNavClearance.current),
            placeholder = "Search pins, boards, people",
            onSubmit = { submit() },
        )
    }
}

@Composable
private fun PinResults(
    graph: PinitGraph,
    state: FeedState<Pin>,
    onOpenPin: (Pin) -> Unit,
    scope: CoroutineScope,
) {
    when {
        state.items.isEmpty() && state.error != null -> ErrorBox(state.error.orEmpty(), { scope.launch { state.refresh() } })
        state.items.isEmpty() && state.loading -> LoadingBox()
        state.items.isEmpty() -> EmptyBox("No pins found", "Try a different word.")
        else -> {
            PinGridFor(
                graph = graph,
                pins = state.items,
                onOpen = onOpenPin,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 8.dp),
                footer = { FeedFooter(state = state, scope = scope) },
            )
        }
    }
}

@Composable
private fun BoardResults(state: FeedState<Board>, onOpenBoard: (Board) -> Unit, scope: CoroutineScope) {
    when {
        state.items.isEmpty() && state.error != null -> ErrorBox(state.error.orEmpty(), { scope.launch { state.refresh() } })
        state.items.isEmpty() && state.loading -> LoadingBox()
        state.items.isEmpty() -> EmptyBox("No boards found", "Try a different word.")
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.items, key = { it.id }) { board ->
                    BoardListRow(board = board, onClick = { onOpenBoard(board) })
                }
                item { FeedFooter(state = state, scope = scope) }
            }
        }
    }
}

@Composable
private fun PeopleResults(state: FeedState<User>, onOpenUser: (User) -> Unit, scope: CoroutineScope) {
    when {
        state.items.isEmpty() && state.error != null -> ErrorBox(state.error.orEmpty(), { scope.launch { state.refresh() } })
        state.items.isEmpty() && state.loading -> LoadingBox()
        state.items.isEmpty() -> EmptyBox("No people found", "Try a different name.")
        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.items, key = { it.username }) { user ->
                    UserRow(user = user, onClick = { onOpenUser(user) })
                }
                item { FeedFooter(state = state, scope = scope) }
            }
        }
    }
}

/** A board as a slab row: cover, name, pin count. */
@Composable
fun BoardListRow(board: Board, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(PebbleDim.panel))
                .background(pebble.card)
                .clickable(onClick = onClick)
                .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .width(72.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(PebbleDim.tile))
                    .background(pebble.panel),
        ) {
            if (!board.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = board.coverUrl,
                    contentDescription = board.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = board.name,
                style = PebbleType.row,
                color = pebble.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${board.pinCount} ${if (board.pinCount == 1) "pin" else "pins"}",
                style = PebbleType.caption,
                color = pebble.muted,
            )
        }
    }
}
