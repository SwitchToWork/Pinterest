package com.pebblify.pinit.ui.screens

import com.pebblify.pinit.ui.pebble.PebblifyIcons

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.BuildConfig
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.pebble.PebbleDivider
import com.pebblify.pinit.ui.pebble.PebbleGroup
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.theme.ThemeMode
import com.pebblify.pinit.ui.pebble.pebble

@Composable
fun SettingsScreen(
    graph: PinitGraph,
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    onOpenAbout: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Settings", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            PebbleGroup(header = "Appearance") {
                PebbleNavRow(
                    title = "Theme",
                    subtitle = "${themeName(graph.themeMode)} · font · navigation",
                    icon = PebblifyIcons.Palette,
                    chevron = true,
                    onClick = onOpenAppearance,
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Navigation",
                    subtitle = "${graph.navStyle.name.lowercase().replaceFirstChar { it.uppercase() }} · ${graph.navLabels.name.lowercase().replaceFirstChar { it.uppercase() }} labels",
                    icon = PebblifyIcons.Grid,
                    chevron = true,
                    onClick = onOpenAppearance,
                )
            }
            Spacer(Modifier.height(14.dp))
            PebbleGroup(header = "Account") {
                PebbleNavRow(
                    title = "@${graph.session.username}",
                    subtitle = "Signed in on this device",
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Sign out",
                    icon = PebblifyIcons.Logout,
                    onClick = {
                        graph.session.signOut()
                        graph.loggedIn = false
                        onSignedOut()
                    },
                )
            }
            Spacer(Modifier.height(14.dp))
            PebbleGroup(header = "About") {
                PebbleNavRow(
                    title = "About Pinit",
                    subtitle = "Version ${BuildConfig.VERSION_NAME} · developer, support, Hall of Fame",
                    icon = PebblifyIcons.Info,
                    chevron = true,
                    onClick = onOpenAbout,
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Unofficial client",
                    subtitle =
                        "Signs in with your own Pinterest session cookies and talks to Pinterest's own web " +
                            "API. No tracking, no ads. Not affiliated with Pinterest, Inc.",
                )
            }
            Spacer(Modifier.height(32.dp))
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
