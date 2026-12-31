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
import com.pebblify.pinit.ui.theme.ThemeChoice
import com.pebblify.pinit.ui.pebble.pebble

@Composable
fun SettingsScreen(
    graph: PinitGraph,
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    onOpenAbout: () -> Unit = {},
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
                ThemeChoice.entries.forEachIndexed { index, choice ->
                    if (index > 0) PebbleDivider(startInset = 18.dp)
                    PebbleNavRow(
                        title = themeLabel(choice),
                        subtitle = themeHint(choice),
                        trailing = {
                            if (graph.themeChoice == choice) {
                                Icon(
                                    imageVector = PebblifyIcons.Check,
                                    contentDescription = "Selected",
                                    tint = pebble.accent,
                                )
                            }
                        },
                        onClick = { graph.setTheme(choice) },
                    )
                }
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

private fun themeLabel(choice: ThemeChoice): String =
    when (choice) {
        ThemeChoice.SYSTEM -> "Follow system"
        ThemeChoice.LIGHT -> "Light"
        ThemeChoice.DARK -> "Dark"
        ThemeChoice.PITCH_BLACK -> "Pitch black"
    }

private fun themeHint(choice: ThemeChoice): String =
    when (choice) {
        ThemeChoice.SYSTEM -> "Pebble sage, at the device's light or dark setting"
        ThemeChoice.LIGHT -> "Pebble sage with white cards"
        ThemeChoice.DARK -> "Lifted charcoal sage"
        ThemeChoice.PITCH_BLACK -> "True black page for OLED screens"
    }
