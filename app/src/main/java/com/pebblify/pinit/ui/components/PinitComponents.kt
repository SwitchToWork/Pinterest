package com.pebblify.pinit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.data.User
import com.pebblify.pinit.ui.FeedState
import com.pebblify.pinit.ui.theme.PebbleType
import com.pebblify.pinit.ui.theme.pebble
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A page's top bar: a back arrow when there is somewhere to go back to, then the title. */
@Composable
fun PinitTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = pebble.ink,
                )
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = title,
            style = PebbleType.sheetTitle,
            color = pebble.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = PebbleType.section,
        color = pebble.muted,
        modifier = modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 6.dp),
    )
}

@Composable
fun Avatar(url: String?, name: String, size: Dp = 40.dp) {
    Box(
        modifier =
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(pebble.soft),
        contentAlignment = Alignment.Center,
    ) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = name.take(1).uppercase(),
                style = PebbleType.label,
                color = pebble.accentDeep,
            )
        }
    }
}

/** One pin in a grid: the picture, then its title when it has one. */
@Composable
fun PinCard(pin: Pin, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onClick),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(pin.ratio)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(pin.color ?: DEFAULT_PIN_COLOR)),
        ) {
            AsyncImage(
                model = pin.imageUrl,
                contentDescription = pin.title.ifBlank { "Pin" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (pin.title.isNotBlank()) {
            Text(
                text = pin.title,
                style = PebbleType.caption,
                color = pebble.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp),
            )
        }
    }
}

/** The two-column staggered grid every pin feed wears. */
@Composable
fun PinGrid(
    pins: List<Pin>,
    onOpen: (Pin) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    footer: (@Composable () -> Unit)? = null,
) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 10.dp,
    ) {
        items(pins, key = { it.id }) { pin ->
            PinCard(pin = pin, onClick = { onOpen(pin) })
        }
        if (footer != null) {
            item(span = StaggeredGridItemSpan.FullLine) { footer() }
        }
    }
}

/** A board as a card: cover, name and how many pins it holds. */
@Composable
fun BoardCard(board: Board, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onClick),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
                    .clip(RoundedCornerShape(18.dp))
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
        Text(
            text = board.name,
            style = PebbleType.row,
            color = pebble.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp),
        )
        Text(
            text = "${board.pinCount} ${if (board.pinCount == 1) "pin" else "pins"}",
            style = PebbleType.caption,
            color = pebble.muted,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp),
        )
    }
}

/** One person in a people list. */
@Composable
fun UserRow(user: User, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(url = user.avatar, name = user.displayName, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = user.displayName,
                style = PebbleType.row,
                color = pebble.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "@${user.username} · ${user.followers} followers",
                style = PebbleType.caption,
                color = pebble.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = pebble.accent)
    }
}

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = message, style = PebbleType.body, color = pebble.muted)
        Spacer(Modifier.size(8.dp))
        TextButton(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
fun EmptyBox(title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = PebbleType.row, color = pebble.ink)
        Spacer(Modifier.size(6.dp))
        Text(text = message, style = PebbleType.body, color = pebble.muted)
    }
}

/** The bottom of a paged grid: loads the next page when it comes into view. */
@Composable
fun FeedFooter(state: FeedState<*>, scope: CoroutineScope) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            state.error != null -> {
                TextButton(onClick = { scope.launch { state.loadMore() } }) {
                    Text("Could not load more. Tap to retry")
                }
            }
            state.end -> {
                Text(text = "That is everything", style = PebbleType.caption, color = pebble.muted)
            }
            else -> {
                LaunchedEffect(state.items.size) { state.loadMore() }
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.dp,
                    color = pebble.accent,
                )
            }
        }
    }
}

private const val DEFAULT_PIN_COLOR = 0xFFE2E7D8
