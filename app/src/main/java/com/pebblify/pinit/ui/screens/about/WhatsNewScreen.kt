package com.pebblify.pinit.ui.screens.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.BuildConfig
import com.pebblify.pinit.R
import com.pebblify.pinit.ui.pebble.PebbleCard
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble

/** One release's notes. */
data class ChangelogEntry(
    val version: String,
    val title: String,
    val points: List<String>,
)

/** Pinit's own changelog, newest first. */
val PINIT_CHANGELOG: List<ChangelogEntry> =
    listOf(
        ChangelogEntry(
            version = "1.1.0",
            title = "Create, Activity and the pin actions",
            points =
                listOf(
                    "Create tab: pin an image link onto one of your boards.",
                    "Activity tab: likes, comments, follows and repins.",
                    "Pin closeup: Like, Share, Download the image, Delete your own pin.",
                    "Profiles: Follow / Following, and a Pins | Boards split.",
                    "Boards: delete with a confirmation.",
                    "Search: recent searches kept on the device.",
                ),
        ),
        ChangelogEntry(
            version = "1.0.4",
            title = "PebbleTube's design system, all of it",
            points =
                listOf(
                    "OneGitSans font, PebblifyIcons, the full Pebble component set.",
                    "The nav slab is frosted glass over the feed.",
                    "Scroll-away header on Home, drag-to-scrub between tabs.",
                    "Shape motion on Material 3 Expressive.",
                ),
        ),
        ChangelogEntry(
            version = "1.0.3",
            title = "Pebble design",
            points =
                listOf(
                    "Every screen redrawn with Pebble's components.",
                    "Floating pill nav bar, chip card on Home, segmented search tabs, grouped settings.",
                ),
        ),
        ChangelogEntry(
            version = "1.0.2",
            title = "Clear of the status bar",
            points = listOf("Every page sits below the clock and above the gesture bar."),
        ),
        ChangelogEntry(
            version = "1.0.1",
            title = "Continue with this session",
            points =
                listOf(
                    "The login page has a Continue with this session button.",
                    "Every page load quietly tries the session too.",
                ),
        ),
        ChangelogEntry(
            version = "1.0.0",
            title = "First release",
            points =
                listOf(
                    "Cookie sign-in through Pinterest's own login page.",
                    "Home feed, search, pin closeup, boards, profiles.",
                ),
        ),
    )

/** What's new in this build, the way PebbleTube sets it: the mark, the version, then the notes. */
@Composable
fun WhatsNewScreen(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "What's new", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(pebble.soft),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.foundation.Image(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = "Pinit",
                            modifier = Modifier.size(64.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "What's new in Pinit",
                        style = PebbleType.sheetTitle,
                        color = pebble.ink,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        style = PebbleType.caption,
                        color = pebble.muted,
                    )
                }
            }
            items(PINIT_CHANGELOG, key = { it.version }) { entry ->
                PebbleCard {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PebblePill(
                                text = entry.version,
                                selected = entry.version == BuildConfig.VERSION_NAME,
                                onClick = {},
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                text = entry.title,
                                style = PebbleType.row,
                                color = pebble.ink,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        for (point in entry.points) {
                            Text(
                                text = "•  $point",
                                style = PebbleType.body,
                                color = pebble.muted,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
