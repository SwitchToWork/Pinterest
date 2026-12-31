package com.pebblify.pinit.ui.screens.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.ui.pebble.PebbleCard
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleEmpty
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble

/** One request a reader sent in, and who sent it. */
data class FeatureRequest(
    val number: Int,
    val title: String,
    val body: String,
    val by: String,
    val closed: Boolean,
)

/**
 * The requests that shipped, newest first. Nothing is fetched: the list is the requests that
 * shipped, written down as they were reported, and the button opens the request on GitHub.
 */
val FEATURE_REQUESTS: List<FeatureRequest> = emptyList()

@Composable
fun FeatureRequestsScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Feature requests", onBack = onBack)
        if (FEATURE_REQUESTS.isEmpty()) {
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                PebbleEmpty(
                    title = "No requests yet",
                    message = "Requests readers send in show up here, with who asked for them.",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                items(FEATURE_REQUESTS, key = { it.number }) { request ->
                    PebbleCard(modifier = Modifier.padding(vertical = 6.dp)) {
                        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                            Text(text = request.title, style = PebbleType.row, color = pebble.ink)
                            Text(
                                text = request.body,
                                style = PebbleType.body,
                                color = pebble.muted,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Text(
                                text =
                                    "Requested by @${request.by} · issue #${request.number} · " +
                                        if (request.closed) "Shipped" else "Open",
                                style = PebbleType.caption,
                                color = if (request.closed) pebble.accent else pebble.muted,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        PebbleActionButton(
            text = "Open a request on GitHub",
            onClick = { uriHandler.openUri("$PINIT_GITHUB/issues/new") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Spacer(Modifier.height(8.dp))
    }
}

/** A request card's surface colour, matching the rest of the page. */
internal val FeatureCardShape = RoundedCornerShape(PebbleDim.card)
