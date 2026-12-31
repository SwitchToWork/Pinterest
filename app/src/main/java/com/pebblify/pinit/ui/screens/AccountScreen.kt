package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.UserSettings
import com.pebblify.pinit.ui.components.Avatar
import com.pebblify.pinit.ui.components.PebbleCard
import com.pebblify.pinit.ui.components.PebbleDivider
import com.pebblify.pinit.ui.components.PebbleGroup
import com.pebblify.pinit.ui.components.PebbleNavRow
import com.pebblify.pinit.ui.components.PebbleSectionLabel
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext

/** Pinterest's own settings pages, for what its web API has no call for. */
private const val WEB_SETTINGS = "https://www.pinterest.com/settings/"
private const val WEB_ACCOUNT = "https://www.pinterest.com/settings/account/"
private const val WEB_PRIVACY = "https://www.pinterest.com/settings/privacy/"
private const val WEB_NOTIFICATIONS = "https://www.pinterest.com/settings/notifications/"
private const val WEB_SECURITY = "https://www.pinterest.com/settings/security/"
private const val WEB_HELP = "https://help.pinterest.com/"
private const val WEB_TERMS = "https://policy.pinterest.com/en/terms-of-service"
private const val WEB_POLICY = "https://policy.pinterest.com/en/privacy-policy"
private const val WEB_REPORT = "https://help.pinterest.com/en/article/report-a-pin"

/**
 * Pinterest's "Your account" page: who is signed in, and every setting of the account — the
 * profile editor Pinit really has (name, username, about, location, website, hide from search)
 * first, then the rows Pinterest keeps on its own site, which open there.
 */
@Composable
fun AccountScreen(
    graph: PinitGraph,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenAbout: () -> Unit,
    onSignInAgain: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val open = { url: String -> runCatching { uriHandler.openUri(url) } }

    var settings by remember { mutableStateOf<UserSettings?>(null) }
    var confirmSignOut by remember { mutableStateOf(false) }

    LaunchedEffect(graph.loggedIn) {
        if (graph.loggedIn) {
            settings = runCatching { graph.client.userSettings() }.getOrNull()
        }
    }

    val username = settings?.username?.ifBlank { graph.session.username } ?: graph.session.username
    val name = settings?.fullName?.ifBlank { graph.session.fullName } ?: graph.session.fullName
    val avatar = graph.session.avatarUrl

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Your account", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            // The account card: picture, name, handle, and the two ways out of it.
            PebbleCard {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(url = avatar, name = name.ifBlank { username }, size = 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name.ifBlank { username.ifBlank { "Not signed in" } },
                                style = PebbleType.row,
                                color = pebble.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (username.isBlank()) "Signed out" else "@$username",
                                style = PebbleType.caption,
                                color = pebble.muted,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PebblePill(
                            text = "View profile",
                            icon = PebblifyIcons.Person,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenProfile,
                        )
                        PebblePill(
                            text = "Share profile",
                            icon = PebblifyIcons.Share,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                clipboard.setText(AnnotatedString("https://www.pinterest.com/$username/"))
                                Toast.makeText(context, "Profile link copied", Toast.LENGTH_SHORT).show()
                            },
                        )
                    }
                }
            }

            PebbleSectionLabel(text = "Settings", modifier = Modifier.padding(top = 16.dp))
            PebbleGroup {
                PebbleNavRow(
                    title = "Account management",
                    subtitle = "Name, username, about, location and website",
                    icon = PebblifyIcons.Edit,
                    chevron = true,
                    onClick = onOpenEditProfile,
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Profile visibility",
                    subtitle = "Hide your profile from search engines",
                    icon = PebblifyIcons.Search,
                    chevron = true,
                    onClick = onOpenEditProfile,
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Refine your recommendations",
                    subtitle = "What Pinterest shows you, on Pinterest",
                    icon = PebblifyIcons.Spark,
                    chevron = true,
                    onClick = { open(WEB_SETTINGS) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Claimed external accounts",
                    subtitle = "Link your website and other accounts",
                    icon = PebblifyIcons.Globe,
                    chevron = true,
                    onClick = { open(WEB_ACCOUNT) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Social permissions",
                    subtitle = "What Pinterest may read from other accounts",
                    icon = PebblifyIcons.Shield,
                    chevron = true,
                    onClick = { open(WEB_PRIVACY) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Content permissions",
                    subtitle = "Who may use what you post",
                    icon = PebblifyIcons.Lock,
                    chevron = true,
                    onClick = { open(WEB_PRIVACY) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Notifications",
                    subtitle = "Email and push notifications",
                    icon = PebblifyIcons.CircleNotifications,
                    chevron = true,
                    onClick = { open(WEB_NOTIFICATIONS) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Privacy and data",
                    subtitle = "Personalised ads, data and your downloads",
                    icon = PebblifyIcons.Shield,
                    chevron = true,
                    onClick = { open(WEB_PRIVACY) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Reports and violations centre",
                    subtitle = "Report a Pin, a board or a comment",
                    icon = PebblifyIcons.Alert,
                    chevron = true,
                    onClick = { open(WEB_REPORT) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Labs",
                    subtitle = "Pinterest's experiments, on Pinterest",
                    icon = PebblifyIcons.Spark,
                    chevron = true,
                    onClick = { open(WEB_SETTINGS) },
                )
            }

            PebbleSectionLabel(text = "Login", modifier = Modifier.padding(top = 16.dp))
            PebbleGroup {
                PebbleNavRow(
                    title = "Add account",
                    subtitle = "Sign in to another Pinterest account",
                    icon = PebblifyIcons.PersonAdd,
                    chevron = true,
                    onClick = onSignInAgain,
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Security",
                    subtitle = "Password, two-factor and sessions",
                    icon = PebblifyIcons.Lock,
                    chevron = true,
                    onClick = { open(WEB_SECURITY) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Log out",
                    subtitle = "Forget this Pinterest session on this device",
                    icon = PebblifyIcons.Logout,
                    chevron = false,
                    onClick = {
                        if (confirmSignOut) {
                            graph.session.signOut()
                            graph.loggedIn = false
                            graph.leaveGuest()
                            com.pebblify.pinit.ui.HomeFeedCache.clear()
                            onSignedOut()
                        } else {
                            confirmSignOut = true
                            scope.launch {
                                Toast
                                    .makeText(context, "Tap Log out again to confirm", Toast.LENGTH_SHORT)
                                    .show()
                            }
                        }
                    },
                )
            }

            PebbleSectionLabel(text = "Support", modifier = Modifier.padding(top = 16.dp))
            PebbleGroup {
                PebbleNavRow(
                    title = "Help Centre",
                    subtitle = "Answers from Pinterest",
                    icon = PebblifyIcons.ChatBubble,
                    chevron = true,
                    onClick = { open(WEB_HELP) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Terms of Service",
                    subtitle = "Pinterest's terms",
                    icon = PebblifyIcons.Info,
                    chevron = true,
                    onClick = { open(WEB_TERMS) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "Privacy Policy",
                    subtitle = "Pinterest's privacy policy",
                    icon = PebblifyIcons.Shield,
                    chevron = true,
                    onClick = { open(WEB_POLICY) },
                )
                PebbleDivider(startInset = 18.dp)
                PebbleNavRow(
                    title = "About",
                    subtitle = "Pinit, its version and its pages",
                    icon = PebblifyIcons.Info,
                    chevron = true,
                    onClick = onOpenAbout,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
