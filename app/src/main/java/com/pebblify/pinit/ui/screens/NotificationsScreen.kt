package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.PinitNotification
import com.pebblify.pinit.ui.FeedState
import com.pebblify.pinit.ui.components.Avatar
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.FeedFooter
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebbleTopAppBar
import kotlinx.coroutines.launch

/** The account's activity: who liked, commented, followed and repinned. */
@Composable
fun NotificationsScreen(graph: PinitGraph, onOpenPin: (String) -> Unit) {
    val state =
        remember {
            FeedState<PinitNotification>({ it.id }) { bookmark -> graph.client.notifications(bookmark) }
        }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (!state.started) state.refresh()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopAppBar(title = "Notifications")
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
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
