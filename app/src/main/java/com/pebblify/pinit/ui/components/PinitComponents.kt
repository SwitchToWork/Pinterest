package com.pebblify.pinit.ui.components

import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.pebblify.pinit.ui.components.shared.PebbleLoadingIndicator
import com.pebblify.pinit.ui.components.shared.PebbleSpinner
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import com.pebblify.pinit.data.PinImage
import com.pebblify.pinit.data.User
import com.pebblify.pinit.ui.FeedState
import com.pebblify.pinit.ui.pebble.PebbleCard
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleEmpty
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A pin in a feed, as PebbleTube draws a video card: one flat slab — picture and
 * text inside the same card, the page's wash showing between them.
 */
@Composable
fun PinCard(pin: Pin, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // Built once per pin, not on every frame the grid recomposes while it flings.
    val slides = remember(pin) { pin.slides() }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pebble.card)
                .clickable(onClick = onClick)
                .padding(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(pin.ratio)
                    .clip(RoundedCornerShape(PebbleDim.tile))
                    .background(pebble.panel),
        ) {
            if (slides.size > 1) {
                // A multi-image pin: swipe across its slides, with Pinterest's dots under it.
                val pager = rememberPagerState(pageCount = { slides.size })
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    AsyncImage(
                        model = slides[page].url,
                        contentDescription = pin.title.ifBlank { "Pin" },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Row(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (index in slides.indices) {
                        val active = index == pager.currentPage
                        Box(
                            modifier =
                                Modifier
                                    .size(if (active) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (active) 1f else 0.55f)),
                        )
                    }
                }
            } else {
                AsyncImage(
                    model = pin.imageUrl,
                    contentDescription = pin.title.ifBlank { "Pin" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Column(modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
            if (pin.title.isNotBlank()) {
                Text(
                    text = pin.title,
                    style = PebbleType.row,
                    color = pebble.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // A feed that sends no save count gets no "0 saves": the pinner (and the board, when
            // there is one) is what Pinterest itself shows under a pin.
            val meta =
                listOf(
                    pin.pinnerName.ifBlank { pin.pinnerUsername },
                    if (pin.savesKnown) "${pin.saves} saves" else pin.boardName.orEmpty(),
                ).filter { it.isNotBlank() }.joinToString(" · ")
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = meta,
                    style = PebbleType.caption,
                    color = pebble.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Every slide of a pin, with the one picture as the fallback for a pin parsed before carousels. */
fun Pin.slides(): List<PinImage> =
    if (images.isNotEmpty()) images else listOf(PinImage(imageUrl, originalUrl, width, height))

/** The two-column staggered grid every pin feed wears. */
@Composable
fun PinGrid(
    pins: List<Pin>,
    onOpen: (Pin) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    footer: (@Composable () -> Unit)? = null,
    state: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 2.dp,
    ) {
        items(pins, key = { it.id }) { pin ->
            PinCard(pin = pin, onClick = { onOpen(pin) })
        }
        if (footer != null) {
            item(span = StaggeredGridItemSpan.FullLine) { footer() }
        }
    }
}

/**
 * Packs pins into two columns by running height, so a short pin never leaves a hole under it the
 * way a fixed row of two does. A pin's share of the column is 1 / its width-over-height ratio.
 */
fun masonryColumns(pins: List<Pin>): List<List<Pin>> {
    val left = mutableListOf<Pin>()
    val right = mutableListOf<Pin>()
    var leftHeight = 0f
    var rightHeight = 0f
    for (pin in pins) {
        val height = 1f / pin.ratio
        if (leftHeight <= rightHeight) {
            left.add(pin)
            leftHeight += height
        } else {
            right.add(pin)
            rightHeight += height
        }
    }
    return listOf(left, right)
}

/** A board as a slab card: cover, name and how many pins it holds. */
@Composable
fun BoardCard(board: Board, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pebble.card)
                .clickable(onClick = onClick)
                .padding(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.35f)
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
        Column(modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
            Text(
                text = board.name,
                style = PebbleType.row,
                color = pebble.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${board.pinCount} ${if (board.pinCount == 1) "pin" else "pins"}",
                style = PebbleType.caption,
                color = pebble.muted,
            )
        }
    }
}

/** One person in a people list. */
@Composable
fun UserRow(user: User, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                // The same gap a board row carries: without it two rounded slabs sit flush and
                // their corners read as one broken card.
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(PebbleDim.panel))
                .background(pebble.card)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(url = user.avatar, name = user.displayName, size = 44.dp)
        Spacer(Modifier.width(14.dp))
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
fun Avatar(url: String?, name: String, size: Dp = 40.dp) {
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(pebble.soft),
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

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        PebbleLoadingIndicator(modifier = modifier)
    }
}

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        PebbleEmpty(
            title = "Could not load this",
            message = message,
            actionLabel = "Try again",
            onAction = onRetry,
        )
    }
}

@Composable
fun EmptyBox(title: String, message: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        PebbleEmpty(title = title, message = message)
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
                PebblePill(text = "Tap to retry", onClick = { scope.launch { state.loadMore() } })
            }
            state.end -> {
                Text(text = "That is everything", style = PebbleType.caption, color = pebble.muted)
            }
            else -> {
                LaunchedEffect(state.items.size) { state.loadMore() }
                PebbleSpinner(modifier = Modifier.size(24.dp))
            }
        }
    }
}

/** A tint behind an image while it loads. */
internal val PinPlaceholder: Color = Color(0xFFE2E7D8)
