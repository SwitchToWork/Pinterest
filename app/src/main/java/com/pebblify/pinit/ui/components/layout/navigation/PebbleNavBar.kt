package com.pebblify.pinit.ui.components.layout.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.ui.NavLabels
import com.pebblify.pinit.ui.components.backdrop.backdrops.LayerBackdrop
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.glassTint
import com.pebblify.pinit.ui.pebble.pebble
import com.pebblify.pinit.ui.pebble.pebbleGlass
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One tab of the bottom bar. */
data class PebbleNavEntry(val icon: ImageVector, val label: String)

// How the pill moves: the leading edge is a stiff spring, the trailing edge a softer one, so the
// pill stretches toward the new tab and settles into it instead of sliding over as a block.
private val LeadSpring =
    spring<Float>(dampingRatio = 0.92f, stiffness = 600f, visibilityThreshold = 0.001f)
private val TrailSpring =
    spring<Float>(dampingRatio = 0.95f, stiffness = 280f, visibilityThreshold = 0.001f)

// A finger picking the pill up overshoots a touch; settling back down is softer.
private val LiftSpring = spring<Float>(dampingRatio = 0.74f, stiffness = 420f)
private val SettleSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 260f)

/** Where the travelling pill is, in tab units: its two edges and how lifted it is. */
@Stable
private class PillState(initial: Int) {
    val start = Animatable(initial.coerceAtLeast(0).toFloat())
    val end = Animatable(initial.coerceAtLeast(0).toFloat())
    val lift = Animatable(0f)

    val centre: Float get() = (start.value + end.value) / 2f

    /** Glides to [target]: whichever edge is leading runs on the stiff spring. */
    suspend fun moveTo(target: Float) = coroutineScope {
        val movingRight = target > centre
        launch { start.animateTo(target, if (movingRight) TrailSpring else LeadSpring) }
        end.animateTo(target, if (movingRight) LeadSpring else TrailSpring)
    }

    /** Stretches from the tab the finger started on ([anchor]) to the finger ([position]). */
    suspend fun follow(anchor: Int, position: Float) {
        start.snapTo(min(anchor.toFloat(), position))
        end.snapTo(max(anchor.toFloat(), position))
    }
}

/**
 * The tabs themselves: a single pill that travels between them. Tap a tab and it glides over;
 * drag across the row and the pill follows the finger, stretching from the tab you started on to
 * the one under it, and settles on the nearest tab when you let go. The tab under the pill lights
 * its icon and name, so the focus moves while the finger is still down.
 */
@Composable
internal fun PebbleTabRow(
    items: List<PebbleNavEntry>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    labels: NavLabels,
    modifier: Modifier = Modifier,
    iconSize: Dp = 23.dp,
    itemHeight: Dp = 52.dp,
) {
    val pal = pebble
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val pill = remember { PillState(selectedIndex) }
    var dragging by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex) {
        if (!dragging) pill.moveTo(selectedIndex.toFloat())
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .pointerInput(items.size, selectedIndex) {
                    if (items.isEmpty()) return@pointerInput
                    val slot = size.width.toFloat() / items.size
                    val anchor = selectedIndex.coerceIn(0, items.size - 1)
                    var position = anchor.toFloat()
                    var hovered = anchor
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            position = (offset.x / slot).coerceIn(0f, (items.size - 1).toFloat())
                            hovered = anchor
                            scope.launch { pill.lift.animateTo(1f, LiftSpring) }
                            scope.launch { pill.follow(anchor, position) }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            position = (change.position.x / slot).coerceIn(0f, (items.size - 1).toFloat())
                            scope.launch { pill.follow(anchor, position) }
                            val near = position.roundToInt().coerceIn(0, items.size - 1)
                            if (near != hovered) {
                                hovered = near
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDragEnd = {
                            val target = position.roundToInt().coerceIn(0, items.size - 1)
                            dragging = false
                            scope.launch { pill.lift.animateTo(0f, SettleSpring) }
                            if (target != selectedIndex) {
                                onSelect(target)
                            } else {
                                scope.launch { pill.moveTo(selectedIndex.toFloat()) }
                            }
                        },
                        onDragCancel = {
                            dragging = false
                            scope.launch { pill.lift.animateTo(0f, SettleSpring) }
                            scope.launch { pill.moveTo(selectedIndex.toFloat()) }
                        },
                    )
                }
                .drawBehind {
                    if (items.isEmpty()) return@drawBehind
                    val slot = size.width / items.size
                    val left = pill.start.value * slot
                    val right = (pill.end.value + 1f) * slot
                    val lift = pill.lift.value
                    val insetX = 3.dp.toPx()
                    // Lifting the pill raises it off the slab: it grows a little and gains a hairline.
                    val insetY = (2.dp.toPx() - lift * 1.5.dp.toPx()).coerceAtLeast(0f)
                    val radius = CornerRadius((size.height - insetY * 2) / 2f)
                    drawRoundRect(
                        color = pal.soft,
                        topLeft = Offset(left + insetX, insetY),
                        size = Size(max(0f, right - left - insetX * 2), size.height - insetY * 2),
                        cornerRadius = radius,
                    )
                    if (lift > 0.01f) {
                        drawRoundRect(
                            color = pal.accent.copy(alpha = 0.18f * lift),
                            topLeft = Offset(left + insetX, insetY),
                            size = Size(max(0f, right - left - insetX * 2), size.height - insetY * 2),
                            cornerRadius = radius,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                },
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, entry ->
                val hot = index == selectedIndex || abs(pill.centre - index) <= 0.5f
                PebbleTabItem(
                    entry = entry,
                    hot = hot,
                    showsLabel = labels.shows(index == selectedIndex),
                    iconSize = iconSize,
                    itemHeight = itemHeight,
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

@Composable
private fun RowScope.PebbleTabItem(
    entry: PebbleNavEntry,
    hot: Boolean,
    showsLabel: Boolean,
    iconSize: Dp,
    itemHeight: Dp,
    onClick: () -> Unit,
) {
    val pal = pebble
    val tint by animateColorAsState(if (hot) pal.accentDeep else pal.muted, tween(160), label = "tabTint")
    Box(
        modifier =
            Modifier
                .weight(1f)
                .height(itemHeight)
                .clip(RoundedCornerShape(PebbleDim.pill))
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
                imageVector = entry.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
            if (showsLabel) {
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

/**
 * The standard bar: PebbleTube's slab floating a gutter above the system bar, its glass blurred
 * against the page behind it, holding the travelling pill.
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
                    tint = glassTint(pal),
                    border = Color.Transparent,
                    frozen = glassFrozen,
                ).padding(horizontal = 6.dp),
    ) {
        PebbleTabRow(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            labels = labels,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** The floating style: a smaller pill floating above the page, the same travelling highlight. */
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
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 44.dp, vertical = 10.dp)
                .height(64.dp)
                .pebbleGlass(
                    backdrop = backdrop,
                    shape = shape,
                    tint = glassTint(pal),
                    border = pal.hair.copy(alpha = 0.9f),
                ).padding(horizontal = 6.dp),
    ) {
        PebbleTabRow(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            labels = labels,
            modifier = Modifier.fillMaxSize(),
            iconSize = 22.dp,
        )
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
            val fill by animateColorAsState(if (active) pal.soft else Color.Transparent, tween(160), label = "railFill")
            val tint by animateColorAsState(if (active) pal.accentDeep else pal.muted, tween(160), label = "railTint")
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
