package com.pebblify.pinit.ui.screens

import com.pebblify.pinit.ui.components.EmptyBox
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.components.PinCard
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleSegmented
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble

/**
 * The profile signed out: a local account, like PebbleTube's Default profile. It wears the Pins
 * saved on this device, the boards made here and the accounts followed here, so the tab is a
 * profile rather than a sign-in wall. Signing in is offered at the foot, never required.
 */
@Composable
fun LocalProfileScreen(
    graph: PinitGraph,
    onOpenPin: (String) -> Unit,
    onOpenBoard: (String) -> Unit,
    onOpenSaved: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignIn: () -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    var renaming by remember { mutableStateOf(false) }
    val pins = remember { graph.localSaves() }
    val boards = remember { graph.localBoards() }
    val following = remember { graph.localFollows() }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp + LocalNavClearance.current),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalItemSpacing = 10.dp,
    ) {
        item(span = StaggeredGridItemSpan.FullLine) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(72.dp).clip(CircleShape).background(pebble.soft),
                        contentAlignment = Alignment.Center,
                    ) {
                        // The avatar wears the first letter of the name, the way a profile does.
                        Text(
                            text = graph.localName.take(1).uppercase(),
                            style = PebbleType.title,
                            color = pebble.accentDeep,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = graph.localName, style = PebbleType.sheetTitle, color = pebble.ink)
                            Spacer(Modifier.width(6.dp))
                            PebbleRoundButton(
                                icon = PebblifyIcons.Edit,
                                description = "Rename this profile",
                                size = 32.dp,
                                iconSize = 16.dp,
                                onClick = { renaming = true },
                            )
                        }
                        Text(text = "@local · this device", style = PebbleType.caption, color = pebble.muted)
                    }
                    PebbleRoundButton(
                        icon = PebblifyIcons.Settings,
                        description = "Settings",
                        onClick = onOpenSettings,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Pins", pins.size.toString(), Modifier.weight(1f))
                    StatTile("Boards", boards.size.toString(), Modifier.weight(1f))
                    StatTile("Following", following.size.toString(), Modifier.weight(1f))
                }

                PebbleSegmented(
                    options = listOf("Pins", "Boards"),
                    selected = tab,
                    onSelect = { tab = it },
                )
            }
        }

        if (tab == 0) {
            if (pins.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    EmptyBox(
                        title = "No Pins saved yet",
                        message = "Tap Save on any Pin and it is kept on this device, with or without an account.",
                    )
                }
            } else {
                items(pins, key = { it.id }) { pin ->
                    PinCard(
                        pin = pin,
                        onClick = {
                            com.pebblify.pinit.ui.PinCache.put(pin)
                            onOpenPin(pin.id)
                        },
                    )
                }
            }
        } else {
            if (boards.isEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    EmptyBox(
                        title = "No boards yet",
                        message = "Make one from the Saved tab, then tap Save on a Pin to put it there.",
                    )
                }
            } else {
                items(boards, key = { it.id }) { board ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PebbleDim.panel))
                                .background(pebble.card)
                                .clickable { onOpenBoard(board.id) }
                                .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .width(64.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(PebbleDim.tile))
                                    .background(pebble.panel),
                        ) {
                            val cover = board.pins.firstOrNull()?.imageUrl
                            if (!cover.isNullOrBlank()) {
                                AsyncImage(
                                    model = cover,
                                    contentDescription = board.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = board.name,
                                style = PebbleType.row,
                                color = pebble.ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${board.pins.size} ${if (board.pins.size == 1) "pin" else "pins"}",
                                style = PebbleType.caption,
                                color = pebble.muted,
                            )
                        }
                    }
                }
            }
        }

        item(span = StaggeredGridItemSpan.FullLine) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(Modifier.height(6.dp))
                PebbleNavRow(
                    title = "All saved",
                    subtitle = "The Saved tab, with every board",
                    icon = PebblifyIcons.Bookmark,
                    chevron = true,
                    onClick = onOpenSaved,
                )
                PebbleActionButton(
                    text = "Sign in to Pinterest",
                    leading = PebblifyIcons.Person,
                    tonal = true,
                    onClick = onSignIn,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (renaming) {
        LocalNameDialog(
            current = graph.localName,
            onDismiss = { renaming = false },
            onSave = { name ->
                graph.renameLocalProfile(name)
                renaming = false
            },
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(PebbleDim.panel))
                .background(pebble.card)
                .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value, style = PebbleType.sheetTitle, color = pebble.ink)
        Text(text = label, style = PebbleType.caption, color = pebble.muted)
    }
}

/**
 * Activity signed out: what this device has done — the accounts followed here, the Pins saved
 * here and the Pins opened lately. Pinterest's own activity needs an account; this is the local
 * one, so the tab is never an empty wall.
 */
@Composable
fun LocalActivityScreen(
    graph: PinitGraph,
    onOpenPin: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSignIn: () -> Unit,
) {
    val follows = remember { graph.localFollows() }
    val saved = remember { graph.localSaves() }
    val viewed = remember { graph.recentPins() }
    // Built once per change rather than on every recomposition of the list.
    val followHandles = remember(follows) { follows.toList() }
    val recentViewed = remember(viewed) { viewed.take(12) }

    Column(modifier = Modifier.fillMaxSize()) {
        com.pebblify.pinit.ui.pebble.PebbleTopBar(
            title = "Activity",
            actions = {
                PebbleRoundButton(
                    icon = PebblifyIcons.Settings,
                    description = "Settings",
                    onClick = onOpenSettings,
                )
            },
        )
        if (follows.isEmpty() && saved.isEmpty() && viewed.isEmpty()) {
            EmptyBox(
                title = "Nothing here yet",
                message = "Follow people, save Pins and open a few — everything you do on this device is listed here.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                // The floating bar sits over this page, so the last row — the sign-in button —
                // keeps clear of it instead of ending up underneath the glass.
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp + LocalNavClearance.current),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (follows.isNotEmpty()) {
                    item {
                        Text(
                            text = "People you follow",
                            style = PebbleType.caption,
                            color = pebble.muted,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    items(followHandles, key = { it }) { handle ->
                        PebbleNavRow(
                            title = "@$handle",
                            subtitle = "Followed on this device",
                            icon = PebblifyIcons.Person,
                        )
                    }
                }
                if (saved.isNotEmpty()) {
                    item {
                        Text(
                            text = "Saved on this device",
                            style = PebbleType.caption,
                            color = pebble.muted,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                        )
                    }
                    items(saved, key = { "s-" + it.id }) { pin ->
                        PebbleNavRow(
                            title = pin.title.ifBlank { "Pin" },
                            subtitle = "You saved this",
                            icon = PebblifyIcons.Bookmark,
                            chevron = true,
                            onClick = { onOpenPin(pin.id) },
                        )
                    }
                }
                if (viewed.isNotEmpty()) {
                    item {
                        Text(
                            text = "Viewed lately",
                            style = PebbleType.caption,
                            color = pebble.muted,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                        )
                    }
                    items(recentViewed, key = { "v-" + it.id }) { pin ->
                        PebbleNavRow(
                            title = pin.title.ifBlank { "Pin" },
                            subtitle = "Opened on this device",
                            icon = PebblifyIcons.Clock,
                            chevron = true,
                            onClick = { onOpenPin(pin.id) },
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(8.dp))
                    PebbleActionButton(
                        text = "Sign in to Pinterest",
                        leading = PebblifyIcons.Person,
                        tonal = true,
                        onClick = onSignIn,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

/** The rename dialog: one field, a Save and a Cancel. */
@Composable
private fun LocalNameDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(current) }
    com.pebblify.pinit.ui.components.shared.PebbleAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Rename profile", style = PebbleType.sheetTitle, color = pebble.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CreateField(
                    label = "Name",
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "What should this profile be called?",
                    singleLine = true,
                )
                Text(
                    text = "This is the local profile: it lives on this device and is not a Pinterest account.",
                    style = PebbleType.caption,
                    color = pebble.muted,
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = { if (name.isNotBlank()) onSave(name) },
            ) { Text(text = "Save") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text(text = "Cancel") }
        },
    )
}
