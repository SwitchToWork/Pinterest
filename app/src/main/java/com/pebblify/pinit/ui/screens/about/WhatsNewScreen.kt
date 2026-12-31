package com.pebblify.pinit.ui.screens.about

import androidx.compose.runtime.remember
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.PebbleSwitch
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.PinViewStyle
import com.pebblify.pinit.ui.NavLabels
import com.pebblify.pinit.ui.AppIcons
import com.pebblify.pinit.platform.AppIconController
import com.pebblify.pinit.PinitGraph
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.width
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

/**
 * What changed in this build, with the controls that turn a change on — PebbleTube's own What's
 * new page: the mark and the headline, big cards, the real switches from the real settings, the
 * release notes under them, and one big Done at the foot.
 */
@Composable
fun WhatsNewScreen(
    graph: PinitGraph,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit = {},
    onOpenHallOfFame: () -> Unit = {},
    onOpenFeatureRequests: () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val iconController = remember { AppIconController(context) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // The mark and the headline, centred, the way PebbleTube opens the page.
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val chosen =
                        remember {
                            AppIcons.ALL.firstOrNull { it.suffix == iconController.activeSuffix() } ?: AppIcons.ALL.first()
                        }
                    Box(
                        modifier =
                            Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(colorResource(chosen.colorRes)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = PebblifyIcons.BookmarkHeart,
                            contentDescription = "Pinit",
                            tint = Color.White,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "What's new in Pinit ${BuildConfig.VERSION_NAME}",
                        style = PebbleType.sheetTitle,
                        color = pebble.ink,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Everything that arrived in this build, with the switch that turns it on.",
                        style = PebbleType.body,
                        color = pebble.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // The channel this release points at, with its own photo and member count.
            item {
                TelegramChannelCard(handle = TELEGRAM_CHANNEL, onJoin = { uriHandler.openUri(TELEGRAM_CHANNEL_URL) })
            }

            item {
                WhatsNewOpenCard(
                    title = "Your account",
                    body = "Profile photo, name, username, email and the rest of Pinterest's account settings.",
                    button = "Open",
                    onClick = onOpenAccount,
                )
            }

            item {
                WhatsNewOpenCard(
                    title = "Hall of Fame",
                    body = "The people who helped build Pinit — and the editor behind seven taps on the version line.",
                    button = "Open",
                    onClick = onOpenHallOfFame,
                )
            }

            item {
                WhatsNewOpenCard(
                    title = "Feature requests",
                    body = "Requests readers sent in, and who asked for them.",
                    button = "Open requests",
                    onClick = onOpenFeatureRequests,
                )
            }

            // The real switches: creative view, and labels on the navigation bar.
            item {
                WhatsNewSwitchRow(
                    title = "Creative view",
                    body = "Pins as tilted sticky notes on their own colour, everywhere in the app.",
                    checked = graph.pinView == PinViewStyle.CREATIVE,
                    onCheckedChange = {
                        graph.choosePinView(if (it) PinViewStyle.CREATIVE else PinViewStyle.NORMAL)
                    },
                )
            }

            item {
                WhatsNewSwitchRow(
                    title = "Navigation labels",
                    body = "Show each tab's name under its icon.",
                    checked = graph.navLabels != NavLabels.NEVER,
                    onCheckedChange = { graph.chooseNavLabels(if (it) NavLabels.ALWAYS else NavLabels.NEVER) },
                )
            }

            // The release notes under the switches.
            items(PINIT_CHANGELOG, key = { it.version }) { entry ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PebbleDim.card))
                            .background(pebble.card)
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PebblePill(
                            text = entry.version,
                            selected = entry.version == BuildConfig.VERSION_NAME,
                            onClick = {},
                        )
                        Spacer(Modifier.width(10.dp))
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
            item { Spacer(Modifier.height(8.dp)) }
        }

        // One big action, full width, like PebbleTube's own page ends.
        PebbleActionButton(
            text = "Done",
            leading = PebblifyIcons.Check,
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        )
    }
}

/** A new thing and its real switch, sized like PebbleTube's setup card. */
@Composable
private fun WhatsNewSwitchRow(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pebble.card)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = title, style = PebbleType.row, color = pebble.ink)
            Text(text = body, style = PebbleType.body, color = pebble.muted)
        }
        PebbleSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** A card that says what a page holds and opens it. */
@Composable
private fun WhatsNewOpenCard(
    title: String,
    body: String,
    button: String,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pebble.card)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = title, style = PebbleType.row, color = pebble.ink)
        Text(text = body, style = PebbleType.body, color = pebble.muted)
        PebbleActionButton(text = button, onClick = onClick, modifier = Modifier.fillMaxWidth())
    }
}
