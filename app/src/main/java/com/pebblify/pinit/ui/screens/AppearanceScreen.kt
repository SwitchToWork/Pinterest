package com.pebblify.pinit.ui.screens

import com.pebblify.pinit.ui.PinViewStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.FontChoice
import com.pebblify.pinit.ui.NavLabels
import com.pebblify.pinit.ui.NavStyle
import com.pebblify.pinit.ui.pebble.PebbleDivider
import com.pebblify.pinit.ui.pebble.PebbleGroup
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import com.pebblify.pinit.ui.theme.PebblePalettes
import com.pebblify.pinit.ui.theme.ThemeMode

/** The palette catalogue, in PebbleTube's order: its own modes first, then the named palettes. */
private val THEME_OPTIONS: List<Pair<ThemeMode, String>> =
    listOf(
        ThemeMode.SYSTEM to "Follow system",
        ThemeMode.SAGE to "Pebble sage",
        ThemeMode.LIGHT to "Pure light",
        ThemeMode.OLED to "True black",
        ThemeMode.DARK to "Flow default",
        ThemeMode.MONOCHROME to "Monochrome",
        ThemeMode.CATPPUCCIN to "Catppuccin",
        ThemeMode.GREEN_APPLE to "Green Apple",
        ThemeMode.LAVENDER_MIST to "Lavender Mist",
        ThemeMode.NORDIC_HORIZON to "Nordic Horizon",
        ThemeMode.TAKO to "Tako",
        ThemeMode.YIN_YANG to "Yin Yang",
        ThemeMode.STRAWBERRY_DAIQUIRI to "Strawberry Daiquiri",
        ThemeMode.KANAGAWA to "Kanagawa",
        ThemeMode.TOKYO_NIGHT to "Tokyo Night",
        ThemeMode.ROSE_PINE to "Rosé Pine",
        ThemeMode.EVERFOREST to "Everforest",
        ThemeMode.GRUVBOX to "Gruvbox",
        ThemeMode.DRACULA to "Dracula",
        ThemeMode.SOLARIZED to "Solarized",
        ThemeMode.TIDE to "Tide",
        ThemeMode.CAFFEINE to "Caffeine",
        ThemeMode.CLAUDE to "Claude",
        ThemeMode.OCEAN_BLUE to "Deep Ocean",
        ThemeMode.GUNMETAL to "Gunmetal",
        ThemeMode.COSMIC_VOID to "Cosmic Void",
        ThemeMode.CYBERPUNK to "Cyberpunk",
        ThemeMode.ROYAL_GOLD to "Royal Gold",
        ThemeMode.CREAM_LIGHT to "Cream Paper",
    )

private fun ThemeMode.display(): String = name

/**
 * Appearance, PebbleTube's way: the palette catalogue, the font, and the navigation's look —
 * style, labels and whether a drag scrubs between tabs.
 */
@Composable
fun AppearanceScreen(graph: PinitGraph, onBack: () -> Unit, onOpenShapes: () -> Unit = {}) {
    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Appearance", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            PebbleGroup(header = "Theme") {
                THEME_OPTIONS.forEachIndexed { index, (mode, name) ->
                    if (index > 0) PebbleDivider(startInset = 18.dp)
                    ThemeRow(
                        mode = mode,
                        name = name,
                        selected = graph.themeMode == mode,
                        onClick = { graph.setTheme(mode) },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            PebbleGroup(header = "Font") {
                FontRow("OneGit Sans", "PebbleTube's own face", FontChoice.ONEGIT, graph)
                PebbleDivider(startInset = 18.dp)
                FontRow("Google Sans Flex", "Google's flexible face", FontChoice.GOOGLE_SANS, graph)
                PebbleDivider(startInset = 18.dp)
                FontRow("Condensed", "The phone's condensed sans", FontChoice.CONDENSED, graph)
                PebbleDivider(startInset = 18.dp)
                FontRow("Serif", "The phone's serif", FontChoice.SERIF, graph)
                PebbleDivider(startInset = 18.dp)
                FontRow("System", "The phone's own font", FontChoice.SYSTEM, graph)
            }

            Spacer(Modifier.height(14.dp))
            PebbleGroup(header = "Navigation") {
                NavStyleRow("Standard", "Pebble's slab with a pill per tab", NavStyle.STANDARD, graph)
                PebbleDivider(startInset = 18.dp)
                NavStyleRow("Floating", "A smaller pill floating above the page", NavStyle.FLOATING, graph)
                PebbleDivider(startInset = 18.dp)
                NavStyleRow(
                    "Motion",
                    "A pill that follows a finger and stretches as it travels",
                    NavStyle.MOTION,
                    graph,
                )
                PebbleDivider(startInset = 18.dp)
                NavStyleRow(
                    "Floating motion",
                    "The travelling pill on a small bar floating over the page",
                    NavStyle.MOTION_FLOATING,
                    graph,
                )
                PebbleDivider(startInset = 18.dp)
                NavStyleRow(
                    "Pebblify",
                    "A tab-wide indicator that stretches as it travels",
                    NavStyle.PEBBLIFY,
                    graph,
                )
            }

            Spacer(Modifier.height(14.dp))
            PebbleGroup(header = "Navigation labels") {
                NavLabelsRow("Always", NavLabels.ALWAYS, graph)
                PebbleDivider(startInset = 18.dp)
                NavLabelsRow("Selected tab only", NavLabels.SELECTED, graph)
                PebbleDivider(startInset = 18.dp)
                NavLabelsRow("Never", NavLabels.NEVER, graph)
            }

            Spacer(Modifier.height(14.dp))
            PebbleGroup(header = "Pin view") {
                PinViewRow(
                    "Normal",
                    "Pins as two columns of cards",
                    PinViewStyle.NORMAL,
                    graph,
                )
                PebbleDivider(startInset = 18.dp)
                PinViewRow(
                    "Creative",
                    "Pins as tilted sticky notes with tape",
                    PinViewStyle.CREATIVE,
                    graph,
                )
            }

            Spacer(Modifier.height(14.dp))
            PebbleGroup(header = "Animation speed") {
                val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
                speeds.forEachIndexed { index, speed ->
                    if (index > 0) PebbleDivider(startInset = 18.dp)
                    SpeedRow(speed, graph)
                }
            }

            Spacer(Modifier.height(14.dp))
            PebbleGroup(header = "Shapes") {
                PebbleNavRow(
                    title = "Shape library",
                    subtitle = "All 35 Material 3 Expressive shapes",
                    icon = PebblifyIcons.Category,
                    chevron = true,
                    onClick = onOpenShapes,
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ThemeRow(mode: ThemeMode, name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PebbleNavRow(
            title = name,
            leading = { ThemeSwatch(mode) },
            trailing = {
                if (selected) {
                    Icon(
                        imageVector = PebblifyIcons.Check,
                        contentDescription = "Selected",
                        tint = pebble.accent,
                    )
                }
            },
            onClick = onClick,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Three dots of the palette: its accent, its page and its card. */
@Composable
private fun ThemeSwatch(mode: ThemeMode) {
    val colors =
        when (mode) {
            ThemeMode.SYSTEM, ThemeMode.SAGE -> listOf(pebble.accent, pebble.bg, pebble.card)
            ThemeMode.LIGHT -> listOf(0xFF4C6B2F, 0xFFE9EDE2, 0xFFFFFFFF).map { androidx.compose.ui.graphics.Color(it) }
            ThemeMode.OLED -> listOf(0xFFB3D489, 0xFF000000, 0xFF12140F).map { androidx.compose.ui.graphics.Color(it) }
            else -> {
                val pair = PebblePalettes.forMode(mode)
                listOf(pair.dark.primary, pair.dark.background, pair.dark.surface)
            }
        }
    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
        for (color in colors) {
            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun FontRow(name: String, hint: String, choice: FontChoice, graph: PinitGraph) {
    PebbleNavRow(
        title = name,
        subtitle = hint,
        trailing = {
            if (graph.fontChoice == choice) {
                Icon(imageVector = PebblifyIcons.Check, contentDescription = "Selected", tint = pebble.accent)
            }
        },
        onClick = { graph.setFont(choice) },
    )
}

@Composable
private fun NavStyleRow(name: String, hint: String, style: NavStyle, graph: PinitGraph) {
    PebbleNavRow(
        title = name,
        subtitle = hint,
        trailing = {
            if (graph.navStyle == style) {
                Icon(imageVector = PebblifyIcons.Check, contentDescription = "Selected", tint = pebble.accent)
            }
        },
        onClick = { graph.chooseNavStyle(style) },
    )
}

@Composable
private fun NavLabelsRow(name: String, labels: NavLabels, graph: PinitGraph) {
    PebbleNavRow(
        title = name,
        trailing = {
            if (graph.navLabels == labels) {
                Icon(imageVector = PebblifyIcons.Check, contentDescription = "Selected", tint = pebble.accent)
            }
        },
        onClick = { graph.chooseNavLabels(labels) },
    )
}

/** One pin-view option: a check on the chosen one, a tap to choose it. */
@Composable
private fun PinViewRow(label: String, detail: String, style: PinViewStyle, graph: PinitGraph) {
    val on = graph.pinView == style
    PebbleNavRow(
        title = label,
        subtitle = detail,
        trailing = {
            if (on) {
                Icon(
                    imageVector = PebblifyIcons.Check,
                    contentDescription = "Chosen",
                    tint = pebble.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        onClick = { graph.choosePinView(style) },
    )
}

/** One animation speed: a check on the chosen one, a tap to set it. */
@Composable
private fun SpeedRow(speed: Float, graph: PinitGraph) {
    val on = graph.animSpeed == speed
    val label = if (speed % 1f == 0f) "${speed.toInt()}x" else "${speed.toString().trimEnd('0')}x"
    PebbleNavRow(
        title = label,
        subtitle =
            when {
                speed < 1f -> "Slower than the curves' own speed"
                speed == 1f -> "The curves' own speed"
                else -> "Faster than the curves' own speed"
            },
        trailing = {
            if (on) {
                Icon(
                    imageVector = PebblifyIcons.Check,
                    contentDescription = "Chosen",
                    tint = pebble.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        onClick = { graph.chooseAnimSpeed(speed) },
    )
}
