package com.pebblify.pinit.ui.pebble

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebblify.pinit.ui.theme.PebbleType
import com.pebblify.pinit.ui.theme.pebble

/**
 * Pebble's shapes and spacing, in one place.
 *
 * Pebble draws with three radii and nothing else: a card (28), an inset panel
 * inside a card (22), and a pill (fully round). Everything else — a chip, a
 * button, a switch, a nav bar — is a pill.
 */
object PebbleDim {
    val card = 28.dp
    val panel = 22.dp
    val tile = 18.dp
    val pill = 50.dp
    val gutter = 20.dp
    val cardPad = 18.dp
    val rowGap = 10.dp
    val groupGap = 14.dp

    /** Room a floating bar takes out of the page, so nothing ends up underneath it. */
    val navClearance = 96.dp
}

/** The page: a wash from [PebblePal.bgTop] down to [PebblePal.bg], and everything else on top. */
@Composable
fun PebblePage(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val pal = pebble
    val wash =
        remember(pal.bgTop, pal.bg) {
            Brush.verticalGradient(listOf(pal.bgTop, pal.bg, pal.bg))
        }
    Box(modifier = modifier.fillMaxSize().background(wash)) { content() }
}

/**
 * A page's head: the small line, the name, and up to two round buttons.
 *
 * Used on a pushed page (a pin, a board, settings). Root tabs use [PebbleTopAppBar].
 */
@Composable
fun PebbleTopBar(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = PebbleDim.gutter, end = PebbleDim.gutter, top = 10.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            PebbleRoundButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                description = "Back",
                onClick = onBack,
                iconSize = 18.dp,
            )
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            if (eyebrow != null) {
                Text(
                    text = eyebrow,
                    style = PebbleType.eyebrow,
                    color = pebble.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = title,
                style = PebbleType.title,
                color = pebble.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), content = actions)
    }
}

/**
 * The app's top bar on a root tab: the page's name in Pebble's title size, with the
 * bar sitting on the page itself rather than lifting or tinting as content scrolls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PebbleTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val pal = pebble
    TopAppBar(
        modifier = modifier.padding(bottom = 6.dp),
        title = {
            Column {
                Text(
                    text = title,
                    style = PebbleType.title,
                    color = pal.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = PebbleType.eyebrow,
                        color = pal.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        navigationIcon = {
            when {
                leading != null -> leading()
                onBack != null -> {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = pal.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        actions = actions,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = pal.bg,
                scrolledContainerColor = pal.bg,
                titleContentColor = pal.ink,
                navigationIconContentColor = pal.muted,
                actionIconContentColor = pal.muted,
            ),
        windowInsets = WindowInsets(0.dp),
    )
}

/**
 * The circular button every Pebble page uses: a white disc with a soft shadow, not
 * a tinted icon button. [filled] flips it to the accent for the one primary action.
 */
@Composable
fun PebbleRoundButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
) {
    val pal = pebble
    val bg by animateColorAsState(if (filled) pal.accent else pal.card, tween(180), label = "roundBg")
    Box(
        modifier =
            modifier
                .size(size)
                .clip(CircleShape)
                .background(bg)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (filled) pal.onAccent else pal.ink,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** A flat slab. No shadow: the page's tint is what makes a card read as raised. */
@Composable
fun PebbleCard(
    modifier: Modifier = Modifier,
    radius: Dp = PebbleDim.card,
    color: Color = pebble.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(radius),
        color = color,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) { Column(content = content) }
}

/** The group inside a card — a list of rows that belong together, on their own grey. */
@Composable
fun PebblePanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(PebbleDim.panel)).background(pebble.panel),
        content = content,
    )
}

/** The heading over a group. Sits outside the card, on the page, the way Pebble sets it. */
@Composable
fun PebbleSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = PebbleType.section,
            color = pebble.muted,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** A card with a heading over it — the unit every Pebble settings page is built from. */
@Composable
fun PebbleGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (header != null) PebbleSectionLabel(header)
        PebbleCard { content() }
        if (footer != null) {
            Text(
                text = footer,
                style = PebbleType.caption,
                color = pebble.muted,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp),
            )
        }
    }
}

@Composable
fun PebbleDivider(modifier: Modifier = Modifier, startInset: Dp = 0.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = startInset)
            .height(1.dp)
            .background(pebble.hair),
    )
}

/**
 * A segmented control, Pebble's way: one pill track, and the chosen segment filled
 * with the accent.
 */
@Composable
fun PebbleSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    even: Boolean = true,
) {
    val pal = pebble
    Row(
        modifier = modifier.clip(RoundedCornerShape(PebbleDim.pill)).background(pal.seg).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val on = index == selected
            val bg by animateColorAsState(if (on) pal.accent else Color.Transparent, tween(220), label = "segBg")
            val fg by animateColorAsState(if (on) pal.onAccent else pal.muted, tween(220), label = "segFg")
            Box(
                modifier =
                    Modifier
                        .then(if (even) Modifier.weight(1f) else Modifier)
                        .clip(RoundedCornerShape(PebbleDim.pill))
                        .background(bg)
                        .clickable { onSelect(index) }
                        .padding(horizontal = if (even) 10.dp else 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = PebbleType.pill,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A chip. [selected] fills it with the accent, which is how a filter says it is in force. */
@Composable
fun PebblePill(
    text: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val pal = pebble
    val bg by animateColorAsState(if (selected) pal.accent else pal.chip, tween(180), label = "pillBg")
    val fg by animateColorAsState(if (selected) pal.onAccent else pal.ink, tween(180), label = "pillFg")
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(bg)
                .clickable(onClick = onClick)
                .padding(horizontal = 15.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(text, style = PebbleType.pill, color = fg, maxLines = 1)
    }
}

/** A chip in a filter row: selected takes the accent's wash and deeper ink, not the accent fill. */
@Composable
fun PebbleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = pebble
    val fill by animateColorAsState(if (selected) pal.soft else pal.chip, label = "chipFill")
    val ink by animateColorAsState(if (selected) pal.accentDeep else pal.ink, label = "chipInk")
    Row(
        modifier =
            modifier
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(fill)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
    ) {
        Text(
            text = label,
            style = PebbleType.pill,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A search field, as a pill: no underline, no floating label — a grey pill with a
 * magnifier at the left and a clear button that only appears once there is something
 * to clear.
 */
@Composable
fun PebbleSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search",
    onSubmit: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val pal = pebble
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(pal.chip)
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(10.dp))
        } else {
            Icon(Icons.Rounded.Search, null, tint = pal.muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = PebbleType.body.copy(fontSize = PebbleType.row.fontSize),
                    color = pal.muted,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = PebbleType.row.copy(color = pal.ink),
                cursorBrush = SolidColor(pal.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit?.invoke() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(pal.hair)
                    .clickable { onClear?.invoke(); if (onClear == null) onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, "Clear", tint = pal.ink, modifier = Modifier.size(15.dp))
            }
        }
    }
}

/** The filled button at the foot of a sheet, and anywhere a page has one thing to press. */
@Composable
fun PebblePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val pal = pebble
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(PebbleDim.pill))
                .background(if (enabled) pal.accent else pal.hair)
                .clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (enabled) pal.onAccent else pal.muted, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text = text,
            style = PebbleType.pill.copy(fontSize = 16.sp),
            color = if (enabled) pal.onAccent else pal.muted,
            maxLines = 1,
        )
    }
}

/**
 * A tappable row: icon, name, optional second line, optional trailing content.
 * The workhorse — a setting, a board, a comment and a suggestion are all this row.
 */
@Composable
fun PebbleNavRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    chevron: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val pal = pebble
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = PebbleDim.cardPad, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            leading != null -> {
                leading()
                Spacer(Modifier.width(14.dp))
            }
            icon != null -> {
                Icon(icon, null, tint = pal.ink, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = PebbleType.row,
                color = pal.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = PebbleType.body,
                    color = pal.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
        if (chevron) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.ChevronRight, null, tint = pal.muted, modifier = Modifier.size(20.dp))
        }
    }
}

/** A number with its unit and its name — the small stat tile. */
@Composable
fun PebbleStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
) {
    PebbleCard(modifier, radius = PebbleDim.panel) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 13.dp)) {
            Text(
                text =
                    buildAnnotatedString {
                        append(value)
                        if (unit != null) {
                            withStyle(SpanStyle(fontSize = PebbleType.unit.fontSize, fontWeight = FontWeight.SemiBold)) {
                                append(unit)
                            }
                        }
                    },
                style = PebbleType.stat,
                color = pebble.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(label, style = PebbleType.statLabel, color = pebble.muted, maxLines = 1)
        }
    }
}

/** What a page says when it has nothing to show: one line of what happened, one of what to do. */
@Composable
fun PebbleEmpty(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val pal = pebble
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            Box(
                Modifier.size(56.dp).clip(CircleShape).background(pal.panel),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = pal.muted, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.height(16.dp))
        }
        Text(title, style = PebbleType.row, color = pal.ink, textAlign = TextAlign.Center)
        if (message != null) {
            Spacer(Modifier.height(6.dp))
            Text(message, style = PebbleType.body, color = pal.muted, textAlign = TextAlign.Center)
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            PebblePill(actionLabel, selected = true, onClick = onAction)
        }
    }
}

/** A placeholder bar, for the frame before a shelf arrives. */
@Composable
fun PebbleSkeleton(modifier: Modifier = Modifier, height: Dp = 16.dp, radius: Dp = 8.dp) {
    Box(modifier.clip(RoundedCornerShape(radius)).background(pebble.panel).height(height))
}

/** A sheet's surface: the drag handle, the title, and the content under it. */
@Composable
fun PebbleSheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClose: (() -> Unit)? = null,
    handle: Boolean = true,
) {
    val pal = pebble
    Column(modifier.fillMaxWidth()) {
        if (handle) {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 12.dp)
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.hair),
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(start = PebbleDim.gutter, end = PebbleDim.gutter, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = PebbleType.sheetTitle, color = pal.ink)
                if (subtitle != null) {
                    Text(subtitle, style = PebbleType.body, color = pal.muted)
                }
            }
            if (onClose != null) {
                PebbleRoundButton(Icons.Rounded.Close, "Close", onClose, size = 38.dp, iconSize = 18.dp)
            }
        }
    }
}

/** A hairline outline, for the rare card that needs an edge. */
fun Modifier.pebbleHairline(color: Color, radius: Dp = PebbleDim.card): Modifier =
    border(1.dp, color, RoundedCornerShape(radius))

/** One tab of the bottom bar. */
data class PebbleNavEntry(val icon: ImageVector, val label: String)

/**
 * The bottom navigation bar, in Pebble.
 *
 * One slab, floating a gutter above the system bar, and one pill per tab inside it.
 * The chosen tab is filled with the accent's wash; everything else is muted ink.
 * The fill belongs to the tab, not to an indicator that travels between them.
 */
@Composable
fun PebbleNavBar(
    items: List<PebbleNavEntry>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pal = pebble
    val shape = RoundedCornerShape(PebbleDim.pill)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = PebbleDim.gutter, vertical = 8.dp)
                .height(66.dp)
                .clip(shape)
                .background(pal.card)
                .border(1.dp, pal.hair, shape)
                .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEachIndexed { index, item ->
            val active = index == selectedIndex
            val fill by animateColorAsState(if (active) pal.soft else Color.Transparent, tween(160), label = "navFill")
            val tint by animateColorAsState(if (active) pal.accentDeep else pal.muted, tween(160), label = "navTint")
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
                            onClick = { onSelect(index) },
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(23.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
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
