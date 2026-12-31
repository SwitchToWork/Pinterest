package com.pebblify.pinit.ui.components

import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

/** The sticky-note colours a creative pin is drawn on, one per pin. */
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
 * up — the pin's picture as its icon, the pinner's name, the title and the description, and a
 * white Save pill at the foot. The tilt and the colour come from the pin's own id, so a pin keeps
 * the same note every time it is drawn.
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
    val tint = remember(pin.id) { CreativeTints[seed % CreativeTints.size] }

    Box(modifier = modifier.fillMaxWidth().graphicsLayer { rotationZ = tilt }) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(tint)
                    .clickable(onClick = onClick)
                    .padding(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier =
                        Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Color.White.copy(alpha = 0.22f)),
                ) {
                    AsyncImage(
                        model = pin.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.width(10.dp))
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
                Spacer(Modifier.height(10.dp))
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
    onSave: (Pin) -> Unit,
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
            CreativePinCard(pin = pin, onClick = { onOpen(pin) }, onSave = { onSave(pin) })
        }
        if (footer != null) {
            item(span = StaggeredGridItemSpan.FullLine) { footer() }
        }
    }
}
