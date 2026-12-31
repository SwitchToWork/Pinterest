package com.pebblify.pinit.ui.screens

import com.pebblify.pinit.ui.PinViewStyle
import com.pebblify.pinit.ui.HomeFeedCache
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.BuildConfig
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.pebble.PebbleDivider
import com.pebblify.pinit.ui.pebble.PebbleGroup
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebbleSearchField
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import com.pebblify.pinit.ui.theme.ThemeMode

private data class SettingEntry(
    val group: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector? = null,
    val chevron: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Settings, laid out the way PebbleTube lays it out: a search field on top that filters every row,
 * then grouped cards of rows.
 */
@Composable
fun SettingsScreen(
    graph: PinitGraph,
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    onOpenAccount: () -> Unit = {},
    onOpenTaste: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onOpenAppIcon: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }

    val entries =
        listOf(
            SettingEntry(
                group = "Appearance",
                title = "Theme",
                subtitle = "${themeName(graph.themeMode)} · font · navigation",
                icon = PebblifyIcons.Palette,
                onClick = onOpenAppearance,
            ),
            SettingEntry(
                group = "Appearance",
                title = "Navigation",
                subtitle =
                    "${graph.navStyle.name.lowercase().replaceFirstChar { it.uppercase() }} · " +
                        "${graph.navLabels.name.lowercase().replaceFirstChar { it.uppercase() }} labels",
                icon = PebblifyIcons.Grid,
                onClick = onOpenAppearance,
            ),
            SettingEntry(
                group = "Appearance",
                title = "Creative mode",
                subtitle =
                    if (graph.pinView == PinViewStyle.CREATIVE) {
                        "On · pins as tilted sticky notes"
                    } else {
                        "Off · pins as cards"
                    },
                icon = PebblifyIcons.AutoAwesomeMosaic,
                onClick = {
                    graph.choosePinView(
                        if (graph.pinView == PinViewStyle.CREATIVE) PinViewStyle.NORMAL else PinViewStyle.CREATIVE,
                    )
                },
            ),
            SettingEntry(
                group = "Appearance",
                title = "App icon",
                subtitle = "BookmarkHeart in twelve styles",
                icon = PebblifyIcons.BookmarkHeart,
                onClick = onOpenAppIcon,
            ),
            SettingEntry(
                group = "Account",
                title = "@${graph.session.username}",
                subtitle = "Signed in on this device",
                chevron = false,
                onClick = {},
            ),
            SettingEntry(
                group = "Account",
                title = "Your taste",
                subtitle = "The persona and the shape your saves add up to",
                icon = PebblifyIcons.Spark,
                chevron = true,
                onClick = onOpenTaste,
            ),
            SettingEntry(
                group = "Account",
                title = "Your account",
                subtitle = "Profile, privacy, security and support",
                icon = PebblifyIcons.Person,
                chevron = true,
                onClick = onOpenAccount,
            ),
            if (graph.loggedIn) {
                SettingEntry(
                    group = "Account",
                    title = "Sign out",
                    subtitle = "Forget this Pinterest session on this device",
                    icon = PebblifyIcons.Logout,
                    chevron = false,
                    onClick = {
                        graph.session.signOut()
                        graph.loggedIn = false
                        graph.leaveGuest()
                        // The next account starts on its own feed, not this one.
                        HomeFeedCache.clear()
                        onSignedOut()
                    },
                )
            } else {
                SettingEntry(
                    group = "Account",
                    title = "Sign in",
                    subtitle = "Sign in to Pinterest to save Pins, follow people and comment",
                    icon = PebblifyIcons.Login,
                    chevron = false,
                    onClick = onSignedOut,
                )
            },
            SettingEntry(
                group = "About",
                title = "About Pinit",
                subtitle = "Version ${BuildConfig.VERSION_NAME} · developer, support, Hall of Fame",
                icon = PebblifyIcons.Info,
                onClick = onOpenAbout,
            ),
            SettingEntry(
                group = "About",
                title = "Diagnostics",
                subtitle = "Test every endpoint against your account",
                icon = PebblifyIcons.Alert,
                onClick = onOpenDiagnostics,
            ),
            SettingEntry(
                group = "About",
                title = "Unofficial client",
                subtitle =
                    "Signs in with your own Pinterest session cookies and talks to Pinterest's own web " +
                        "API. No tracking, no ads. Not affiliated with Pinterest, Inc.",
                chevron = false,
                onClick = {},
            ),
        )

    val visible =
        if (query.isBlank()) {
            entries
        } else {
            entries.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.subtitle.contains(query, ignoreCase = true) ||
                    it.group.contains(query, ignoreCase = true)
            }
        }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Settings", onBack = onBack)
        PebbleSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search settings",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (visible.isEmpty()) {
                PebbleNavRow(
                    title = "Nothing matches \"$query\"",
                    subtitle = "Try a shorter word — theme, font, navigation, diagnostics, sign out",
                )
            }
            for (group in visible.map { it.group }.distinct()) {
                val rows = visible.filter { it.group == group }
                PebbleGroup(header = group) {
                    rows.forEachIndexed { index, entry ->
                        if (index > 0) PebbleDivider(startInset = 18.dp)
                        PebbleNavRow(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            icon = entry.icon,
                            chevron = entry.chevron,
                            onClick = entry.onClick,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

private fun themeName(mode: ThemeMode): String =
    when (mode) {
        ThemeMode.SYSTEM -> "Follow system"
        ThemeMode.SAGE -> "Pebble sage"
        ThemeMode.LIGHT -> "Pure light"
        ThemeMode.OLED -> "True black"
        ThemeMode.DARK -> "Flow default"
        else -> mode.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
