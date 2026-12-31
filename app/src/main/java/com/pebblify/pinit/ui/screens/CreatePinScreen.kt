package com.pebblify.pinit.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.navigationBarsPadding
import kotlinx.coroutines.CancellationException
import com.pebblify.pinit.ui.SharedIntoPinit
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.data.BoardSection
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleSheetHeader
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/**
 * The Create tab, laid out like Pinterest's own Create Pin screen: a preview of the pin with an
 * edit button, the three bordered fields (Title, Description, Link) with their counters, the
 * Pick a board / Tag topics / Tag products / Advanced settings rows, and the Create bar at the
 * foot with the board button beside it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePinScreen(graph: PinitGraph) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    var imageUrl by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var uploadId by remember { mutableStateOf<Long?>(null) }
    var signature by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }

    // A link shared into Pinit from another app lands in the pin's link and picture fields.
    LaunchedEffect(SharedIntoPinit.pending) {
        val shared = SharedIntoPinit.pending?.trim().orEmpty()
        if (shared.isNotEmpty()) {
            if (shared.startsWith("http", ignoreCase = true)) imageUrl = shared
            link = shared
            SharedIntoPinit.pending = null
        }
    }
    var altText by remember { mutableStateOf("") }
    var boards by remember { mutableStateOf(listOf<Board>()) }
    var boardId by remember { mutableStateOf("") }
    var sections by remember { mutableStateOf(listOf<BoardSection>()) }
    var sectionId by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var posting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showBoard by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var showTopics by remember { mutableStateOf(false) }

    // The phone's photo picker: the picture is uploaded to Pinterest straight away, so Create
    // only has to name the pin.
    val pickPhoto =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                pickedUri = uri
                uploadId = null
                signature = null
                imageUrl = ""
                uploading = true
                error = null
                scope.launch {
                    try {
                        val bytes =
                            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                ?: throw IllegalStateException("Could not read that photo")
                        // The pin builder's own upload first (register → S3 → poll, its
                        // signature creates the pin); the classic /upload-image/ post, which
                        // answers the picture's address, is the fallback.
                        val uploaded =
                            runCatching { graph.client.uploadImage(bytes) }.getOrNull()
                        if (uploaded != null) {
                            uploadId = uploaded.first
                            signature = uploaded.second
                        } else {
                            val url = graph.client.uploadPhotoUrl(bytes)
                            if (url != null) {
                                imageUrl = url
                            } else {
                                throw IllegalStateException("Could not upload the photo")
                            }
                        }
                    } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                        error = e.message ?: "Could not upload the photo"
                        pickedUri = null
                    }
                    uploading = false
                }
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

    // A board's sections come with the board: Pinterest asks which section a pin goes in.
    LaunchedEffect(boardId) {
        sectionId = null
        sections =
            if (boardId.isBlank()) {
                emptyList()
            } else {
                runCatching { graph.client.boardSections(boardId) }.getOrDefault(emptyList())
            }
    }

    val boardName = boards.firstOrNull { it.id == boardId }?.name

    Column(modifier = Modifier.fillMaxSize()) {
        // The bar: a back chevron and the title in the middle, as Pinterest draws it.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PebbleRoundButton(
                icon = PebblifyIcons.ArrowBackIosNew,
                description = "Back",
                iconSize = 16.dp,
                onClick = { scope.launch { scroll.animateScrollTo(0) } },
            )
            Text(
                text = "Create Pin",
                modifier = Modifier.weight(1f),
                style = PebbleType.title,
                color = pebble.ink,
                textAlign = TextAlign.Center,
            )
            // Balances the back button's 48dp touch target, so the title stays centred.
            Spacer(Modifier.width(48.dp))
        }

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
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

            // The pin itself, with the edit button Pinterest puts on it.
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(PebbleDim.card))
                        .background(pebble.panel),
                contentAlignment = Alignment.Center,
            ) {
                if (pickedUri != null || imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = pickedUri ?: imageUrl.trim(),
                        contentDescription = "Pin preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = PebblifyIcons.Image,
                        contentDescription = null,
                        tint = pebble.muted,
                        modifier = Modifier.size(38.dp),
                    )
                }
                PebbleRoundButton(
                    icon = PebblifyIcons.Edit,
                    description = "Choose a photo from this phone",
                    size = 36.dp,
                    iconSize = 17.dp,
                    onClick = {
                        pickPhoto.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))

            CreateField(
                label = "Image link",
                value = imageUrl,
                onValueChange = {
                    imageUrl = it
                    if (it.isNotBlank()) {
                        pickedUri = null
                        uploadId = null
                        signature = null
                    }
                },
                placeholder = "Paste the image's link (https://…)",
                singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                // "Uploaded to Pinterest" slides in beside the button instead of the row jumping.
                modifier = Modifier.fillMaxWidth().animateContentSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PebbleActionButton(
                    text = when {
                        uploading -> "Uploading…"
                        uploadId != null -> "Photo ready"
                        else -> "Choose from phone"
                    },
                    enabled = !uploading,
                    onClick = {
                        pickPhoto.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                )
                if (uploadId != null) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Uploaded to Pinterest",
                        style = PebbleType.caption,
                        color = pebble.muted,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            CreateField(
                label = "Title",
                value = title,
                onValueChange = { title = it },
                placeholder = "Tell everyone what your Pin is about",
                maxLength = 100,
                hint = "100 characters max",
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
            Spacer(Modifier.height(6.dp))

            PebbleNavRow(
                title = "Pick a board",
                trailing = {
                    Text(
                        text = boardName ?: "Profile",
                        style = PebbleType.body,
                        color = pebble.muted,
                    )
                },
                chevron = true,
                onClick = { showBoard = true },
            )
            PebbleNavRow(title = "Tag topics", chevron = true, onClick = { showTopics = true })
            PebbleNavRow(title = "Tag products", chevron = true, onClick = { showTopics = true })
            PebbleNavRow(
                title = "Advanced settings",
                subtitle = if (altText.isNotBlank() || sectionId != null) "Alt text · section" else null,
                chevron = true,
                onClick = { showAdvanced = true },
            )
            Spacer(Modifier.height(20.dp))
        }

        // The foot: the board button on the left and Create on the right, as Pinterest has it.
        // The nav bar floats over this page, so the foot keeps clear of it.
        val clearance = LocalNavClearance.current
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = if (clearance > 0.dp) clearance - 24.dp else 8.dp,
                    ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PebbleRoundButton(
                icon = PebblifyIcons.Folder,
                description = "Pick a board",
                onClick = { showBoard = true },
            )
            Spacer(Modifier.weight(1f))
            PebbleActionButton(
                text = if (posting) "Creating…" else "Create",
                enabled =
                    !posting &&
                        !uploading &&
                        (uploadId != null || imageUrl.isNotBlank()) &&
                        boardId.isNotBlank(),
                onClick = {
                    posting = true
                    error = null
                    scope.launch {
                        try {
                            val id = uploadId
                            val sig = signature
                            if (id != null && sig != null) {
                                graph.client.createPinFromUpload(
                                    uploadId = id,
                                    imageSignature = sig,
                                    title = title.trim(),
                                    description = description.trim(),
                                    link = link.trim().ifBlank { null },
                                    boardId = boardId,
                                    altText = altText.trim(),
                                    sectionId = sectionId,
                                )
                            } else {
                                graph.client.createPin(
                                    imageUrl = imageUrl.trim(),
                                    title = title.trim(),
                                    description = description.trim(),
                                    link = link.trim().ifBlank { null },
                                    boardId = boardId,
                                    altText = altText.trim(),
                                    sectionId = sectionId,
                                )
                            }
                            Toast.makeText(context, "Pinned to ${boardName ?: "your board"}", Toast.LENGTH_SHORT).show()
                            imageUrl = ""
                            pickedUri = null
                            uploadId = null
                            signature = null
                            title = ""
                            description = ""
                            link = ""
                            altText = ""
                            sectionId = null
                        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                            error = e.message ?: "Could not create the pin"
                        }
                        posting = false
                    }
                },
            )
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
                        text = "No boards yet. Create one on the Saved tab first.",
                        style = PebbleType.body,
                        color = pebble.muted,
                        modifier = Modifier.padding(horizontal = PebbleDim.gutter, vertical = 8.dp),
                    )
                } else {
                    LazyColumn {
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
                                trailing = {
                                    if (board.id == boardId) {
                                        Icon(
                                            imageVector = PebblifyIcons.Check,
                                            contentDescription = "Chosen",
                                            tint = pebble.accent,
                                            modifier = Modifier.size(20.dp),
                                        )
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

    if (showAdvanced) {
        ModalBottomSheet(
            onDismissRequest = { showAdvanced = false },
            containerColor = pebble.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = null,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
            ) {
                PebbleSheetHeader(title = "Advanced settings", onClose = { showAdvanced = false })
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    CreateField(
                        label = "Alt text",
                        value = altText,
                        onValueChange = { altText = it },
                        placeholder = "Describe the image for people who cannot see it",
                        minHeight = 76.dp,
                    )
                }
                if (sections.isNotEmpty()) {
                    Text(
                        text = "Board section",
                        style = PebbleType.caption,
                        color = pebble.muted,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                    PebbleNavRow(
                        title = "No section",
                        trailing = {
                            if (sectionId == null) {
                                Icon(PebblifyIcons.Check, null, tint = pebble.accent, modifier = Modifier.size(20.dp))
                            }
                        },
                        onClick = { sectionId = null },
                    )
                    for (section in sections) {
                        PebbleNavRow(
                            title = section.name,
                            subtitle = "${section.pinCount} pins",
                            trailing = {
                                if (sectionId == section.id) {
                                    Icon(PebblifyIcons.Check, null, tint = pebble.accent, modifier = Modifier.size(20.dp))
                                }
                            },
                            onClick = { sectionId = section.id },
                        )
                    }
                }
            }
        }
    }

    if (showTopics) {
        ModalBottomSheet(
            onDismissRequest = { showTopics = false },
            containerColor = pebble.card,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = null,
        ) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp)) {
                PebbleSheetHeader(title = "Tag topics", onClose = { showTopics = false })
                Text(
                    text =
                        "Topics and products are picked from Pinterest's own suggestion lists, which its " +
                            "web API does not give out — a pin created here is filed by its title and description.",
                    style = PebbleType.body,
                    color = pebble.muted,
                    modifier = Modifier.padding(horizontal = PebbleDim.gutter, vertical = 6.dp),
                )
            }
        }
    }
}

/**
 * One bordered field of the create form: a small label inside the box, the placeholder where the
 * text goes, and — when there is a limit — the count under it, as Pinterest shows them.
 */
@Composable
internal fun CreateField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    maxLength: Int? = null,
    hint: String? = null,
    singleLine: Boolean = false,
    minHeight: Dp = 60.dp,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .border(1.dp, pebble.hair, shape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(text = label, style = PebbleType.caption, color = pebble.muted)
            Spacer(Modifier.height(4.dp))
            BasicTextField(
                value = value,
                onValueChange = { next -> if (maxLength == null || next.length <= maxLength) onValueChange(next) },
                textStyle = PebbleType.body.copy(color = pebble.ink),
                singleLine = singleLine,
                cursorBrush = SolidColor(pebble.accent),
                modifier = Modifier.fillMaxWidth().heightIn(min = minHeight - 32.dp),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            Text(text = placeholder, style = PebbleType.body, color = pebble.muted)
                        }
                        inner()
                    }
                },
            )
        }
        if (hint != null || maxLength != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = hint.orEmpty(), style = PebbleType.caption, color = pebble.muted)
                if (maxLength != null) {
                    Text(
                        text = "${value.length}/$maxLength",
                        style = PebbleType.caption,
                        color = pebble.muted,
                    )
                }
            }
        }
    }
}
