package com.pebblify.pinit.ui.screens

import kotlinx.coroutines.CancellationException
import com.pebblify.pinit.ui.components.PinGridFor
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.data.PinitNotification
import com.pebblify.pinit.ui.FeedState
import com.pebblify.pinit.ui.components.Avatar
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.FeedFooter
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.PinGrid
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebbleTopAppBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/**
 * Activity: the notification feed when Pinterest answers it; when it does not, the pins of the
 * accounts you follow — so the tab always shows something real instead of an HTTP error.
 */
@Composable
fun NotificationsScreen(graph: PinitGraph, onOpenPin: (String) -> Unit) {
    val state =
        remember {
            FeedState<PinitNotification>({ it.id }) { bookmark -> graph.client.notifications(bookmark) }
        }
    val scope = rememberCoroutineScope()
    var fallback by remember { mutableStateOf(false) }
    var following by remember { mutableStateOf(listOf<Pin>()) }
    var followingLoading by remember { mutableStateOf(false) }

    suspend fun loadFollowing() {
        followingLoading = true
        try {
            val users = graph.client.following(graph.session.username).take(6)
            val pins = mutableListOf<Pin>()
            for (user in users) {
                pins.addAll(runCatching { graph.client.userPins(user.username).items }.getOrDefault(emptyList()))
            }
            following = pins.distinctBy { it.id }
        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
            following = emptyList()
        }
        followingLoading = false
    }

    LaunchedEffect(Unit) {
        if (!state.started) state.refresh()
    }
    // As soon as the notification feed comes back with nothing but an error, the tab turns into
    // the pins of the accounts you follow — also after a retry, not only on the first load.
    LaunchedEffect(state.error) {
        if (state.error != null && state.items.isEmpty() && !fallback) {
            fallback = true
            loadFollowing()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopAppBar(title = if (fallback) "From people you follow" else "Activity")
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                fallback -> {
                    when {
                        followingLoading -> LoadingBox()
                        following.isEmpty() -> {
                            EmptyBox(
                                title = "Nothing here yet",
                                message =
                                    "Pinterest is not answering the notification feed for this account. " +
                                        "Follow a few accounts and their pins show up here.",
                            )
                        }
                        else -> {
                            PinGridFor(
                                graph = graph,
                                pins = following,
                                onOpen = { onOpenPin(it.id) },
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp + LocalNavClearance.current),
                            )
                        }
                    }
                }
                state.items.isEmpty() && state.error != null -> {
                    ErrorBox(state.error.orEmpty(), { scope.launch { state.refresh() } })
                }
                state.items.isEmpty() && state.loading -> LoadingBox()
                state.items.isEmpty() -> {
                    EmptyBox(
                        title = "No notifications yet",
                        message = "Likes, comments, follows and repins show up here.",
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        items(state.items, key = { it.id }) { item ->
                            PebbleNavRow(
                                leading = {
                                    Avatar(
                                        url = item.actorAvatar,
                                        name = item.actorName.ifBlank { item.actorUsername },
                                    )
                                },
                                title = item.actorName.ifBlank { item.actorUsername.ifBlank { "Pinterest" } },
                                subtitle = item.text.ifBlank { notificationLabel(item.type) },
                                onClick = item.pinId?.let { id -> { onOpenPin(id) } },
                            )
                        }
                        item { FeedFooter(state = state, scope = scope) }
                    }
                }
            }
        }
    }
}

private fun notificationLabel(type: String): String =
    when (type.lowercase()) {
        "repin", "save" -> "saved your pin"
        "comment" -> "commented on your pin"
        "follow" -> "started following you"
        "like", "reaction" -> "liked your pin"
        "tag" -> "tagged you in a pin"
        else -> "interacted with your pin"
    }
