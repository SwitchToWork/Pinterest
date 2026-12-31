package com.pebblify.pinit.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.data.Comment
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.ui.components.Avatar
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.PinCard
import com.pebblify.pinit.ui.components.PinitTopBar
import com.pebblify.pinit.ui.components.SectionTitle
import com.pebblify.pinit.ui.theme.PebbleType
import com.pebblify.pinit.ui.theme.pebble
import kotlinx.coroutines.launch

/** The pin closeup: the picture, who pinned it, comments, save, and more like this. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinDetailScreen(
    graph: PinitGraph,
    pinId: String,
    onBack: () -> Unit,
    onOpenPin: (String) -> Unit,
    onOpenUser: (String) -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    var pin by remember { mutableStateOf<Pin?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableStateOf(0) }
    var comments by remember { mutableStateOf(listOf<Comment>()) }
    var related by remember { mutableStateOf(listOf<Pin>()) }
    var commentText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var showSave by remember { mutableStateOf(false) }

    LaunchedEffect(pinId, reload) {
        loading = true
        error = null
        try {
            val loaded = graph.client.pin(pinId)
            pin = loaded
            loading = false
            val aggregated = loaded.aggregatedPinId
            if (aggregated != null) {
                comments = runCatching { graph.client.comments(aggregated) }.getOrDefault(emptyList())
            }
            related = runCatching { graph.client.related(pinId).items }.getOrDefault(emptyList())
        } catch (e: Exception) {
            error = e.message ?: "Could not load this pin"
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(pebble.bg)) {
        PinitTopBar(title = "Pin", onBack = onBack)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val loaded = pin
            when {
                loaded == null && error != null -> ErrorBox(error.orEmpty(), { reload += 1 })
                loaded == null -> LoadingBox()
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(loaded.ratio)
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(Color(loaded.color ?: PIN_PLACEHOLDER)),
                                ) {
                                    AsyncImage(
                                        model = loaded.originalUrl,
                                        contentDescription = loaded.title.ifBlank { "Pin" },
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (loaded.title.isNotBlank()) {
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = loaded.title,
                                        style = PebbleType.sheetTitle,
                                        color = pebble.ink,
                                    )
                                }
                                if (loaded.description.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = loaded.description,
                                        style = PebbleType.body,
                                        color = pebble.muted,
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(url = loaded.pinnerAvatar, name = loaded.pinnerName.ifBlank { loaded.pinnerUsername })
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f).clickable {
                                        if (loaded.pinnerUsername.isNotBlank()) onOpenUser(loaded.pinnerUsername)
                                    }) {
                                        Text(
                                            text = loaded.pinnerName.ifBlank { loaded.pinnerUsername },
                                            style = PebbleType.row,
                                            color = pebble.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${loaded.saves} saves",
                                            style = PebbleType.caption,
                                            color = pebble.muted,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Button(onClick = { showSave = true }) {
                                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(text = "Save", style = PebbleType.pill)
                                    }
                                    if (!loaded.link.isNullOrBlank()) {
                                        Spacer(Modifier.width(10.dp))
                                        OutlinedButton(onClick = { uriHandler.openUri(loaded.link) }) {
                                            Icon(imageVector = Icons.Rounded.OpenInNew, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(text = "Visit link", style = PebbleType.pill)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        item { SectionTitle(text = "Comments (${comments.size})", modifier = Modifier.padding(horizontal = 16.dp)) }

                        if (comments.isEmpty()) {
                            item {
                                Text(
                                    text = "No comments yet.",
                                    style = PebbleType.body,
                                    color = pebble.muted,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                                )
                            }
                        } else {
                            items(comments, key = { it.id }) { comment -> CommentRow(comment) }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = commentText,
                                    onValueChange = { commentText = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = { Text(text = "Add a comment", style = PebbleType.body) },
                                    shape = RoundedCornerShape(22.dp),
                                )
                                IconButton(
                                    onClick = {
                                        val aggregated = loaded.aggregatedPinId
                                        val text = commentText.trim()
                                        if (text.isNotEmpty() && aggregated != null && !sending) {
                                            sending = true
                                            scope.launch {
                                                try {
                                                    graph.client.addComment(loaded.id, aggregated, text)
                                                    commentText = ""
                                                    comments = runCatching { graph.client.comments(aggregated) }.getOrDefault(comments)
                                                } catch (e: Exception) {
                                                    Toast
                                                        .makeText(context, e.message ?: "Could not post the comment", Toast.LENGTH_SHORT)
                                                        .show()
                                                }
                                                sending = false
                                            }
                                        }
                                    },
                                ) {
                                    Icon(imageVector = Icons.Rounded.Send, contentDescription = "Send")
                                }
                            }
                        }

                        if (related.isNotEmpty()) {
                            item { SectionTitle(text = "More like this", modifier = Modifier.padding(horizontal = 16.dp)) }
                            items(related.chunked(2)) { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    for (item in row) {
                                        PinCard(
                                            pin = item,
                                            onClick = { onOpenPin(item.id) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (row.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }

    if (showSave) {
        SaveSheet(
            graph = graph,
            pin = pin,
            onDismiss = { showSave = false },
            onSaved = { name ->
                showSave = false
                Toast.makeText(context, "Saved to $name", Toast.LENGTH_SHORT).show()
            },
        )
    }
}

@Composable
private fun CommentRow(comment: Comment) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Avatar(url = comment.avatar, name = comment.fullName.ifBlank { comment.username }, size = 32.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = comment.fullName.ifBlank { comment.username },
                style = PebbleType.label,
                color = pebble.ink,
            )
            Text(text = comment.text, style = PebbleType.body, color = pebble.ink)
        }
    }
}

/** The board picker: every board of the signed-in account, plus Quick saves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaveSheet(
    graph: PinitGraph,
    pin: Pin?,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var boards by remember { mutableStateOf(listOf<Board>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            boards = graph.client.boards(graph.session.username)
        } catch (e: Exception) {
            error = e.message ?: "Could not load your boards"
        }
        loading = false
    }

    fun save(board: Board?) {
        val target = pin ?: return
        scope.launch {
            try {
                graph.client.savePin(target.id, board?.id)
                onSaved(board?.name ?: "Quick saves")
            } catch (e: Exception) {
                error = e.message ?: "Could not save this pin"
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = pebble.card) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text(
                text = "Save to a board",
                style = PebbleType.sheetTitle,
                color = pebble.ink,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            if (error != null) {
                Text(text = error.orEmpty(), style = PebbleType.body, color = pebble.danger)
            }
            if (loading) {
                LoadingBox(modifier = Modifier.height(120.dp))
            } else {
                LazyColumn {
                    item {
                        Text(
                            text = "Quick saves",
                            style = PebbleType.row,
                            color = pebble.ink,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { save(null) }
                                    .padding(vertical = 12.dp),
                        )
                    }
                    items(boards, key = { it.id }) { board ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { save(board) }
                                    .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .width(44.dp)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pebble.panel),
                            ) {
                                if (!board.coverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = board.coverUrl,
                                        contentDescription = board.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = board.name,
                                    style = PebbleType.row,
                                    color = pebble.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${board.pinCount} pins",
                                    style = PebbleType.caption,
                                    color = pebble.muted,
                                )
                            }
                        }
                    }
                }
            }
            if (error != null && boards.isEmpty()) {
                EmptyBox(title = "No boards", message = "Create a board on Pinterest and it shows up here.")
            }
        }
    }
}

private const val PIN_PLACEHOLDER = 0xFFE2E7D8
