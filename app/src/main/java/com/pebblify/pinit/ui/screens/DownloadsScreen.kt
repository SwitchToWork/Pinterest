package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.lazy.staggeredgrid.items
import com.pebblify.pinit.ui.components.CreativePinCard
import com.pebblify.pinit.ui.PinViewStyle
import com.pebblify.pinit.PinitGraph
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.data.DownloadStore
import com.pebblify.pinit.data.SavedMedia
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Pins saved to the phone: photos in Pictures/Pinit, videos in Movies/Pinit. */
@Composable
fun DownloadsScreen(onBack: () -> Unit, graph: PinitGraph? = null) {
    val context = LocalContext.current
    var items by remember { mutableStateOf(DownloadStore.list(context)) }
    val creative = graph?.pinView == PinViewStyle.CREATIVE

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Downloads", onBack = onBack)
        if (items.isEmpty()) {
            EmptyBox(
                title = "Nothing downloaded yet",
                message = "Tap the download button on a pin and its photo or video lands in your phone's gallery.",
            )
        } else if (creative) {
            // Creative view: the saved pictures as sticky-note cards, the way every other pin list
            // in the app draws them.
            androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid(
                columns = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp + LocalNavClearance.current),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                verticalItemSpacing = 10.dp,
            ) {
                items(items, key = { it.uri }) { item ->
                    CreativePinCard(
                        pin =
                            Pin(
                                id = item.id.ifBlank { item.uri },
                                title = item.title,
                                description = "",
                                imageUrl = item.uri,
                                originalUrl = item.uri,
                                width = 0,
                                height = 0,
                                link = null,
                                color = null,
                                pinnerName = "",
                                pinnerUsername = "",
                                pinnerAvatar = null,
                                boardName = null,
                                saves = 0,
                                comments = 0,
                                aggregatedPinId = null,
                                isVideo = item.type == "video",
                            ),
                        onClick = {
                            val mime = if (item.type == "video") "video/mp4" else "image/jpeg"
                            val intent =
                                Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(Uri.parse(item.uri), mime)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            runCatching { context.startActivity(intent) }
                        },
                        onSave = {
                            DownloadStore.remove(context, item.uri)
                            items = DownloadStore.list(context)
                        },
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp + LocalNavClearance.current),
            ) {
                items(items, key = { it.uri }) { item ->
                    MediaRow(
                        item = item,
                        onOpen = {
                            val mime = if (item.type == "video") "video/mp4" else "image/jpeg"
                            val intent =
                                Intent(Intent.ACTION_VIEW)
                                    .setDataAndType(Uri.parse(item.uri), mime)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            runCatching { context.startActivity(intent) }
                        },
                        onDelete = {
                            DownloadStore.remove(context, item.uri)
                            items = DownloadStore.list(context)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaRow(item: SavedMedia, onOpen: () -> Unit, onDelete: () -> Unit) {
    val when_ = remember(item.time) { SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(item.time)) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 5.dp)
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pebble.card)
                .clickable(onClick = onOpen)
                .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The saved picture itself, read from the file it was written to; the glyph is only the
        // fallback for a video or a file Coil cannot open.
        Box(
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(PebbleDim.tile)).background(pebble.soft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (item.type == "video") PebblifyIcons.Videocam else PebblifyIcons.Image,
                contentDescription = null,
                tint = pebble.accentDeep,
            )
            if (item.type != "video") {
                AsyncImage(
                    // The MediaStore content URI itself: the file was written by this app, so it
                    // can be read back without any storage permission.
                    model = Uri.parse(item.uri),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = PebbleType.row,
                color = pebble.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${if (item.type == "video") "Video" else "Photo"} · $when_",
                style = PebbleType.caption,
                color = pebble.muted,
            )
        }
        PebbleRoundButton(
            icon = PebblifyIcons.Trash,
            description = "Delete",
            onClick = onDelete,
            size = 38.dp,
            iconSize = 18.dp,
        )
    }
}
