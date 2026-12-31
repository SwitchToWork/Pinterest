package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.ui.FeedState
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.FeedFooter
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.PinGrid
import com.pebblify.pinit.ui.theme.PebbleType
import com.pebblify.pinit.ui.theme.pebble
import kotlinx.coroutines.launch

/** The signed-in home feed: Pinterest's own recommendations, two columns wide. */
@Composable
fun HomeScreen(graph: PinitGraph, onOpenPin: (Pin) -> Unit, onOpenSearch: () -> Unit) {
    val state = remember { FeedState<Pin>({ it.id }) { bookmark -> graph.client.homeFeed(bookmark) } }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (!state.started) state.refresh()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Pinit",
                style = PebbleType.title,
                color = pebble.ink,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = pebble.ink,
                )
            }
        }
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(pebble.card)
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = pebble.muted,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Search for ideas",
                    style = PebbleType.body,
                    color = pebble.muted,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.items.isEmpty() && state.error != null -> {
                    ErrorBox(
                        message = state.error.orEmpty(),
                        onRetry = { scope.launch { state.refresh() } },
                    )
                }
                state.items.isEmpty() && state.loading -> LoadingBox()
                state.items.isEmpty() -> {
                    EmptyBox(
                        title = "Your feed is empty",
                        message = "Search for something to start. Pins you save show up on the Saved tab.",
                    )
                }
                else -> {
                    PinGrid(
                        pins = state.items,
                        onOpen = onOpenPin,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                        footer = { FeedFooter(state = state, scope = scope) },
                    )
                }
            }
        }
    }
}
