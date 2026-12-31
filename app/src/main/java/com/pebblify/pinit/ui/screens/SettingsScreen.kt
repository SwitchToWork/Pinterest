package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.BuildConfig
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.components.PinitTopBar
import com.pebblify.pinit.ui.components.SectionTitle
import com.pebblify.pinit.ui.theme.PebbleType
import com.pebblify.pinit.ui.theme.ThemeChoice
import com.pebblify.pinit.ui.theme.pebble

@Composable
fun SettingsScreen(graph: PinitGraph, onBack: () -> Unit, onSignedOut: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(pebble.bg)) {
        PinitTopBar(title = "Settings", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            SectionTitle(text = "Appearance")
            for (choice in ThemeChoice.entries) {
                ThemeRow(
                    choice = choice,
                    selected = graph.themeChoice == choice,
                    onClick = { graph.setTheme(choice) },
                )
            }

            SectionTitle(text = "Account")
            Text(
                text = "@${graph.session.username}",
                style = PebbleType.row,
                color = pebble.ink,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            Button(
                onClick = {
                    graph.session.signOut()
                    graph.loggedIn = false
                    onSignedOut()
                },
            ) {
                Text(text = "Sign out", style = PebbleType.pill)
            }

            SectionTitle(text = "About")
            Text(
                text = "Pinit ${BuildConfig.VERSION_NAME}",
                style = PebbleType.row,
                color = pebble.ink,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text =
                    "An unofficial Pinterest client. It signs in with your own Pinterest session cookies and " +
                        "talks to Pinterest's own web API — no tracking, no ads. Not affiliated with Pinterest, Inc.",
                style = PebbleType.caption,
                color = pebble.muted,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ThemeRow(choice: ThemeChoice, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) pebble.soft else pebble.card)
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = themeLabel(choice), style = PebbleType.row, color = pebble.ink)
            Text(text = themeHint(choice), style = PebbleType.caption, color = pebble.muted)
        }
        if (selected) {
            Icon(imageVector = Icons.Rounded.Check, contentDescription = "Selected", tint = pebble.accent)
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
