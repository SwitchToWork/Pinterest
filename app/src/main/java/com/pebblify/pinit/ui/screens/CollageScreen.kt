package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.navigationBarsPadding
import kotlinx.coroutines.CancellationException
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebbleSearchField
import com.pebblify.pinit.ui.pebble.PebbleSheetHeader
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Pinterest's Collage: up to four photos picked from the phone, laid out in a 2×2 grid, then
 * posted as one picture. The grid is composed on the phone into a single square image, uploaded
 * the same way a single photo is and saved as a pin.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollageScreen(graph: PinitGraph, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var slots by remember { mutableStateOf(listOf<Uri?>(null, null, null, null)) }
    var picking by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var boards by remember { mutableStateOf(listOf<Board>()) }
    var boardId by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var posting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showBoard by remember { mutableStateOf(false) }

    val pickPhoto =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                val next = slots.toMutableList()
                next[picking] = uri
                slots = next
            }
        }

    LaunchedEffect(Unit) {
        try {
            boards = graph.client.boards(graph.session.username)
            boardId = boards.firstOrNull()?.id.orEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your boards"
        }
        loading = false
    }

    val boardName = boards.firstOrNull { it.id == boardId }?.name
    val chosen = slots.filterNotNull()

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Collage", onBack = onBack)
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
                    style = PebbleType.body,
                    color = pebble.danger,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            // The 2x2 canvas, as Pinterest draws it.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in 0 until 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (col in 0 until 2) {
                            val index = row * 2 + col
                            val uri = slots[index]
                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(PebbleDim.tile))
                                        .background(pebble.panel)
                                        .clickable {
                                            picking = index
                                            pickPhoto.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (uri != null) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Collage photo ${index + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        imageVector = PebblifyIcons.Add,
                                        contentDescription = "Add a photo",
                                        tint = pebble.muted,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (chosen.isEmpty()) "Tap a square to pick a photo" else "${chosen.size} of 4 photos",
                style = PebbleType.caption,
                color = pebble.muted,
            )
            Spacer(Modifier.height(12.dp))
            PebbleSearchField(
                value = title,
                onValueChange = { title = it },
                placeholder = "Title (optional)",
            )
            Spacer(Modifier.height(10.dp))
            PebbleNavRow(
                title = "Pick a board",
                trailing = { Text(boardName ?: "Profile", style = PebbleType.body, color = pebble.muted) },
                chevron = true,
                onClick = { showBoard = true },
            )
            Spacer(Modifier.height(14.dp))
            PebbleActionButton(
                text = if (posting) "Posting…" else "Create collage",
                enabled = !posting && chosen.isNotEmpty() && boardId.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    posting = true
                    error = null
                    scope.launch {
                        try {
                            val bytes =
                                withContext(Dispatchers.IO) {
                                    val bitmap = composeCollage(context, slots)
                                    ByteArrayOutputStream()
                                        .also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                                        .toByteArray()
                                }
                            val (id, signature) = graph.client.uploadImage(bytes)
                            graph.client.createPinFromUpload(
                                uploadId = id,
                                imageSignature = signature,
                                title = title.trim(),
                                description = "",
                                link = null,
                                boardId = boardId,
                            )
                            Toast.makeText(context, "Collage pinned to ${boardName ?: "your board"}", Toast.LENGTH_SHORT).show()
                            slots = listOf(null, null, null, null)
                            title = ""
                        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                            error = e.message ?: "Could not post the collage"
                        }
                        posting = false
                    }
                },
            )
            Spacer(Modifier.height(24.dp + LocalNavClearance.current))
        }
    }

    if (showBoard) {
        ModalBottomSheet(
            onDismissRequest = { showBoard = false },
            containerColor = pebble.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = null,
        ) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp)) {
                PebbleSheetHeader(title = "Pick a board", onClose = { showBoard = false })
                if (loading) {
                    LoadingBox(modifier = Modifier.height(120.dp))
                } else if (boards.isEmpty()) {
                    Text(
                        text = "No boards yet. Create one from the plus button's Board option.",
                        style = PebbleType.body,
                        color = pebble.muted,
                        modifier = Modifier.padding(horizontal = PebbleDim.gutter, vertical = 8.dp),
                    )
                } else {
                    for (board in boards) {
                        PebbleNavRow(
                            title = board.name,
                            subtitle = "${board.pinCount} pins",
                            trailing = {
                                if (board.id == boardId) {
                                    Icon(PebblifyIcons.Check, null, tint = pebble.accent, modifier = Modifier.size(20.dp))
                                }
                            },
                            onClick = {
                                boardId = board.id
                                showBoard = false
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Lays the picked photos out in a 2×2 grid on one square bitmap. */
private fun composeCollage(context: Context, slots: List<Uri?>): Bitmap {
    val size = 1080
    val gap = 12
    val cell = (size - gap) / 2
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(android.graphics.Color.WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
    slots.forEachIndexed { index, uri ->
        if (uri == null) return@forEachIndexed
        val photo =
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull() ?: return@forEachIndexed
        // Centre-crop the photo into its square cell.
        val side = minOf(photo.width, photo.height)
        val src =
            Rect(
                (photo.width - side) / 2,
                (photo.height - side) / 2,
                (photo.width + side) / 2,
                (photo.height + side) / 2,
            )
        val left = (index % 2) * (cell + gap)
        val top = (index / 2) * (cell + gap)
        canvas.drawBitmap(photo, src, Rect(left, top, left + cell, top + cell), paint)
    }
    return out
}
