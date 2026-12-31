package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.navigationBarsPadding
import kotlinx.coroutines.CancellationException
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.LocalBoard
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import coil3.compose.AsyncImage
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import com.pebblify.pinit.ui.components.shared.PebbleChip
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import com.pebblify.pinit.ui.pebble.PebbleSwitch
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.data.BoardSection
import com.pebblify.pinit.ui.components.PinGridFor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.width
import android.widget.Toast
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleSheetHeader
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import com.pebblify.pinit.ui.pebble.PebbleDim
import androidx.compose.foundation.shape.RoundedCornerShape
import com.pebblify.pinit.ui.pebble.PebblifyIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.pebblify.pinit.ui.components.shared.PebbleAlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Board
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.ui.FeedState
import com.pebblify.pinit.ui.components.BoardCard
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.FeedFooter
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.PinGrid
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleTopAppBar
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/** The account's own boards, and the way to start a new one. */
@Composable
fun SavedScreen(
    graph: PinitGraph,
    onOpenBoard: (Board) -> Unit,
    onOpenPin: (Pin) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    var boards by remember { mutableStateOf(listOf<Board>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reload) {
        loading = true
        error = null
        try {
            boards = graph.client.boards(graph.session.username)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your boards"
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        val addBoard: @Composable () -> Unit = {
            PebbleRoundButton(
                icon = PebblifyIcons.Add,
                description = "New board",
                onClick = { showCreate = true },
            )
        }
        if (onBack != null) {
            PebbleTopBar(title = "Saved boards", onBack = onBack, actions = { addBoard() })
        } else {
            PebbleTopAppBar(title = "Saved", actions = { addBoard() })
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading && boards.isEmpty() -> LoadingBox()
                error != null && boards.isEmpty() -> ErrorBox(error.orEmpty(), { reload += 1 })
                boards.isEmpty() -> {
                    EmptyBox(
                        title = "No boards yet",
                        message = "Tap + to start a board. Pins you save go into boards.",
                    )
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp + LocalNavClearance.current),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(boards, key = { it.id }) { board ->
                            BoardCard(board = board, onClick = { onOpenBoard(board) })
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        PebbleAlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(text = "New board", style = PebbleType.sheetTitle, color = pebble.ink) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text(text = "Board name") },
                    singleLine = true,
                    shape = RoundedCornerShape(PebbleDim.pill),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = newName.trim()
                        if (name.isNotEmpty() && !creating) {
                            creating = true
                            scope.launch {
                                try {
                                    graph.client.createBoard(name)
                                    newName = ""
                                    showCreate = false
                                    reload += 1
                                } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                                    error = e.message ?: "Could not create the board"
                                }
                                creating = false
                            }
                        }
                    },
                ) {
                    Text(text = "Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text(text = "Cancel") }
            },
        )
    }
}

/** One board: its name, then every pin on it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardScreen(
    graph: PinitGraph,
    username: String,
    slug: String,
    onBack: () -> Unit,
    onOpenPin: (String) -> Unit,
) {
    var board by remember { mutableStateOf<Board?>(null) }
    var boardId by remember { mutableStateOf("") }
    var boardUrl by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showSections by remember { mutableStateOf(false) }
    var followingBoard by remember { mutableStateOf(false) }
    var followBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    // Which section of the board the grid is showing; null is the whole board.
    var section by remember { mutableStateOf<String?>(null) }
    var sections by remember { mutableStateOf(listOf<BoardSection>()) }
    val state =
        remember {
            FeedState<Pin>({ it.id }) { bookmark ->
                val chosen = section
                if (chosen == null) graph.client.boardPins(boardId, boardUrl, bookmark) else graph.client.sectionPins(chosen, bookmark)
            }
        }

    LaunchedEffect(username, slug, reload) {
        loading = true
        error = null
        try {
            val loaded = graph.client.board(username, slug)
            board = loaded
            boardId = loaded.id
            boardUrl = "/$username/$slug/"
            loading = false
            sections =
                if (loaded.ownerUsername == graph.session.username) {
                    runCatching { graph.client.boardSections(loaded.id) }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
            state.refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load this board"
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(
            title = board?.name ?: "Board",
            onBack = onBack,
            actions = {
                val current = board
                if (current != null && current.ownerUsername == graph.session.username) {
                    PebbleRoundButton(
                        icon = PebblifyIcons.Edit,
                        description = "Edit board",
                        onClick = { showEdit = true },
                    )
                    Spacer(Modifier.width(6.dp))
                    PebbleRoundButton(
                        icon = PebblifyIcons.Trash,
                        description = "Delete board",
                        onClick = { confirmDelete = true },
                    )
                } else if (current != null) {
                    PebbleRoundButton(
                        icon = PebblifyIcons.Share,
                        description = "Share board",
                        onClick = {
                            clipboard.setText(AnnotatedString("https://www.pinterest.com$boardUrl"))
                            Toast.makeText(context, "Board link copied", Toast.LENGTH_SHORT).show()
                        },
                    )
                    Spacer(Modifier.width(6.dp))
                    PebbleRoundButton(
                        icon = if (followingBoard) PebblifyIcons.Check else PebblifyIcons.Add,
                        description = if (followingBoard) "Unfollow board" else "Follow board",
                        onClick = {
                            if (!followBusy) {
                                followBusy = true
                                val target = !followingBoard
                                scope.launch {
                                    val done = runCatching { graph.client.followBoard(current.id, target) }.isSuccess
                                    if (done) {
                                        followingBoard = target
                                        Toast
                                            .makeText(
                                                context,
                                                if (target) "Following ${current.name}" else "Unfollowed ${current.name}",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                    } else {
                                        Toast.makeText(context, "Pinterest refused that", Toast.LENGTH_SHORT).show()
                                    }
                                    followBusy = false
                                }
                            }
                        },
                    )
                }
            },
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val loaded = board
            when {
                loaded == null && error != null -> ErrorBox(error.orEmpty(), { reload += 1 })
                loaded == null -> LoadingBox()
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                            if (loaded.description.isNotBlank()) {
                                Text(
                                    text = loaded.description,
                                    style = PebbleType.body,
                                    color = pebble.muted,
                                )
                            }
                            Text(
                                text = "${loaded.pinCount} pins · @${loaded.ownerUsername}",
                                style = PebbleType.caption,
                                color = pebble.muted,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        if (sections.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                item {
                                    PebbleChip(
                                        label = "All",
                                        selected = section == null,
                                        onClick = {
                                            if (section != null) {
                                                section = null
                                                scope.launch { state.refresh() }
                                            }
                                        },
                                    )
                                }
                                items(sections, key = { it.id }) { item ->
                                    PebbleChip(
                                        label = item.name,
                                        selected = section == item.id,
                                        onClick = {
                                            if (section != item.id) {
                                                section = item.id
                                                scope.launch { state.refresh() }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                        if (loaded.ownerUsername == graph.session.username) {
                            PebbleNavRow(
                                title = "Sections",
                                subtitle = "Group this board's Pins",
                                icon = PebblifyIcons.Category,
                                chevron = true,
                                modifier = Modifier.padding(horizontal = 16.dp),
                                onClick = { showSections = true },
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when {
                                state.items.isEmpty() && state.error != null -> {
                                    ErrorBox(state.error.orEmpty(), { scope.launch { state.refresh() } })
                                }
                                state.items.isEmpty() && state.loading -> LoadingBox()
                                state.items.isEmpty() -> EmptyBox("This board is empty", "Save a pin to it and it shows up here.")
                                else -> {
                                    PinGridFor(
                                        graph = graph,
                                        pins = state.items,
                                        onOpen = { onOpenPin(it.id) },
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                        footer = { FeedFooter(state = state, scope = scope) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSections && board != null) {
        var sections by remember(board!!.id) { mutableStateOf(listOf<BoardSection>()) }
        var newName by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        var sectionsError by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(board!!.id) {
            sections = runCatching { graph.client.boardSections(board!!.id) }.getOrDefault(emptyList())
        }
        ModalBottomSheet(
            onDismissRequest = { showSections = false },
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
                        .navigationBarsPadding()
                        .navigationBarsPadding()
                    .padding(bottom = 24.dp),
            ) {
                PebbleSheetHeader(title = "Sections", onClose = { showSections = false })
                if (sectionsError != null) {
                    Text(
                        text = sectionsError.orEmpty(),
                        style = PebbleType.body,
                        color = pebble.danger,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
                sections.forEach { section ->
                    PebbleNavRow(
                        title = section.name,
                        subtitle = "${section.pinCount} pins",
                        icon = PebblifyIcons.Category,
                        trailing = {
                            PebbleRoundButton(
                                icon = PebblifyIcons.Trash,
                                description = "Delete section",
                                size = 32.dp,
                                iconSize = 15.dp,
                                onClick = {
                                    if (!busy) {
                                        busy = true
                                        scope.launch {
                                            runCatching { graph.client.deleteBoardSection(section.id) }
                                                .onSuccess { sections = sections.filterNot { it.id == section.id } }
                                                .onFailure { sectionsError = it.message }
                                            busy = false
                                        }
                                    }
                                },
                            )
                        },
                        onClick = {},
                    )
                }
                Spacer(Modifier.height(10.dp))
                CreateField(
                    label = "New section",
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = "Section name",
                    singleLine = true,
                )
                Spacer(Modifier.height(10.dp))
                PebbleActionButton(
                    text = if (busy) "Adding…" else "Add section",
                    enabled = !busy && newName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        busy = true
                        sectionsError = null
                        scope.launch {
                            try {
                                val made = graph.client.createBoardSection(board!!.id, newName.trim())
                                if (made != null) sections = sections + made
                                newName = ""
                            } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                                sectionsError = e.message ?: "Could not add the section"
                            }
                            busy = false
                        }
                    },
                )
            }
        }
    }

    if (showEdit && board != null) {
        var name by remember(board!!.id) { mutableStateOf(board!!.name) }
        var description by remember(board!!.id) { mutableStateOf(board!!.description) }
        var secret by remember(board!!.id) { mutableStateOf(board!!.isSecret) }
        var saving by remember { mutableStateOf(false) }
        var editError by remember { mutableStateOf<String?>(null) }
        ModalBottomSheet(
            onDismissRequest = { showEdit = false },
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
                        .navigationBarsPadding()
                        .navigationBarsPadding()
                    .padding(bottom = 24.dp),
            ) {
                PebbleSheetHeader(title = "Edit board", onClose = { showEdit = false })
                if (editError != null) {
                    Text(
                        text = editError.orEmpty(),
                        style = PebbleType.body,
                        color = pebble.danger,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
                CreateField(
                    label = "Name",
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "Board name",
                    singleLine = true,
                )
                Spacer(Modifier.height(10.dp))
                CreateField(
                    label = "Description",
                    value = description,
                    onValueChange = { description = it },
                    placeholder = "What is this board about?",
                    minHeight = 76.dp,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Keep this board secret", style = PebbleType.row, color = pebble.ink)
                        Text(
                            text = "Only you and the people you invite can see it",
                            style = PebbleType.caption,
                            color = pebble.muted,
                        )
                    }
                    PebbleSwitch(checked = secret, onCheckedChange = { secret = it })
                }
                Spacer(Modifier.height(12.dp))
                PebbleActionButton(
                    text = if (saving) "Saving…" else "Save",
                    enabled = !saving && name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        saving = true
                        editError = null
                        scope.launch {
                            try {
                                graph.client.updateBoard(board!!.id, name.trim(), description.trim(), secret)
                                Toast.makeText(context, "Board updated", Toast.LENGTH_SHORT).show()
                                showEdit = false
                                reload += 1
                            } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                                editError = e.message ?: "Could not save the board"
                            }
                            saving = false
                        }
                    },
                )
            }
        }
    }

    if (confirmDelete) {
        PebbleAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(text = "Delete this board?", style = PebbleType.sheetTitle, color = pebble.ink) },
            text = {
                Text(
                    text = "Deleting a board also deletes the pins saved in it. This cannot be undone.",
                    style = PebbleType.body,
                    color = pebble.muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!deleting) {
                            deleting = true
                            scope.launch {
                                try {
                                    graph.client.deleteBoard(boardId)
                                    confirmDelete = false
                                    onBack()
                                } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                                    error = e.message ?: "Could not delete the board"
                                    confirmDelete = false
                                }
                                deleting = false
                            }
                        }
                    },
                ) {
                    Text(text = "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(text = "Cancel") }
            },
        )
    }
}

/**
 * The Saved page signed out: the boards kept on this device and the pins in them, so saving works
 * without an account. A board opens its own page, and a new one can be made here.
 */
@Composable
fun LocalSavedScreen(
    graph: PinitGraph,
    onBack: () -> Unit,
    onOpenPin: (String) -> Unit,
    onOpenBoard: (String) -> Unit,
) {
    var boards by remember { mutableStateOf(graph.localBoards()) }
    var creating by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(
            title = "Saved",
            onBack = onBack,
            actions = {
                PebbleRoundButton(
                    icon = PebblifyIcons.Add,
                    description = "New board",
                    onClick = { creating = true },
                )
            },
        )
        if (boards.isEmpty()) {
            EmptyBox(
                title = "No boards yet",
                message = "Make a board, then tap Save on any pin to put it there. Boards you make here live on this device.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
                                    .width(72.dp)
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
                                text = "${board.pins.size} ${if (board.pins.size == 1) "pin" else "pins"} · on this device",
                                style = PebbleType.caption,
                                color = pebble.muted,
                            )
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        LocalBoardNameDialog(
            title = "New board",
            name = "",
            description = "",
            onDismiss = { creating = false },
            onSave = { name, description ->
                graph.createLocalBoard(name, description)
                boards = graph.localBoards()
                creating = false
            },
        )
    }
}

/** One board kept on the device: its pins, its name, and a way to change or remove it. */
@Composable
fun LocalBoardScreen(
    graph: PinitGraph,
    boardId: String,
    onBack: () -> Unit,
    onOpenPin: (String) -> Unit,
) {
    var board by remember { mutableStateOf(graph.localBoard(boardId)) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(
            title = board?.name ?: "Board",
            onBack = onBack,
            actions = {
                PebbleRoundButton(
                    icon = PebblifyIcons.Edit,
                    description = "Edit board",
                    onClick = { editing = true },
                )
                Spacer(Modifier.width(6.dp))
                PebbleRoundButton(
                    icon = PebblifyIcons.Trash,
                    description = "Delete board",
                    onClick = { confirmDelete = true },
                )
            },
        )
        val loaded = board
        if (loaded == null || loaded.pins.isEmpty()) {
            EmptyBox(
                title = "This board is empty",
                message = "Tap Save on a pin and pick this board.",
            )
        } else {
            PinGridFor(
                graph = graph,
                pins = loaded.pins,
                onOpen = { onOpenPin(it.id) },
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            )
        }
    }

    if (editing && board != null) {
        LocalBoardNameDialog(
            title = "Edit board",
            name = board!!.name,
            description = board!!.description,
            onDismiss = { editing = false },
            onSave = { name, description ->
                graph.renameLocalBoard(board!!.id, name, description)
                board = graph.localBoard(boardId)
                editing = false
            },
        )
    }

    if (confirmDelete) {
        PebbleAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(text = "Delete this board?", style = PebbleType.sheetTitle, color = pebble.ink) },
            text = {
                Text(
                    text = "Its pins stay saved on this device; only the board goes.",
                    style = PebbleType.body,
                    color = pebble.muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        graph.deleteLocalBoard(boardId)
                        confirmDelete = false
                        onBack()
                    },
                ) { Text(text = "Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(text = "Cancel") } },
        )
    }
}

/** The name-and-description dialog a local board is made and edited in. */
@Composable
internal fun LocalBoardNameDialog(
    title: String,
    name: String,
    description: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var newName by remember { mutableStateOf(name) }
    var newDescription by remember { mutableStateOf(description) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = PebbleType.row, color = pebble.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CreateField(
                    label = "Name",
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = "Board name",
                    singleLine = true,
                )
                CreateField(
                    label = "Description",
                    value = newDescription,
                    onValueChange = { newDescription = it },
                    placeholder = "What is this board about?",
                    minHeight = 68.dp,
                )
            }
        },
        confirmButton = {
            PebblePill(
                text = "Save",
                selected = true,
                onClick = { if (newName.isNotBlank()) onSave(newName, newDescription) },
            )
        },
        dismissButton = { PebblePill(text = "Cancel", onClick = onDismiss) },
    )
}

/**
 * The board picker signed out: the boards kept on this device, each a tap away, with a New board
 * row at the foot. Tapping a board puts the pin on it or takes it off again.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocalBoardPickerSheet(
    graph: PinitGraph,
    pin: Pin,
    onDismiss: () -> Unit,
) {
    var boards by remember { mutableStateOf(graph.localBoards()) }
    var creating by remember { mutableStateOf(false) }
    var savedTo by remember { mutableStateOf<String?>(null) }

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
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
        ) {
            PebbleSheetHeader(title = "Save to a board", subtitle = "Boards on this device", onClose = onDismiss)
            if (savedTo != null) {
                Text(
                    text = "Saved to $savedTo",
                    style = PebbleType.caption,
                    color = pebble.accentDeep,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            boards.forEach { board ->
                val on = board.pins.any { it.id == pin.id }
                PebbleNavRow(
                    title = board.name,
                    subtitle = "${board.pins.size} ${if (board.pins.size == 1) "pin" else "pins"}",
                    icon = PebblifyIcons.Bookmark,
                    trailing = {
                        if (on) {
                            androidx.compose.material3.Icon(
                                imageVector = PebblifyIcons.Check,
                                contentDescription = "Saved here",
                                tint = pebble.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    onClick = {
                        val now = graph.togglePinOnLocalBoard(board.id, pin)
                        boards = graph.localBoards()
                        savedTo = if (now) board.name else null
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            PebbleNavRow(
                title = "New board",
                subtitle = "Make one on this device",
                icon = PebblifyIcons.Add,
                onClick = { creating = true },
            )
        }
    }

    if (creating) {
        LocalBoardNameDialog(
            title = "New board",
            name = "",
            description = "",
            onDismiss = { creating = false },
            onSave = { name, description ->
                val board = graph.createLocalBoard(name, description)
                graph.togglePinOnLocalBoard(board.id, pin)
                boards = graph.localBoards()
                savedTo = board.name
                creating = false
            },
        )
    }
}
