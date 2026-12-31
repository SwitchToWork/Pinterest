package com.pebblify.pinit.ui.components.layout.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.layout.navigationBars
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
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

// After a plain tap the tab's own click picks the page; if nothing changes by then, the pill goes
// back to the lit tab.
private const val TapSettleMs = 450L

/** Where the travelling pill is, in tab units: its two edges and how lifted it is. */
@Stable
private class PillState(initial: Int) {
    val start = Animatable(initial.coerceAtLeast(0).toFloat())
    val end = Animatable(initial.coerceAtLeast(0).toFloat())
    val lift = Animatable(0f)

    val centre: Float get() = (start.value + end.value) / 2f

    /**
     * Moves both edges to [target], the leading edge on the stiff spring and the trailing edge on
     * the soft one — so the pill stretches toward where it is going and its back catches up. While
     * a finger drags, [target] is the finger's own position, so the pill follows it and stretches.
     */
    suspend fun moveTo(target: Float) = coroutineScope {
        val movingRight = target > centre
        launch { start.animateTo(target, if (movingRight) TrailSpring else LeadSpring) }
        end.animateTo(target, if (movingRight) LeadSpring else TrailSpring)
    }

    /** Jumps to [target] with no animation, for a re-shown pill. */
    suspend fun jumpTo(target: Float) {
        start.snapTo(target)
        end.snapTo(target)
    }
}

/**
 * The tabs themselves, the way Mochy-Music's bar behaves: one pill that travels between them.
 *
 * A finger anywhere on the bar picks the pill up at once (it lifts, swelling a few dp and
 * brightening) and starts it moving to the tab under the finger. Drag and it follows the finger,
 * stretching between its two edges, with a tick per tab it crosses; let go and it settles on the
 * nearest tab and switches the page. A plain tap lets the tab's own click switch the page, and the
 * pill returns to the lit tab if nothing changed. Each tab squishes under a press.
 */
@Composable
internal fun PebbleTabRow(
    items: List<PebbleNavEntry>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    labels: NavLabels,
    modifier: Modifier = Modifier,
    iconSize: Dp = 22.dp,
    itemHeight: Dp = 46.dp,
) {
    val pal = pebble
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current
    val pill = remember { PillState(selectedIndex) }
    val lit = rememberUpdatedState(selectedIndex)
    val pick = rememberUpdatedState(onSelect)

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) pill.moveTo(selectedIndex.toFloat())
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .pointerInput(items.size) {
                    if (items.isEmpty()) return@pointerInput
                    coroutineScope {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val slot = size.width.toFloat() / items.size
                            fun tabAt(x: Float) = (x / slot - 0.5f).coerceIn(0f, (items.size - 1).toFloat())
                            // A finger on the bar picks the pill up and starts it moving at once.
                            launch { pill.lift.animateTo(1f, LiftSpring) }
                            launch { pill.moveTo(tabAt(down.position.x)) }
                            var dragging = false
                            var travel = 0f
                            var x = down.position.x
                            var hovered = tabAt(x).roundToInt()
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                travel += change.positionChange().x
                                x = change.position.x
                                if (!dragging && abs(travel) > viewConfiguration.touchSlop) {
                                    dragging = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (dragging) {
                                    // Taking the moves cancels the tab's own press, so a drag never
                                    // also taps the tab it started on.
                                    change.consume()
                                    val position = tabAt(x)
                                    val over = position.roundToInt()
                                    if (over != hovered) {
                                        hovered = over
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    launch { pill.moveTo(position) }
                                }
                            }
                            launch { pill.lift.animateTo(0f, SettleSpring) }
                            val target = tabAt(x).roundToInt()
                            launch { pill.moveTo(target.toFloat()) }
                            if (dragging) {
                                pick.value(target)
                            } else {
                                // The tab's click switches the page; if nothing changed, come back.
                                launch {
                                    delay(TapSettleMs)
                                    val current = lit.value
                                    if (current >= 0 && current != target) pill.moveTo(current.toFloat())
                                }
                            }
                        }
                    }
                }
                .drawBehind {
                    if (items.isEmpty()) return@drawBehind
                    val slot = size.width / items.size
                    val left = pill.start.value * slot
                    val right = (pill.end.value + 1f) * slot
                    val lift = pill.lift.value
                    // Lifted, the pill swells a few dp past its slot and brightens, as if it rose
                    // off the bar.
                    val grow = lift * 3.dp.toPx()
                    val insetX = 3.dp.toPx()
                    val insetY = 2.dp.toPx()
                    drawRoundRect(
                        color = pal.soft.copy(alpha = (pal.soft.alpha * (1f + 0.7f * lift)).coerceAtMost(1f)),
                        topLeft = Offset(left + insetX - grow, insetY - grow),
                        size = Size(
                            max(0f, right - left - insetX * 2 + grow * 2),
                            size.height - insetY * 2 + grow * 2,
                        ),
                        cornerRadius = CornerRadius((size.height - insetY * 2) / 2f + grow),
                    )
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

/** A tab squishes under a press and springs back, the way Mochy-Music's tabs do. */
@Composable
private fun Modifier.pressBounce(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.85f,
): Modifier {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press ->
                    launch { scale.animateTo(pressedScale, spring(dampingRatio = 0.6f, stiffness = 900f)) }
                is PressInteraction.Release, is PressInteraction.Cancel ->
                    launch { scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 500f)) }
            }
        }
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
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
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .weight(1f)
                .height(itemHeight)
                .pressBounce(interactionSource)
                .clip(RoundedCornerShape(PebbleDim.pill))
                .clickable(
                    interactionSource = interactionSource,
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
    /** The slab's own shape: a pill by default, so a look can square or round it. */
    shape: Shape = RoundedCornerShape(PebbleDim.pill),
) {
    val pal = pebble
    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    ShortNavigationBarDefaults.windowInsets.only(
                        WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                    ),
                ).padding(horizontal = PebbleDim.gutter, vertical = 8.dp)
                .height(60.dp)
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
    shape: Shape = RoundedCornerShape(PebbleDim.pill),
) {
    val pal = pebble
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                // Floating over the page, it still keeps clear of the gesture bar.
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 44.dp, vertical = 10.dp)
                .height(58.dp)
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
            iconSize = 21.dp,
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
