package com.pebblify.pinit.ui.components.layout.navigation

import androidx.compose.foundation.layout.width
import androidx.compose.animation.animateColorAsState
import com.pebblify.pinit.ui.motion.curvedTween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.ui.components.backdrop.backdrops.LayerBackdrop
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.glassTint
import com.pebblify.pinit.ui.pebble.pebble
import com.pebblify.pinit.ui.pebble.pebbleGlass
import com.pebblify.pinit.ui.NavLabels
import kotlin.math.roundToInt

/** One tab of the bottom bar. */
data class PebbleNavEntry(val icon: ImageVector, val label: String)

/** The gap between tabs. The travelling pill is sized and offset from this, so it must be one value. */
private val SLOT_GAP = 2.dp

/** How far a drag must travel, in slots, before it counts as a step rather than a wobble. */
private const val SCRUB_THRESHOLD = 0.35f

/**
 * The app's primary navigation, in Pebble — PebbleTube's own bar: one slab floating a
 * gutter above the system bar, one pill per tab inside it, the chosen tab filled with the
 * accent's wash. The slab is glass: the page behind it is recorded once and blurred under
 * it, so the feed keeps moving beneath the bar as you scroll. A drag across the bar scrubs
 * between tabs.
 */
@Composable
fun PebbleNavBar(
    items: List<PebbleNavEntry>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    glassFrozen: () -> Boolean = { false },
    labels: NavLabels = NavLabels.ALWAYS,
) {
    val pal = pebble
    val shape = RoundedCornerShape(PebbleDim.pill)
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    ShortNavigationBarDefaults.windowInsets.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                    ),
                ).padding(horizontal = PebbleDim.gutter, vertical = 8.dp)
                .height(66.dp)
                .pebbleGlass(
                    backdrop = backdrop,
                    shape = shape,
                    tint = glassTint(pal).copy(alpha = 0.88f),
                    border = Color.Transparent,
                    frozen = glassFrozen,
                ).padding(horizontal = 6.dp),
    ) {
        val density = LocalDensity.current
        val haptics = LocalHapticFeedback.current
        val widthPx = with(density) { maxWidth.toPx() }
        val slotCount = items.size
        val slotWidth = if (slotCount > 0) widthPx / slotCount else widthPx

        var dragPx by remember { mutableFloatStateOf(0f) }
        var previewIndex by remember { mutableIntStateOf(-1) }
        var scrubbing by remember { mutableStateOf(false) }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(slotCount, slotWidth, selectedIndex, rtl) {
                        if (slotCount <= 0 || slotWidth <= 0f) return@pointerInput
                        val direction = if (rtl) -1f else 1f
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragPx = 0f
                                previewIndex = selectedIndex.coerceIn(0, slotCount - 1)
                                scrubbing = true
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            },
                            onHorizontalDrag = { change, delta ->
                                change.consume()
                                dragPx += delta * direction
                                val index =
                                    (selectedIndex + (dragPx / slotWidth).roundToInt())
                                        .coerceIn(0, slotCount - 1)
                                if (index != previewIndex) {
                                    previewIndex = index
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onDragEnd = {
                                val ratio = dragPx / slotWidth
                                val shift =
                                    when {
                                        ratio > SCRUB_THRESHOLD -> maxOf(1, ratio.roundToInt())
                                        ratio < -SCRUB_THRESHOLD -> minOf(-1, ratio.roundToInt())
                                        else -> 0
                                    }
                                val target = (selectedIndex + shift).coerceIn(0, slotCount - 1)
                                scrubbing = false
                                if (target != selectedIndex) onSelect(target)
                            },
                            onDragCancel = { scrubbing = false },
                        )
                    },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SLOT_GAP),
        ) {
            val activeIndex = if (scrubbing) previewIndex else selectedIndex
            items.forEachIndexed { index, entry ->
                PebbleNavItem(
                    icon = entry.icon,
                    name = entry.label,
                    selected = index == selectedIndex,
                    highlighted = index == activeIndex,
                    showsLabel = labels.shows(index == selectedIndex),
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

/**
 * One tab: the chosen tab takes the wash and the deeper accent for its glyph and name;
 * the fill is this tab's own background, so it is exactly as wide as the tab.
 */
@Composable
private fun androidx.compose.foundation.layout.RowScope.PebbleNavItem(
    icon: ImageVector,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    highlighted: Boolean = selected,
    showsLabel: Boolean = true,
) {
    val pal = pebble
    val active = selected || highlighted
    val fill by animateColorAsState(if (active) pal.soft else pal.card.copy(alpha = 0f), curvedTween(160), label = "navFill")
    val tint by animateColorAsState(if (active) pal.accentDeep else pal.muted, curvedTween(160), label = "navTint")

    Box(
        modifier =
            Modifier
                .weight(1f)
                .height(54.dp)
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(fill)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(23.dp),
            )
            if (showsLabel) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = name,
                    style = PebbleType.tab,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}


/**
 * The floating style: a smaller pill floating above the page, the chosen tab carrying the
 * accent's wash, and the same glass as the standard slab.
 */
@Composable
fun PebbleFloatingNavBar(
    items: List<PebbleNavEntry>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    labels: NavLabels = NavLabels.ALWAYS,
) {
    val pal = pebble
    val shape = RoundedCornerShape(PebbleDim.pill)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 44.dp, vertical = 10.dp)
                .height(64.dp)
                .pebbleGlass(
                    backdrop = backdrop,
                    shape = shape,
                    tint = glassTint(pal).copy(alpha = 0.88f),
                    border = pal.hair.copy(alpha = 0.9f),
                ).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEachIndexed { index, entry ->
            val active = index == selectedIndex
            val fill by animateColorAsState(if (active) pal.soft else Color.Transparent, curvedTween(160), label = "floatFill")
            val tint by animateColorAsState(if (active) pal.accentDeep else pal.muted, curvedTween(160), label = "floatTint")
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(PebbleDim.pill))
                        .background(fill)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = entry.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                    if (labels.shows(active)) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = entry.label,
                            style = PebbleType.tab,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The navigation rail, for a window wide enough to hold it: the same tabs in a column down
 * the left edge, the chosen one carrying the accent's wash.
 */
@Composable
fun PebbleNavRail(
    items: List<PebbleNavEntry>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labels: NavLabels = NavLabels.ALWAYS,
) {
    val pal = pebble
    Column(
        modifier =
            modifier
                .padding(horizontal = 10.dp, vertical = 16.dp)
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pal.card)
                .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { index, entry ->
            val active = index == selectedIndex
            val fill by animateColorAsState(if (active) pal.soft else Color.Transparent, curvedTween(160), label = "railFill")
            val tint by animateColorAsState(if (active) pal.accentDeep else pal.muted, curvedTween(160), label = "railTint")
            Column(
                modifier =
                    Modifier
                        .width(76.dp)
                        .clip(RoundedCornerShape(PebbleDim.panel))
                        .background(fill)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        ).padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
                if (labels.shows(active)) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = entry.label,
                        style = PebbleType.tab,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
