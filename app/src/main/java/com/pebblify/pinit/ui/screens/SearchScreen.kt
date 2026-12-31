package com.pebblify.pinit.ui.screens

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.ImeAction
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
import com.pebblify.pinit.ui.components.PinGrid
import com.pebblify.pinit.ui.components.UserRow
import com.pebblify.pinit.ui.theme.PebbleType
import com.pebblify.pinit.ui.theme.pebble
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SEARCH_TABS = listOf("Pins", "Boards", "People")

/** Search across pins, boards and people, with the search box's own suggestions. */
@Composable
fun SearchScreen(
    graph: PinitGraph,
    onOpenPin: (Pin) -> Unit,
    onOpenBoard: (Board) -> Unit,
    onOpenUser: (User) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(0) }
    var suggestions by remember { mutableStateOf(listOf<String>()) }

    val pinState = remember { FeedState<Pin>({ it.id }) { bookmark -> graph.client.searchPins(submitted, bookmark) } }
    val boardState = remember { FeedState<Board>({ it.id }) { bookmark -> graph.client.searchBoards(submitted, bookmark) } }
    val userState = remember { FeedState<User>({ it.username }) { bookmark -> graph.client.searchUsers(submitted, bookmark) } }
    val scope = rememberCoroutineScope()

    fun submit() {
        submitted = query.trim()
        suggestions = emptyList()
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
        Text(
            text = "Search",
            style = PebbleType.title,
            color = pebble.ink,
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 8.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text(text = "Search pins, boards, people", style = PebbleType.body) },
            singleLine = true,
            shape = RoundedCornerShape(50),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
            trailingIcon = {
                IconButton(onClick = { submit() }) {
                    Icon(imageVector = Icons.Rounded.Search, contentDescription = "Search")
                }
            },
        )
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SEARCH_TABS.forEachIndexed { index, label ->
                FilterChip(
                    selected = tab == index,
                    onClick = { tab = index },
                    label = { Text(text = label, style = PebbleType.pill) },
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                submitted.isBlank() -> {
                    if (suggestions.isNotEmpty()) {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(suggestions) { suggestion ->
                                Text(
                                    text = suggestion,
                                    style = PebbleType.row,
                                    color = pebble.ink,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                query = suggestion
                                                submitted = suggestion
                                                suggestions = emptyList()
                                            }.padding(horizontal = 20.dp, vertical = 12.dp),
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
                tab == 0 -> PinResults(pinState, onOpenPin, scope)
                tab == 1 -> BoardResults(boardState, onOpenBoard, scope)
                else -> PeopleResults(userState, onOpenUser, scope)
            }
        }
    }
}

@Composable
private fun PinResults(state: FeedState<Pin>, onOpenPin: (Pin) -> Unit, scope: CoroutineScope) {
    when {
        state.items.isEmpty() && state.error != null -> ErrorBox(state.error.orEmpty(), { scope.launch { state.refresh() } })
        state.items.isEmpty() && state.loading -> LoadingBox()
        state.items.isEmpty() -> EmptyBox("No pins found", "Try a different word.")
        else -> {
            PinGrid(
                pins = state.items,
                onOpen = onOpenPin,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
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
            LazyColumn(modifier = Modifier.fillMaxSize()) {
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
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.items, key = { it.username }) { user ->
                    UserRow(user = user, onClick = { onOpenUser(user) })
                }
                item { FeedFooter(state = state, scope = scope) }
            }
        }
    }
}

/** A board as a list row: cover, name, pin count. */
@Composable
fun BoardListRow(board: Board, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .width(72.dp)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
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
        Spacer(Modifier.width(12.dp))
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
