package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.navigationBarsPadding
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.text.style.TextOverflow
import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleSearchField
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/**
 * Pinterest's "Start creating now" sheet: the three things its plus button offers — a Pin, a
 * Collage and a Board.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSheet(
    onDismiss: () -> Unit,
    onPin: () -> Unit,
    onCollage: () -> Unit,
    onBoard: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = pebble.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        // The sheet draws in its own window, so the app root's safe-area padding does not reach
        // it: the gesture bar's height is added here, or the labels sit under it.
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PebbleRoundButton(
                    icon = PebblifyIcons.Close,
                    description = "Close",
                    size = 40.dp,
                    iconSize = 18.dp,
                    onClick = onDismiss,
                )
                Text(
                    text = "Start creating now",
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    style = PebbleType.sheetTitle,
                    color = pebble.ink,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.size(40.dp))
            }
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                CreateOption("Pin", PebblifyIcons.Pin, onPin)
                CreateOption("Collage", PebblifyIcons.AutoAwesomeMosaic, onCollage)
                CreateOption("Board", PebblifyIcons.Grid, onBoard)
            }
        }
    }
}

@Composable
private fun CreateOption(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier =
                Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(PebbleDim.card))
                    .background(pebble.panel)
                    .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = pebble.ink,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(text = label, style = PebbleType.row, color = pebble.ink)
    }
}

/** Pinterest's Create board: a name, a description and the secret switch. */
@Composable
fun CreateBoardScreen(graph: PinitGraph, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf(false) }
    var posting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Create board", onBack = onBack)
        Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    style = PebbleType.body,
                    color = pebble.danger,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            PebbleSearchField(
                value = name,
                onValueChange = { name = it },
                placeholder = "Name (required)",
            )
            Spacer(Modifier.height(10.dp))
            PebbleSearchField(
                value = description,
                onValueChange = { description = it },
                placeholder = "Description (optional)",
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Keep this board secret", style = PebbleType.row, color = pebble.ink)
                    Text(
                        text = "Only you and people you invite can see it",
                        style = PebbleType.caption,
                        color = pebble.muted,
                    )
                }
                com.pebblify.pinit.ui.pebble.PebbleSwitch(checked = secret, onCheckedChange = { secret = it })
            }
            Spacer(Modifier.height(18.dp))
            PebbleActionButton(
                text = if (posting) "Creating…" else "Create",
                enabled = !posting && name.isNotBlank(),
                onClick = {
                    posting = true
                    error = null
                    scope.launch {
                        try {
                            graph.client.createBoard(name.trim(), description.trim(), secret)
                            Toast.makeText(context, "Board created", Toast.LENGTH_SHORT).show()
                            onBack()
                        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                            error = e.message ?: "Could not create the board"
                        }
                        posting = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
