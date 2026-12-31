package com.pebblify.pinit.ui.screens

import kotlinx.coroutines.CancellationException
import com.pebblify.pinit.ui.components.PinGridFor
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import com.pebblify.pinit.ui.pebble.PebbleDim
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.data.User
import com.pebblify.pinit.ui.FeedState
import com.pebblify.pinit.ui.components.Avatar
import com.pebblify.pinit.ui.components.shared.PebbleMorphingPortrait
import com.pebblify.pinit.ui.components.BoardCard
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.FeedFooter
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.PinCard
import com.pebblify.pinit.ui.components.PinGrid
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleSectionLabel
import com.pebblify.pinit.ui.pebble.PebbleSegmented
import com.pebblify.pinit.ui.pebble.PebbleStat
import com.pebblify.pinit.ui.pebble.PebbleTopAppBar
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The signed-in account: who you are, your numbers, and your boards. */
@Composable
fun ProfileScreen(
    graph: PinitGraph,
    onOpenBoard: (Board) -> Unit,
    onOpenPin: (Pin) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSaved: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenPeople: (Boolean) -> Unit = {},
    onOpenEditProfile: () -> Unit = {},
) {
    var user by remember { mutableStateOf<User?>(null) }
    var boards by remember { mutableStateOf(listOf<Board>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var tab by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val pins =
        remember {
            FeedState<Pin>({ it.id }) { bookmark ->
                graph.client.userPins(
                    username = graph.session.username.ifBlank { user?.username.orEmpty() },
                    bookmark = bookmark,
                    userId = user?.id,
                )
            }
        }

    LaunchedEffect(reload) {
        loading = true
        error = null
        try {
            val me = graph.client.me()
            user = me
            if (me.username.isNotBlank()) {
                graph.session.saveProfile(me.username, me.fullName, me.avatar.orEmpty())
                boards = graph.client.boards(me.username)
                pins.refresh()
            }
        } catch (e: CancellationException) {
            throw e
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
                    icon = PebblifyIcons.Settings,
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
                else -> {
                    ProfileBoards(
                        user = loaded,
                        boards = boards,
                        pins = pins,
                        tab = tab,
                        onTab = { tab = it },
                        scope = scope,
                        onOpenBoard = onOpenBoard,
                        onOpenPin = onOpenPin,
                        onOpenSaved = onOpenSaved,
                        onOpenDownloads = onOpenDownloads,
                        onOpenPeople = onOpenPeople,
                        onOpenEditProfile = onOpenEditProfile,
                    )
                }
            }
        }
    }
}

/** Someone else's profile: their numbers, a Follow button, their pins and their public boards. */
@Composable
fun UserScreen(
    graph: PinitGraph,
    username: String,
    onBack: () -> Unit,
    onOpenBoard: (Board) -> Unit,
    onOpenPin: (Pin) -> Unit,
    onOpenPeople: (Boolean) -> Unit = {},
) {
    var user by remember { mutableStateOf<User?>(null) }
    var boards by remember { mutableStateOf(listOf<Board>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var tab by remember { mutableStateOf(0) }
    var following by remember { mutableStateOf(false) }
    var followBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pins =
        remember {
            FeedState<Pin>({ it.id }) { bookmark ->
                graph.client.userPins(username, bookmark, user?.id)
            }
        }

    LaunchedEffect(username, reload) {
        loading = true
        error = null
        try {
            val loaded = graph.client.user(username)
            user = loaded
            boards = runCatching { graph.client.boards(loaded.username.ifBlank { username }) }.getOrDefault(emptyList())
            loading = false
            pins.refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load this profile"
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "@$username", onBack = onBack)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val loaded = user
            when {
                loading && loaded == null -> LoadingBox()
                loaded == null && error != null -> ErrorBox(error.orEmpty(), { reload += 1 })
                loaded == null -> EmptyBox("Profile not found", "This account could not be loaded.")
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        ProfileHeader(
                            user = loaded,
                            onFollowers = { onOpenPeople(true) },
                            onFollowing = { onOpenPeople(false) },
                            onFollow = {
                                if (!graph.loggedIn) {
                                    // No account: the follow is kept on the device.
                                    following = graph.toggleLocalFollow(loaded.username)
                                } else if (!followBusy && loaded.id.isNotBlank()) {
                                    followBusy = true
                                    scope.launch {
                                        try {
                                            graph.client.followUser(loaded.id, !following)
                                            following = !following
                                        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
                                        }
                                        followBusy = false
                                    }
                                }
                            },
                            following = following,
                        )
                        PebbleSegmented(
                            options = listOf("Pins", "Boards"),
                            selected = tab,
                            onSelect = { tab = it },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            if (tab == 0) {
                                when {
                                    pins.items.isEmpty() && pins.error != null -> {
                                        ErrorBox(pins.error.orEmpty(), { scope.launch { pins.refresh() } })
                                    }
                                    pins.items.isEmpty() && pins.loading -> LoadingBox()
                                    pins.items.isEmpty() -> EmptyBox("No pins yet", "This account has not pinned anything.")
                                    else -> {
                                        PinGridFor(
                                            graph = graph,
                                            pins = pins.items,
                                            onOpen = onOpenPin,
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 8.dp + LocalNavClearance.current),
                                            footer = { FeedFooter(state = pins, scope = scope) },
                                        )
                                    }
                                }
                            } else {
                                BoardGrid(boards = boards, onOpenBoard = onOpenBoard)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(
    user: User,
    following: Boolean = false,
    onFollow: (() -> Unit)? = null,
    onFollowers: (() -> Unit)? = null,
    onFollowing: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PebbleMorphingPortrait(
            imageUrl = user.avatar.orEmpty(),
            fallback = user.displayName,
            diameter = 76.dp,
            accent = pebble.accent,
            onAccent = pebble.onAccent,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = user.displayName,
            style = PebbleType.sheetTitle,
            color = pebble.ink,
            textAlign = TextAlign.Center,
        )
        Text(text = "@${user.username}", style = PebbleType.caption, color = pebble.muted)
        if (user.about.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = user.about,
                style = PebbleType.body,
                color = pebble.muted,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PebbleStat(value = user.pins.toString(), label = "Pins", modifier = Modifier.weight(1f))
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(PebbleDim.panel))
                        .clickable(enabled = onFollowers != null) { onFollowers?.invoke() },
            ) {
                PebbleStat(value = user.followers.toString(), label = "Followers", modifier = Modifier.fillMaxWidth())
            }
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(PebbleDim.panel))
                        .clickable(enabled = onFollowing != null) { onFollowing?.invoke() },
            ) {
                PebbleStat(value = user.following.toString(), label = "Following", modifier = Modifier.fillMaxWidth())
            }
        }
        if (onFollow != null) {
            Spacer(Modifier.height(12.dp))
            PebblePill(
                text = if (following) "Following" else "Follow",
                selected = following,
                icon = if (following) PebblifyIcons.Check else PebblifyIcons.PersonAdd,
                onClick = onFollow,
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ProfileBoards(
    user: User,
    boards: List<Board>,
    pins: FeedState<Pin>,
    tab: Int,
    onTab: (Int) -> Unit,
    scope: CoroutineScope,
    onOpenBoard: (Board) -> Unit,
    onOpenPin: (Pin) -> Unit,
    onOpenSaved: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPeople: (Boolean) -> Unit = {},
    onOpenEditProfile: () -> Unit = {},
) {
    // Staggered, not a fixed grid: the account's pins are all different heights, and a fixed row
    // would leave a hole under every short one.
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp + LocalNavClearance.current),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 10.dp,
    ) {
        item(span = StaggeredGridItemSpan.FullLine) {
            ProfileHeader(
                user = user,
                onFollowers = { onOpenPeople(true) },
                onFollowing = { onOpenPeople(false) },
            )
        }
        item(span = StaggeredGridItemSpan.FullLine) {
            PebbleNavRow(
                title = "Edit profile",
                subtitle = "Name, username, about, location and website",
                icon = PebblifyIcons.Edit,
                chevron = true,
                onClick = onOpenEditProfile,
            )
        }
        item(span = StaggeredGridItemSpan.FullLine) {
            PebbleNavRow(
                title = "Saved boards",
                subtitle = "${boards.size} ${if (boards.size == 1) "board" else "boards"} · create and manage them",
                icon = PebblifyIcons.Bookmark,
                chevron = true,
                onClick = onOpenSaved,
            )
        }
        item(span = StaggeredGridItemSpan.FullLine) {
            PebbleNavRow(
                title = "Downloads",
                subtitle = "Photos and videos saved to this phone",
                icon = PebblifyIcons.Download,
                chevron = true,
                onClick = onOpenDownloads,
            )
        }
        item(span = StaggeredGridItemSpan.FullLine) {
            PebbleSegmented(
                options = listOf("Pins", "Boards"),
                selected = tab,
                onSelect = onTab,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (tab == 0) {
            if (pins.items.isEmpty() && pins.error != null) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    ErrorBox(pins.error.orEmpty(), { scope.launch { pins.refresh() } })
                }
            } else if (pins.items.isEmpty() && pins.loading) {
                item(span = StaggeredGridItemSpan.FullLine) { LoadingBox(modifier = Modifier.height(200.dp)) }
            } else if (pins.items.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    EmptyBox(
                        title = "No pins yet",
                        message = "Pins you create show up here.",
                    )
                }
            } else {
                items(pins.items, key = { "pin-" + it.id }) { pin ->
                    PinCard(pin = pin, onClick = { onOpenPin(pin) })
                }
                item(span = StaggeredGridItemSpan.FullLine) { FeedFooter(state = pins, scope = scope) }
            }
        } else {
            if (boards.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Text(
                        text = "No boards yet.",
                        style = PebbleType.body,
                        color = pebble.muted,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    )
                }
            }
            items(boards, key = { "board-" + it.id }) { board ->
                BoardCard(board = board, onClick = { onOpenBoard(board) })
            }
        }
    }
}

@Composable
private fun BoardGrid(boards: List<Board>, onOpenBoard: (Board) -> Unit) {
    if (boards.isEmpty()) {
        EmptyBox("No public boards yet", "This account has no public boards.")
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp + LocalNavClearance.current),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(boards, key = { it.id }) { board ->
            BoardCard(board = board, onClick = { onOpenBoard(board) })
        }
    }
}
