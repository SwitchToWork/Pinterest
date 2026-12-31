package com.pebblify.pinit.ui.screens.about

import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.ui.pebble.PebbleCard
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleSectionLabel
import com.pebblify.pinit.ui.pebble.PebbleSheetHeader
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import java.io.File
import org.json.JSONObject

/**
 * Hall of Fame: the people who helped build Pinit — the same page and the same shared list
 * PebbleTube reads (`HallOfFame`), with each member's picture and handles from their public
 * GitHub and Telegram pages.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HallOfFameScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val hof = remember { HallOfFame(context) }
    var selected by remember { mutableStateOf<JSONObject?>(null) }

    LaunchedEffect(Unit) { hof.refresh() }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(
            title = "Hall of Fame",
            onBack = onBack,
            actions = {
                PebbleRoundButton(
                    icon = PebblifyIcons.Refresh,
                    description = "Refresh profiles",
                    onClick = { hof.refresh(force = true) },
                )
            },
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text =
                        "The people who helped build Pinit. Names and pictures are read from their public " +
                            "GitHub and Telegram pages, and kept on this device so they show offline.",
                    style = PebbleType.body,
                    color = pebble.muted,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                )
            }
            items(hof.members, key = { hof.key(it) }) { member ->
                MemberCard(member = member, hof = hof, onClick = { selected = member })
            }
            item {
                if (hof.syncing) {
                    Text(
                        text = "Refreshing profiles…",
                        style = PebbleType.caption,
                        color = pebble.muted,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    val member = selected
    if (member != null) {
        PersonSheet(member = member, hof = hof, onDismiss = { selected = null })
    }
}

@Composable
private fun MemberCard(member: JSONObject, hof: HallOfFame, onClick: () -> Unit) {
    PebbleCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MemberPhoto(member = member, size = 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = hof.label(member), style = PebbleType.row, color = pebble.ink)
                val handle = hof.handle(member)
                if (handle.isNotBlank()) {
                    Text(text = "@$handle", style = PebbleType.caption, color = pebble.muted)
                }
                val helped = hof.contribution(member)
                if (helped.isNotBlank()) {
                    Text(
                        text = helped,
                        style = PebbleType.body,
                        color = pebble.muted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberPhoto(member: JSONObject, size: Dp) {
    val local = member.optString("picLocal")
    val remote = member.optString("ghAvatar").ifEmpty { member.optString("tgAvatar") }
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(pebble.soft),
        contentAlignment = Alignment.Center,
    ) {
        when {
            local.isNotEmpty() -> {
                AsyncImage(
                    model = File(local),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size).clip(CircleShape),
                )
            }
            remote.isNotEmpty() -> {
                AsyncImage(
                    model = remote,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(size).clip(CircleShape),
                )
            }
            else -> {
                Icon(
                    imageVector = PebblifyIcons.Person,
                    contentDescription = null,
                    tint = pebble.accentDeep,
                    modifier = Modifier.size(size * 0.5f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonSheet(member: JSONObject, hof: HallOfFame, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val github = hof.clean(member.optString("login"))
    val telegram = hof.clean(member.optString("telegram"))
    val bio = hof.about(member)
    val helped = hof.contribution(member)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = pebble.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            PebbleSheetHeader(
                title = hof.label(member),
                subtitle = listOf(github, telegram).filter { it.isNotBlank() }.joinToString(" · ") { "@$it" },
                onClose = onDismiss,
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MemberPhoto(member = member, size = 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = hof.label(member), style = PebbleType.sheetTitle, color = pebble.ink)
                        if (github.isNotBlank()) {
                            Text(text = "@$github on GitHub", style = PebbleType.caption, color = pebble.muted)
                        }
                    }
                }
                if (bio.isNotBlank()) {
                    PebbleSectionLabel(text = "About", modifier = Modifier.padding(top = 14.dp))
                    PebbleCard {
                        Text(
                            text = bio,
                            style = PebbleType.body,
                            color = pebble.muted,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        )
                    }
                }
                if (helped.isNotBlank()) {
                    PebbleSectionLabel(text = "Contribution", modifier = Modifier.padding(top = 14.dp))
                    PebbleCard {
                        Text(
                            text = "•  $helped",
                            style = PebbleType.body,
                            color = pebble.muted,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (telegram.isNotBlank()) {
                        PebblePill(
                            text = "Telegram",
                            onClick = { uriHandler.openUri("https://t.me/$telegram") },
                        )
                    }
                    if (github.isNotBlank()) {
                        PebblePill(
                            text = "GitHub",
                            onClick = { uriHandler.openUri("https://github.com/$github") },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                PebbleActionButton(text = "Close", onClick = onDismiss)
            }
        }
    }
}
