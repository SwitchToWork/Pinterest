package com.pebblify.pinit.ui.components

import com.pebblify.pinit.ui.PinCache
import com.pebblify.pinit.ui.PinViewStyle
import com.pebblify.pinit.PinitGraph
import coil3.request.crossfade
import coil3.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import kotlin.math.abs

/** The colours a note starts with, before its picture's own colour has been read. */
private val CreativeTints =
    listOf(
        Color(0xFF6B5CA5),
        Color(0xFFB4643C),
        Color(0xFF3F6E63),
        Color(0xFF8C3F55),
        Color(0xFF4A6FA5),
        Color(0xFF6D7A3A),
    )

/**
 * Creative mode's pin: a coloured sticky note, tilted a little, with a strip of tape holding it
 * up — the pin's picture shown whole at the top, the pinner's name, the title and the description,
 * and a white Save pill at the foot.
 *
 * The note is painted the picture's own dominant colour ([PinColors]), read from the picture
 * itself, so a red pin is a red note and a blue one a blue note; the pin's own id picks a colour
 * only until that colour has been read. The tilt comes from the id too, so a pin keeps the same
 * note every time it is drawn.
 */
@Composable
fun CreativePinCard(
    pin: Pin,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSave: (() -> Unit)? = null,
) {
    val seed = remember(pin.id) { abs(pin.id.hashCode()) }
    val tilt = remember(pin.id) { ((seed % 7) - 3) * 1.1f }
    var tint by remember(pin.id) { mutableStateOf(CreativeTints[seed % CreativeTints.size]) }

    // The picture's own colour, once it has been read; the card repaints when it lands.
    val context = LocalContext.current
    LaunchedEffect(pin.id) {
        val url = pin.imageUrl.ifBlank { pin.originalUrl }
        if (url.isNotBlank()) PinColors.dominant(context, url)?.let { tint = it }
    }

    // The whole picture, at its own shape: a tall pin is a tall picture, a wide one is wide.
    val ratio = remember(pin.id) { if (pin.width > 0 && pin.height > 0) (pin.width.toFloat() / pin.height).coerceIn(0.6f, 1.7f) else 0.85f }

    Box(modifier = modifier.fillMaxWidth().graphicsLayer { rotationZ = tilt }) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(tint)
                    .clickable(onClick = onClick),
        ) {
            AsyncImage(
                // No crossfade on a note: during a fling a dozen fading pictures are work nothing
                // sees, and it was a good part of the jitter.
                model =
                    remember(pin.id) {
                        ImageRequest
                            .Builder(context)
                            .data(pin.imageUrl.ifBlank { pin.originalUrl })
                            .crossfade(false)
                            .build()
                    },
                contentDescription = pin.title.ifBlank { "Pin" },
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().aspectRatio(ratio),
            )
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = pin.pinnerName.ifBlank { pin.pinnerUsername },
                        style = PebbleType.caption,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = PebblifyIcons.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (pin.title.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = pin.title,
                        style = PebbleType.row,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (pin.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = pin.description,
                        style = PebbleType.body,
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onSave != null) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                                .clickable(onClick = onSave)
                                .padding(horizontal = 18.dp, vertical = 8.dp),
                    ) {
                        Text(text = "Save", style = PebbleType.label, color = tint)
                    }
                }
            }
        }
        // The strip of tape over the note's top edge.
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .width(54.dp)
                    .height(18.dp)
                    .graphicsLayer { rotationZ = -tilt * 0.6f }
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.White.copy(alpha = 0.38f)),
        )
    }
}

/** Creative mode's feed: the sticky notes in two columns, packed by height like the normal grid. */
@Composable
fun CreativePinGrid(
    pins: List<Pin>,
    onOpen: (Pin) -> Unit,
    onSave: ((Pin) -> Unit)? = null,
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp,
    ) {
        items(pins, key = { it.id }) { pin ->
            CreativePinCard(
                pin = pin,
                onClick = {
                    PinCache.put(pin)
                    onOpen(pin)
                },
                onSave = onSave?.let { save -> { save(pin) } },
            )
        }
        if (footer != null) {
            item(span = StaggeredGridItemSpan.FullLine) { footer() }
        }
    }
}

/**
 * The pin grid every page uses: creative sticky notes when creative view is on, the usual cards
 * otherwise — so the setting reaches Search, boards, profiles and Notifications too, not only Home.
 */
@Composable
fun PinGridFor(
    graph: PinitGraph,
    pins: List<Pin>,
    onOpen: (Pin) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    footer: (@Composable () -> Unit)? = null,
    state: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    onSave: ((Pin) -> Unit)? = null,
) {
    if (graph.pinView == PinViewStyle.CREATIVE) {
        CreativePinGrid(
            pins = pins,
            onOpen = onOpen,
            onSave = onSave,
            modifier = modifier,
            contentPadding = contentPadding,
            footer = footer,
            state = state,
        )
    } else {
        PinGrid(
            pins = pins,
            onOpen = { pin ->
                PinCache.put(pin)
                onOpen(pin)
            },
            modifier = modifier,
            contentPadding = contentPadding,
            footer = footer,
            state = state,
        )
    }
}
