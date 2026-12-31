package com.pebblify.pinit.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleSearchField
import com.pebblify.pinit.ui.pebble.PebbleSectionLabel
import com.pebblify.pinit.ui.pebble.PebbleTopAppBar
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/**
 * The Create tab: a pin from an image link, saved straight onto one of the account's boards
 * (`PinResource/create`). It is the same "new pin" flow Pinterest's web pin builder uses.
 */
@Composable
fun CreatePinScreen(graph: PinitGraph) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var imageUrl by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var boards by remember { mutableStateOf(listOf<Board>()) }
    var boardId by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var posting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            boards = graph.client.boards(graph.session.username)
            boardId = boards.firstOrNull()?.id.orEmpty()
        } catch (e: Exception) {
            error = e.message ?: "Could not load your boards"
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopAppBar(title = "Create pin")
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    style = com.pebblify.pinit.ui.pebble.PebbleType.body,
                    color = pebble.danger,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            PebbleSearchField(
                value = imageUrl,
                onValueChange = { imageUrl = it },
                placeholder = "Image link (https://…)",
                leading = {
                    Icon(
                        imageVector = PebblifyIcons.Image,
                        contentDescription = null,
                        tint = pebble.muted,
                    )
                },
            )
            Spacer(Modifier.height(10.dp))
            PebbleSearchField(value = title, onValueChange = { title = it }, placeholder = "Title")
            Spacer(Modifier.height(10.dp))
            PebbleSearchField(
                value = description,
                onValueChange = { description = it },
                placeholder = "Description",
            )
            Spacer(Modifier.height(10.dp))
            PebbleSearchField(value = link, onValueChange = { link = it }, placeholder = "Destination link (optional)")

            PebbleSectionLabel(text = "Save to board", modifier = Modifier.padding(top = 16.dp))

            if (loading) {
                LoadingBox(modifier = Modifier.height(120.dp))
            } else if (boards.isEmpty()) {
                Text(
                    text = "No boards yet. Create one on the Saved tab first.",
                    style = com.pebblify.pinit.ui.pebble.PebbleType.body,
                    color = pebble.muted,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                for (board in boards) {
                    PebbleNavRow(
                        title = board.name,
                        subtitle = "${board.pinCount} pins",
                        trailing = {
                            if (board.id == boardId) {
                                Icon(
                                    imageVector = PebblifyIcons.Check,
                                    contentDescription = "Selected",
                                    tint = pebble.accent,
                                )
                            }
                        },
                        onClick = { boardId = board.id },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            PebbleActionButton(
                text = if (posting) "Pinning…" else "Pin it",
                enabled = !posting && imageUrl.isNotBlank() && boardId.isNotBlank(),
                onClick = {
                    posting = true
                    error = null
                    scope.launch {
                        try {
                            graph.client.createPin(
                                imageUrl = imageUrl.trim(),
                                title = title.trim(),
                                description = description.trim(),
                                link = link.trim().ifBlank { null },
                                boardId = boardId,
                            )
                            val name = boards.firstOrNull { it.id == boardId }?.name ?: "board"
                            Toast.makeText(context, "Pinned to $name", Toast.LENGTH_SHORT).show()
                            imageUrl = ""
                            title = ""
                            description = ""
                            link = ""
                        } catch (e: Exception) {
                            error = e.message ?: "Could not create the pin"
                        }
                        posting = false
                    }
                },
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
