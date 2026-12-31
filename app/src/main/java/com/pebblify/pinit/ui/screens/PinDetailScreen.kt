package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.navigationBarsPadding
import kotlinx.coroutines.CancellationException
import com.pebblify.pinit.ui.PinCache
import com.pebblify.pinit.ui.PinViewStyle
import com.pebblify.pinit.ui.components.CreativePinCard
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import com.pebblify.pinit.data.PinImage
import com.pebblify.pinit.data.downloadAllSlides
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.pebblify.pinit.ui.pebble.PebblifyIcons

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.data.Comment
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.data.PinQuality
import com.pebblify.pinit.data.downloadFrom
import com.pebblify.pinit.ui.components.slides
import com.pebblify.pinit.ui.components.Avatar
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.PinCard
import com.pebblify.pinit.ui.components.masonryColumns
import com.pebblify.pinit.ui.pebble.PebbleCard
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleSearchField
import com.pebblify.pinit.ui.pebble.PebbleSectionLabel
import com.pebblify.pinit.ui.pebble.PebbleSheetHeader
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/** The pin closeup: the picture, who pinned it, comments, save, and more like this. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val clipboard = LocalClipboardManager.current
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
    var saveTarget by remember { mutableStateOf<Pin?>(null) }
    var showLocalBoards by remember { mutableStateOf(false) }
    var showDownload by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showSlides by remember { mutableStateOf(false) }
    var liked by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var hideRelated by remember { mutableStateOf(false) }
    var followed by remember { mutableStateOf(false) }

    LaunchedEffect(pinId, reload) {
        loading = true
        error = null
        try {
            // Signed out Pinterest answers 404 to the closeup call; the pin the feed already
            // showed is used instead, so a pin still opens without an account.
            val loaded =
                runCatching { graph.client.pin(pinId) }
                    .getOrElse { failure -> PinCache.get(pinId) ?: throw failure }
            pin = loaded
            // Pinterest keeps a "Recently viewed" history; this one is kept on the device.
            graph.addRecentPin(loaded)
            liked = if (graph.loggedIn) loaded.liked else loaded.id in graph.localLikes()
            loading = false
            val aggregated = loaded.aggregatedPinId
            if (aggregated != null) {
                comments = runCatching { graph.client.comments(aggregated, pinId) }.getOrDefault(emptyList())
            }
            // "More to explore": the related modules first; if Pinterest sends none, the pin's
            // own words searched, which is the same kind of result the real app shows under a pin.
            var more = runCatching { graph.client.related(pinId).items }.getOrDefault(emptyList())
            if (more.isEmpty()) {
                val query = loaded.title.ifBlank { loaded.description }.take(60).trim()
                if (query.isNotBlank()) {
                    more =
                        runCatching { graph.client.searchPins(query).items }
                            .getOrDefault(emptyList())
                            .filter { it.id != loaded.id }
                            .take(12)
                }
            }
            related = more
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load this pin"
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(
            title = "Pin",
            onBack = onBack,
            actions = {
                PebbleRoundButton(
                    icon = PebblifyIcons.More,
                    description = "More options",
                    onClick = { showMenu = true },
                )
            },
        )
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
                                            .clip(RoundedCornerShape(PebbleDim.card))
                                            .background(pebble.panel),
                                ) {
                                    val slides = remember(loaded) { loaded.slides() }
                                    if (slides.size > 1) {
                                        val pager = rememberPagerState(pageCount = { slides.size })
                                        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                                            AsyncImage(
                                                model = slides[page].originalUrl,
                                                contentDescription = loaded.title.ifBlank { "Pin" },
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            for (index in slides.indices) {
                                                val active = index == pager.currentPage
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .size(if (active) 7.dp else 5.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.White.copy(alpha = if (active) 1f else 0.55f)),
                                                )
                                            }
                                        }
                                    } else {
                                        AsyncImage(
                                            model = loaded.originalUrl,
                                            contentDescription = loaded.title.ifBlank { "Pin" },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                if (loaded.title.isNotBlank()) {
                                    Spacer(Modifier.height(14.dp))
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
                                Spacer(Modifier.height(14.dp))
                            }
                        }

                        item {
                            PebbleCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                                PebbleNavRow(
                                    leading = {
                                        Avatar(
                                            url = loaded.pinnerAvatar,
                                            name = loaded.pinnerName.ifBlank { loaded.pinnerUsername },
                                        )
                                    },
                                    title = loaded.pinnerName.ifBlank { loaded.pinnerUsername },
                                    subtitle = "${loaded.saves} saves",
                                    chevron = true,
                                    onClick = {
                                        if (loaded.pinnerUsername.isNotBlank()) onOpenUser(loaded.pinnerUsername)
                                    },
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }

                        

                        item {
                            PebbleSectionLabel(
                                text = "Comments (${comments.size})",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }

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
                            items(comments, key = { it.id }) { comment ->
                                CommentRow(
                                    comment = comment,
                                    onDelete =
                                        if (comment.username == graph.session.username) {
                                            {
                                                scope.launch {
                                                    runCatching { graph.client.deleteComment(loaded.id, comment.id) }
                                                    comments = comments.filterNot { it.id == comment.id }
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PebbleSearchField(
                                    value = commentText,
                                    onValueChange = { commentText = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = "Add a comment",
                                    leading = {
                                        Icon(
                                            imageVector = PebblifyIcons.ArrowForward,
                                            contentDescription = null,
                                            tint = pebble.muted,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    },
                                    onSubmit = {
                                        val aggregated = loaded.aggregatedPinId
                                        val text = commentText.trim()
                                        if (text.isNotEmpty() && aggregated != null && !sending) {
                                            sending = true
                                            scope.launch {
                                                try {
                                                    graph.client.addComment(loaded.id, aggregated, text)
                                                    commentText = ""
                                                    comments =
                                                        runCatching { graph.client.comments(aggregated, pinId) }
                                                            .getOrDefault(comments)
                                                } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                                                    Toast
                                                        .makeText(
                                                            context,
                                                            e.message ?: "Could not post the comment",
                                                            Toast.LENGTH_SHORT,
                                                        ).show()
                                                }
                                                sending = false
                                            }
                                        }
                                    },
                                )
                            }
                        }

                        if (related.isNotEmpty() && !hideRelated) {
                            item {
                                PebbleSectionLabel(
                                    text = "More to explore",
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                            item {
                                // Two columns packed by height, so a short pin leaves no gap under it.
                                val columns = remember(related) { masonryColumns(related) }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    for (column in columns) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            for (item in column) {
                                                if (graph.pinView == PinViewStyle.CREATIVE) {
                                                    CreativePinCard(
                                                        pin = item,
                                                        onClick = {
                                                            PinCache.put(item)
                                                            onOpenPin(item.id)
                                                        },
                                                        onSave = {
                                                            saveTarget = item
                                                            showSave = true
                                                        },
                                                    )
                                                } else {
                                                    PinCard(
                                                        pin = item,
                                                        onClick = {
                                                            PinCache.put(item)
                                                            onOpenPin(item.id)
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }
        // The pin's actions sit at the foot of the screen, in thumb reach, instead of part way
        // down the scroll: Save, Visit link, Like, Share and Download are all one-handed.
        val barPin = pin
        if (barPin != null) {
            val loaded = barPin
            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PebbleActionButton(
                                    text = "Save",
                                    onClick = {
                                        if (graph.loggedIn) {
                                            showSave = true
                                        } else {
                                            // No account: the pin goes on a board kept on this device.
                                            showLocalBoards = true
                                        }
                                    },
                                    leading = PebblifyIcons.Add,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!loaded.link.isNullOrBlank()) {
                                    Spacer(Modifier.width(10.dp))
                                    // The same height and shape as Save — a tonal action beside it.
                                    PebbleActionButton(
                                        text = "Visit link",
                                        leading = PebblifyIcons.ArrowOutward,
                                        tonal = true,
                                        onClick = { uriHandler.openUri(loaded.link) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // One pill for each action, so Like, Share and Download read as one
                                // set instead of a pill beside two bare circles.
                                PebblePill(
                                    text = if (liked) "Liked" else "Like",
                                    selected = liked,
                                    icon = if (liked) PebblifyIcons.HeartFilled else PebblifyIcons.Heart,
                                    onClick = {
                                        if (!graph.loggedIn) {
                                            liked = graph.toggleLocalLike(loaded.id)
                                        } else {
                                            scope.launch {
                                                try {
                                                    graph.client.likePin(loaded.id, !liked)
                                                    liked = !liked
                                                } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                                                    Toast
                                                        .makeText(context, e.message ?: "Could not update the like", Toast.LENGTH_SHORT)
                                                        .show()
                                                }
                                            }
                                        }
                                    },
                                )
                                PebblePill(
                                    text = "Share",
                                    icon = PebblifyIcons.Share,
                                    onClick = {
                                        val send =
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, loaded.webUrl)
                                            }
                                        context.startActivity(Intent.createChooser(send, "Share pin"))
                                    },
                                )
                                PebblePill(
                                    text = "Download",
                                    icon = PebblifyIcons.Download,
                                    onClick = {
                                        if (loaded.slides().size > 1) showSlides = true else showDownload = true
                                    },
                                )
                                if (loaded.pinnerUsername == graph.session.username) {
                                    PebblePill(
                                        text = "Delete",
                                        icon = PebblifyIcons.Trash,
                                        onClick = {
                                            if (!deleting) {
                                                deleting = true
                                                scope.launch {
                                                    try {
                                                        graph.client.deletePin(loaded.id)
                                                        onBack()
                                                    } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                                                        Toast
                                                            .makeText(context, e.message ?: "Could not delete the pin", Toast.LENGTH_SHORT)
                                                            .show()
                                                    }
                                                    deleting = false
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                                    }
        }
    }

    if (showEdit && pin != null) {
        EditPinSheet(
            pin = pin!!,
            graph = graph,
            onDismiss = { showEdit = false },
            onSaved = {
                showEdit = false
                reload += 1
            },
        )
    }

    if (showMenu && pin != null) {
        PinMenuSheet(
            pin = pin!!,
            graph = graph,
            followed = followed,
            onDismiss = { showMenu = false },
            onSeeLess = {
                hideRelated = true
                showMenu = false
                Toast.makeText(context, "Got it — fewer pins like this", Toast.LENGTH_SHORT).show()
            },
            onSeeMore = {
                hideRelated = false
                showMenu = false
                Toast.makeText(context, "Got it — more pins like this", Toast.LENGTH_SHORT).show()
            },
            onFollow = {
                showMenu = false
                if (pin != null && pin!!.pinnerUsername.isNotBlank()) onOpenUser(pin!!.pinnerUsername)
            },
            onCopyLink = {
                showMenu = false
                clipboard.setText(AnnotatedString(pin!!.webUrl))
                Toast.makeText(context, "Link copied", Toast.LENGTH_SHORT).show()
            },
            onEdit = {
                showMenu = false
                showEdit = true
            },
            onDownload = {
                showMenu = false
                if (pin!!.slides().size > 1) showSlides = true else showDownload = true
            },
            onReport = {
                showMenu = false
                uriHandler.openUri("https://help.pinterest.com/en/article/report-a-pin")
            },
            onDelete = {
                showMenu = false
                if (!deleting) {
                    deleting = true
                    scope.launch {
                        try {
                            graph.client.deletePin(pin!!.id)
                            onBack()
                        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                            Toast.makeText(context, e.message ?: "Could not delete the pin", Toast.LENGTH_SHORT).show()
                        }
                        deleting = false
                    }
                }
            },
        )
    }

    if (showSlides && pin != null) {
        SlidesSheet(
            pin = pin!!,
            onDismiss = { showSlides = false },
            onDownloadSlide = { slide ->
                showSlides = false
                scope.launch {
                    val outcome = downloadFrom(context, pin!!, slide.originalUrl, "photo")
                    Toast.makeText(context, outcome.message, Toast.LENGTH_SHORT).show()
                }
            },
            onDownloadAll = {
                showSlides = false
                scope.launch {
                    val outcome = downloadAllSlides(context, pin!!)
                    Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show()
                }
            },
            onQuality = {
                showSlides = false
                showDownload = true
            },
        )
    }

    if (showDownload && pin != null) {
        DownloadSheet(
            pin = pin!!,
            onDismiss = { showDownload = false },
            onPick = { quality, type ->
                showDownload = false
                scope.launch {
                    val outcome = downloadFrom(context, pin!!, quality.url, type)
                    Toast.makeText(context, outcome.message, Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    if (showLocalBoards && pin != null) {
        LocalBoardPickerSheet(graph = graph, pin = pin!!, onDismiss = { showLocalBoards = false })
    }

    if (showSave) {
        SaveSheet(
            graph = graph,
            pin = saveTarget ?: pin,
            onDismiss = { showSave = false },
            onSaved = { name ->
                showSave = false
                Toast.makeText(context, "Saved to $name", Toast.LENGTH_SHORT).show()
            },
        )
    }
}

@Composable
private fun CommentRow(comment: Comment, onDelete: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Avatar(url = comment.avatar, name = comment.fullName.ifBlank { comment.username }, size = 32.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = comment.fullName.ifBlank { comment.username },
                style = PebbleType.label,
                color = pebble.ink,
            )
            Text(text = comment.text, style = PebbleType.body, color = pebble.ink)
        }
        if (onDelete != null) {
            PebbleRoundButton(
                icon = PebblifyIcons.Trash,
                description = "Delete comment",
                size = 32.dp,
                iconSize = 15.dp,
                onClick = onDelete,
            )
        }
    }
}

/** The board picker: every board of the signed-in account, plus Quick saves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SaveSheet(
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
        } catch (e: CancellationException) {
            throw e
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
            } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                error = e.message ?: "Could not save this pin"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = pebble.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        // PebbleSheetHeader draws the handle; the Material one would be a second pill.
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp)) {
            PebbleSheetHeader(
                title = "Save to a board",
                onClose = onDismiss,
            )
            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    style = PebbleType.body,
                    color = pebble.danger,
                    modifier = Modifier.padding(horizontal = PebbleDim.gutter, vertical = 6.dp),
                )
            }
            if (loading) {
                LoadingBox(modifier = Modifier.height(120.dp))
            } else {
                LazyColumn {
                    item {
                        PebbleNavRow(
                            title = "Quick saves",
                            subtitle = "Keep it on your profile",
                            onClick = { save(null) },
                        )
                    }
                    items(boards, key = { it.id }) { board ->
                        PebbleNavRow(
                            title = board.name,
                            subtitle = "${board.pinCount} pins",
                            leading = {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(PebbleDim.tile))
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
                            },
                            onClick = { save(board) },
                        )
                    }
                }
            }
            if (error != null && boards.isEmpty()) {
                EmptyBox(title = "No boards", message = "Create a board on Pinterest and it shows up here.")
            }
        }
    }
}

/**
 * The slides panel of a carousel pin: every picture the pin holds, in its own order, each one
 * saveable on its own, with a Download all for the lot — the fifteen-image pin your example was.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SlidesSheet(
    pin: Pin,
    onDismiss: () -> Unit,
    onDownloadSlide: (PinImage) -> Unit,
    onDownloadAll: () -> Unit,
    onQuality: () -> Unit,
) {
    val slides = pin.slides()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = pebble.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp)) {
            PebbleSheetHeader(
                title = "${slides.size} images in this pin",
                subtitle = "Tap one to save it, or save them all",
                onClose = onDismiss,
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(slides) { index, slide ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.8f)
                                .clip(RoundedCornerShape(PebbleDim.tile))
                                .background(pebble.panel)
                                .clickable { onDownloadSlide(slide) },
                    ) {
                        AsyncImage(
                            model = slide.url,
                            contentDescription = "Slide ${index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Text(
                            text = "${index + 1}",
                            style = PebbleType.caption,
                            color = Color.White,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            PebbleActionButton(
                text = "Download all (${slides.size})",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                onClick = onDownloadAll,
            )
            Spacer(Modifier.height(4.dp))
            PebbleNavRow(
                title = "Quality options",
                subtitle = "Pick a picture size or a video rendition",
                icon = PebblifyIcons.HighQuality,
                chevron = true,
                onClick = onQuality,
            )
        }
    }
}

/** The quality picker: every picture size and every video rendition Pinterest offers for the pin. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadSheet(
    pin: Pin,
    onDismiss: () -> Unit,
    onPick: (PinQuality, String) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = pebble.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        // PebbleSheetHeader draws the handle; the Material one would be a second pill.
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp)) {
            PebbleSheetHeader(
                title = "Save to device",
                subtitle = "Pick a quality",
                onClose = onDismiss,
            )
            val videos = pin.videoQualities
            val images = pin.qualities.ifEmpty { listOf(PinQuality("Original", pin.originalUrl)) }
            if (videos.isNotEmpty()) {
                PebbleSectionLabel(text = "Video", modifier = Modifier.padding(horizontal = 16.dp))
                for (quality in videos) {
                    PebbleNavRow(
                        title = quality.label,
                        subtitle = "MP4 · ${quality.width} × ${quality.height}",
                        icon = PebblifyIcons.Videocam,
                        onClick = { onPick(quality, "video") },
                    )
                }
                if (!pin.hlsUrl.isNullOrBlank()) {
                    PebbleNavRow(
                        title = "Stream (HLS)",
                        subtitle = "Saved as MP4",
                        icon = PebblifyIcons.Videocam,
                        onClick = { onPick(PinQuality("Stream", pin.hlsUrl.orEmpty()), "video") },
                    )
                }
            }
            PebbleSectionLabel(
                text = if (videos.isEmpty()) "Image" else "Image (the pin's picture)",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = if (videos.isEmpty()) 0.dp else 8.dp),
            )
            for (quality in images) {
                PebbleNavRow(
                    title = quality.label,
                    subtitle = "JPEG",
                    icon = PebblifyIcons.Image,
                    onClick = { onPick(quality, "photo") },
                )
            }
        }
    }
}

/**
 * The pin's own menu, the one behind the three dots (and the pinner row's chevron) in Pinterest:
 * see more / see less, follow, copy link, download the image, report, and delete your own pin.
 */
/** Pinterest's Edit pin: the pin's title, description and link, saved with PinResource/update. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditPinSheet(
    pin: Pin,
    graph: PinitGraph,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(pin.title) }
    var description by remember { mutableStateOf(pin.description) }
    var link by remember { mutableStateOf(pin.link.orEmpty()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = pebble.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
        ) {
            PebbleSheetHeader(title = "Edit pin", onClose = onDismiss)
            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    style = PebbleType.body,
                    color = pebble.danger,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            CreateField(
                label = "Title",
                value = title,
                onValueChange = { title = it },
                placeholder = "Tell everyone what your Pin is about",
                maxLength = 100,
                minHeight = 76.dp,
            )
            Spacer(Modifier.height(10.dp))
            CreateField(
                label = "Description",
                value = description,
                onValueChange = { description = it },
                placeholder = "Describe your Pin",
                maxLength = 800,
                minHeight = 96.dp,
            )
            Spacer(Modifier.height(10.dp))
            CreateField(
                label = "Link",
                value = link,
                onValueChange = { link = it },
                placeholder = "Add your link here",
                singleLine = true,
            )
            Spacer(Modifier.height(16.dp))
            PebbleActionButton(
                text = if (saving) "Saving…" else "Save",
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            graph.client.updatePin(
                                pinId = pin.id,
                                title = title.trim(),
                                description = description.trim(),
                                boardId = null,
                                link = link.trim().ifBlank { null },
                            )
                            Toast.makeText(context, "Pin updated", Toast.LENGTH_SHORT).show()
                            onSaved()
                        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                            error = e.message ?: "Could not save the pin"
                        }
                        saving = false
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinMenuSheet(
    pin: Pin,
    graph: PinitGraph,
    followed: Boolean,
    onDismiss: () -> Unit,
    onSeeMore: () -> Unit,
    onSeeLess: () -> Unit,
    onFollow: () -> Unit,
    onCopyLink: () -> Unit,
    onEdit: () -> Unit,
    onDownload: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = pebble.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        // PebbleSheetHeader draws the handle; the Material one would be a second pill.
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp)) {
            PebbleSheetHeader(title = "Pin options", onClose = onDismiss)
            // The pin itself, small, above its options — Pinterest's own options sheet shows it
            // so you can tell which pin the menu is about.
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = pin.slides().firstOrNull()?.url ?: pin.imageUrl,
                    contentDescription = pin.title.ifBlank { "Pin" },
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .height(150.dp)
                            .aspectRatio(pin.ratio.coerceIn(0.6f, 1.4f))
                            .clip(RoundedCornerShape(PebbleDim.card))
                            .background(pebble.panel),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PebblePill(
                    text = "See more",
                    icon = PebblifyIcons.Heart,
                    onClick = onSeeMore,
                    modifier = Modifier.weight(1f),
                )
                PebblePill(
                    text = "See less",
                    icon = PebblifyIcons.Hidden,
                    onClick = onSeeLess,
                    modifier = Modifier.weight(1f),
                )
            }
            if (pin.pinnerUsername.isNotBlank()) {
                PebbleNavRow(
                    title = if (followed) "Following ${pin.pinnerName.ifBlank { pin.pinnerUsername }}" else "Follow ${pin.pinnerName.ifBlank { pin.pinnerUsername }}",
                    icon = PebblifyIcons.PersonAdd,
                    onClick = onFollow,
                )
            }
            PebbleNavRow(title = "Copy link", icon = PebblifyIcons.Link, onClick = onCopyLink)
            PebbleNavRow(title = "Download image", icon = PebblifyIcons.Download, onClick = onDownload)
            PebbleNavRow(title = "Report", icon = PebblifyIcons.Alert, onClick = onReport)
            if (pin.pinnerUsername == graph.session.username) {
                PebbleNavRow(title = "Edit pin", icon = PebblifyIcons.Edit, onClick = onEdit)
                PebbleNavRow(title = "Delete pin", icon = PebblifyIcons.Trash, onClick = onDelete)
            }
        }
    }
}
