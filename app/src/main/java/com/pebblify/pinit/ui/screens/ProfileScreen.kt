package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.data.User
import com.pebblify.pinit.ui.components.Avatar
import com.pebblify.pinit.ui.components.BoardCard
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleSectionLabel
import com.pebblify.pinit.ui.pebble.PebbleStat
import com.pebblify.pinit.ui.pebble.PebbleTopAppBar
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.theme.PebbleType
import com.pebblify.pinit.ui.theme.pebble

/** The signed-in account: who you are, your numbers, and your boards. */
@Composable
fun ProfileScreen(
    graph: PinitGraph,
    onOpenBoard: (Board) -> Unit,
    onOpenPin: (Pin) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var user by remember { mutableStateOf<User?>(null) }
    var boards by remember { mutableStateOf(listOf<Board>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        error = null
        try {
            val me = graph.client.me()
            user = me
            if (me.username.isNotBlank()) {
                graph.session.saveProfile(me.username, me.fullName, me.avatar.orEmpty())
                boards = graph.client.boards(me.username)
            }
        } catch (e: Exception) {
            error = e.message ?: "Could not load your profile"
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopAppBar(
            title = "Profile",
            actions = {
                PebbleRoundButton(
                    icon = Icons.Rounded.Settings,
                    description = "Settings",
                    onClick = onOpenSettings,
                )
            },
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val loaded = user
            when {
                loading && loaded == null -> LoadingBox()
                loaded == null && error != null -> ErrorBox(error.orEmpty(), { reload += 1 })
                loaded == null -> EmptyBox("Not signed in", "Sign in again from Settings.")
                else -> ProfileBoards(user = loaded, boards = boards, onOpenBoard = onOpenBoard)
            }
        }
    }
}

/** Someone else's profile: their numbers and their public boards. */
@Composable
fun UserScreen(
    graph: PinitGraph,
    username: String,
    onBack: () -> Unit,
    onOpenBoard: (Board) -> Unit,
) {
    var user by remember { mutableStateOf<User?>(null) }
    var boards by remember { mutableStateOf(listOf<Board>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(username, reload) {
        loading = true
        error = null
        try {
            val loaded = graph.client.user(username)
            user = loaded
            boards = runCatching { graph.client.boards(loaded.username.ifBlank { username }) }.getOrDefault(emptyList())
        } catch (e: Exception) {
            error = e.message ?: "Could not load this profile"
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "@$username", onBack = onBack)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val loaded = user
            when {
                loading && loaded == null -> LoadingBox()
                loaded == null && error != null -> ErrorBox(error.orEmpty(), { reload += 1 })
                loaded == null -> EmptyBox("Profile not found", "This account could not be loaded.")
                else -> ProfileBoards(user = loaded, boards = boards, onOpenBoard = onOpenBoard)
            }
        }
    }
}

@Composable
private fun ProfileBoards(user: User, boards: List<Board>, onOpenBoard: (Board) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Avatar(url = user.avatar, name = user.displayName, size = 76.dp)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = user.displayName,
                    style = PebbleType.sheetTitle,
                    color = pebble.ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "@${user.username}",
                    style = PebbleType.caption,
                    color = pebble.muted,
                )
                if (user.about.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = user.about,
                        style = PebbleType.body,
                        color = pebble.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PebbleStat(
                        value = user.pins.toString(),
                        label = "Pins",
                        modifier = Modifier.weight(1f),
                    )
                    PebbleStat(
                        value = user.followers.toString(),
                        label = "Followers",
                        modifier = Modifier.weight(1f),
                    )
                    PebbleStat(
                        value = user.following.toString(),
                        label = "Following",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            PebbleSectionLabel(text = "Boards", modifier = Modifier.padding(top = 4.dp))
        }
        if (boards.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "No public boards yet.",
                    style = PebbleType.body,
                    color = pebble.muted,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
        }
        items(boards, key = { it.id }) { board ->
            BoardCard(board = board, onClick = { onOpenBoard(board) })
        }
    }
}
