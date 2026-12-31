package com.pebblify.pinit.ui.screens.about

import androidx.compose.ui.graphics.Color
import com.pebblify.pinit.ui.AppIcons
import com.pebblify.pinit.platform.AppIconController
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.BuildConfig
import com.pebblify.pinit.R
import com.pebblify.pinit.ui.pebble.PebbleCard
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleDivider
import com.pebblify.pinit.ui.pebble.PebbleGroup
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.pebble.PebbleSectionLabel
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble

/** Where Pinit's source and issues live. */
const val PINIT_GITHUB = "https://github.com/SwitchToWork/Pinterest"

/**
 * The About page, built the way PebbleTube's is: the app mark and version at the top, the
 * developer's own words, the support channel, then the rows that open every other page.
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    onOpenHallOfFame: () -> Unit,
    onOpenFeatureRequests: () -> Unit,
    onOpenUpdate: () -> Unit,
    onOpenDiagnostics: () -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val hall = remember { HallOfFame(context.applicationContext) }
    var adminSignIn by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    val channel by produceState<TelegramChannel?>(initialValue = TelegramChannelCache[TELEGRAM_CHANNEL]) {
        val fresh = fetchTelegramChannel(TELEGRAM_CHANNEL)
        if (fresh != null) TelegramChannelCache.put(TELEGRAM_CHANNEL, fresh)
        value = fresh ?: TelegramChannelCache[TELEGRAM_CHANNEL]
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "About", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            // The mark and the version, centred, the way PebbleTube opens its About page.
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The icon the phone is actually wearing: the style chosen in Settings -> App icon.
                val iconController = remember { AppIconController(context) }
                val chosen =
                    remember(iconController.activeSuffix()) {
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
                        tint = if (chosen.darkGlyph) Color(0xFF1D2A17) else Color.White,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(text = "Pinit", style = PebbleType.sheetTitle, color = pebble.ink)
                Text(
                    text = "Version ${BuildConfig.VERSION_NAME}",
                    style = PebbleType.caption,
                    color = pebble.muted,
                    modifier = Modifier.clickable {
                        // Seven taps open the Hall of Fame editor, the way PebbleTube's does; before
                        // that the line says how many are left.
                        val answer = hall.versionTap()
                        if (answer == "login") adminSignIn = true else if (answer != null) toast = answer
                    },
                )
            }

            // Support: the channel card carries Telegram's own picture, name and member count.
            TelegramChannelCard(handle = TELEGRAM_CHANNEL, onJoin = { uriHandler.openUri(TELEGRAM_CHANNEL_URL) })
            Spacer(Modifier.height(8.dp))
            Spacer(Modifier.height(8.dp))
            // The group wears the same card as the channel: its own picture, its own member count
            // and the "N online" line Telegram's preview carries.
            TelegramChannelCard(handle = TELEGRAM_GROUP, onJoin = { uriHandler.openUri(TELEGRAM_GROUP_URL) })

            PebbleSectionLabel(text = "About the app", modifier = Modifier.padding(top = 14.dp))
            PebbleCard {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                    Text(
                        text =
                            "A Pinterest client for Android, free and open source. No ads, no tracking, and " +
                                "nothing sent anywhere you did not ask for. It signs in with your own Pinterest " +
                                "session cookies and talks to Pinterest's own web API.",
                        style = PebbleType.body,
                        color = pebble.muted,
                    )
                }
            }

            PebbleSectionLabel(text = "About the developer", modifier = Modifier.padding(top = 14.dp))
            PebbleCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(pebble.soft),
                        contentAlignment = Alignment.Center,
                    ) {
                        // The creator's own portrait, the same one PebbleTube's About page carries.
                        androidx.compose.foundation.Image(
                            painter = painterResource(R.drawable.dev_avatar),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(48.dp).clip(CircleShape),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Creator", style = PebbleType.caption, color = pebble.muted)
                        Text(text = "BonkerUnkil (Bonki)", style = PebbleType.row, color = pebble.ink)
                        Text(
                            text = "Age 20 · Prompt Engineering · Android Debugging · UI/UX Designer",
                            style = PebbleType.body,
                            color = pebble.muted,
                        )
                    }
                }
            }

            if (toast != null) {
                Text(
                    text = toast.orEmpty(),
                    style = PebbleType.caption,
                    color = pebble.accentDeep,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }

            PebbleSectionLabel(text = "Pages", modifier = Modifier.padding(top = 14.dp))
            PebbleGroup {
                PebbleNavRow(
                    title = "What's new",
                    subtitle = "Everything added in ${BuildConfig.VERSION_NAME}",
                    icon = PebblifyIcons.Spark,
                    chevron = true,
                    onClick = onOpenWhatsNew,
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Hall of Fame",
                    subtitle = "The people who helped build Pinit",
                    icon = PebblifyIcons.Star,
                    chevron = true,
                    onClick = onOpenHallOfFame,
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Feature requests",
                    subtitle = "Requests readers sent in — and who asked for them",
                    icon = PebblifyIcons.AddComment,
                    chevron = true,
                    onClick = onOpenFeatureRequests,
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Diagnostics",
                    subtitle = "Test every endpoint against your account",
                    icon = PebblifyIcons.Info,
                    chevron = true,
                    onClick = onOpenDiagnostics,
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Check for updates",
                    subtitle = "See if a newer build is out",
                    icon = PebblifyIcons.Refresh,
                    chevron = true,
                    onClick = onOpenUpdate,
                )
            }

            PebbleSectionLabel(text = "Links", modifier = Modifier.padding(top = 14.dp))
            PebbleGroup {
                PebbleNavRow(
                    title = "Source code",
                    subtitle = "github.com/SwitchToWork/Pinterest",
                    icon = PebblifyIcons.Code,
                    chevron = true,
                    onClick = { uriHandler.openUri(PINIT_GITHUB) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "License",
                    subtitle = "GNU GPL v3",
                    icon = PebblifyIcons.Info,
                    chevron = true,
                    onClick = { uriHandler.openUri("$PINIT_GITHUB/blob/main/LICENSE") },
                )
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                PebblePill(
                    text = "Not affiliated with Pinterest, Inc.",
                    onClick = {},
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (adminSignIn) {
        SignInDialog(
            onDismiss = { adminSignIn = false },
            onSignIn = { user, pass -> if (hall.signIn(user, pass)) adminSignIn = false },
        )
    }
}

/** The support channel card: its own picture, name and member count, and a way in. */
@Composable
internal fun TelegramChannelCard(
    handle: String = TELEGRAM_CHANNEL,
    onJoin: () -> Unit,
) {
    val channel by produceState<TelegramChannel?>(initialValue = TelegramChannelCache[handle]) {
        val fresh = fetchTelegramChannel(handle)
        if (fresh != null) TelegramChannelCache.put(handle, fresh)
        value = fresh ?: TelegramChannelCache[handle]
    }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pebble.card)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier.size(52.dp).clip(CircleShape).background(pebble.soft),
            contentAlignment = Alignment.Center,
        ) {
            val photo = channel?.photoUrl
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(CircleShape),
                )
            } else {
                Icon(
                    imageVector = PebblifyIcons.ChatBubble,
                    contentDescription = null,
                    tint = pebble.accentDeep,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = channel?.title ?: "Telegram channel",
                style = PebbleType.row,
                color = pebble.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = channel?.members ?: "@$handle",
                style = PebbleType.caption,
                color = pebble.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PebblePill(text = "Join", selected = true, onClick = onJoin)
    }
}

/** The last channel read, so a card that scrolls back into view draws at once. */
internal object TelegramChannelCache {
    /** One entry per handle: the channel and the support group keep their own picture and count. */
    private val byHandle = mutableMapOf<String, TelegramChannel>()

    operator fun get(handle: String): TelegramChannel? = byHandle[handle]

    fun put(handle: String, channel: TelegramChannel) {
        byHandle[handle] = channel
    }
}
