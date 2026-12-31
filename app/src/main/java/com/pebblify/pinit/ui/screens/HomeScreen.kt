package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import com.pebblify.pinit.ui.pebble.PebbleSheetHeader
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.components.PinGridFor
import com.pebblify.pinit.ui.PinViewStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import com.pebblify.pinit.ui.HomeFeedCache
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.Pin
import com.pebblify.pinit.ui.FeedState
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.FeedFooter
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.PinGrid
import com.pebblify.pinit.ui.components.layout.topbar.PebbleScrollAwayLayout
import com.pebblify.pinit.ui.components.shared.PebbleChip
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleTopAppBar
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/** The topic chips above the feed — the same card-and-pill row PebbleTube's home wears. */
private val HOME_TOPICS = listOf("For you", "Following", "Home decor", "Food", "Outfits", "Travel", "Art")

/**
 * The signed-in home feed: Pinterest's own recommendations, two columns of slabs, under
 * PebbleTube's scroll-away header — the bar and the chip card slide away as the feed
 * scrolls down and come back on the way up.
 */
@Composable
fun HomeScreen(
    graph: PinitGraph,
    onOpenPin: (Pin) -> Unit,
    onOpenSearch: () -> Unit,
    onSearchTopic: (String) -> Unit,
    onOpenActivity: () -> Unit = {},
) {
    // The feed lives in HomeFeedCache, not in this composable: pushing a pin and coming back
    // must land on the same pins in the same place, not on a freshly fetched, reordered feed.
    val signedIn = graph.loggedIn
    // Pinterest's two feeds: the recommendations, or the accounts you follow.
    var following by remember { mutableStateOf(false) }
    val state =
        remember(signedIn) {
            val cached = HomeFeedCache.state
            if (cached != null && HomeFeedCache.signedIn == signedIn) {
                cached
            } else {
                // Signed in, Pinterest's own home feed; signed out, its public topic feed.
                FeedState<Pin>({ it.id }) { bookmark ->
                    when {
                        !signedIn -> graph.client.guestFeed(bookmark, graph.interests.toList())
                        following -> if (signedIn) graph.client.followingFeed(graph.session.username) else graph.client.pinsOf(graph.localFollows().toList())
                        else -> graph.client.homeFeed(bookmark)
                    }
                }.also {
                    HomeFeedCache.state = it
                    HomeFeedCache.signedIn = signedIn
                }
            }
        }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val freshGridState = rememberLazyStaggeredGridState()
    val gridState = remember { HomeFeedCache.scroll ?: freshGridState.also { HomeFeedCache.scroll = it } }
    var topic by remember { mutableIntStateOf(HomeFeedCache.topic) }
    var showViewSheet by remember { mutableStateOf(false) }
    var saveTarget by remember { mutableStateOf<Pin?>(null) }
    // The chips: For you and Following, then the topics picked in setup (the built-in ones until
    // a choice is made).
    val topics =
        remember(graph.interests) {
            listOf("For you", "Following") +
                (if (graph.interests.isEmpty()) HOME_TOPICS.drop(2) else graph.interests.toList().take(6))
        }
    // Remembered, so the grid's items are not handed a new lambda on every recomposition.
    val openPin = remember { { pin: Pin -> onOpenPin(pin) } }
    val savePin = remember { { pin: Pin -> saveTarget = pin } }

    LaunchedEffect(Unit) {
        if (!state.started) state.refresh()
    }

    PebbleScrollAwayLayout(
        modifier = Modifier.fillMaxSize(),
        // The app root already pads by the system bars, so the header must not add them again.
        reachUnderStatusBar = false,
        header = {
            PebbleTopAppBar(
                title = "Pinit",
                actions = {
                    IconButton(onClick = { showViewSheet = true }) {
                        Icon(
                            imageVector = PebblifyIcons.Grid,
                            contentDescription = "View",
                            tint = pebble.muted,
                        )
                    }
                    IconButton(onClick = onOpenActivity) {
                        Icon(
                            imageVector = PebblifyIcons.CircleNotifications,
                            contentDescription = "Notifications",
                            tint = pebble.muted,
                        )
                    }
                    IconButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = PebblifyIcons.Search,
                            contentDescription = "Search",
                            tint = pebble.muted,
                        )
                    }
                },
            )
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(PebbleDim.card))
                        .background(pebble.card),
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemsIndexed(topics, key = { _, label -> label }) { index, label ->
                        PebbleChip(
                            label = label,
                            selected = topic == index,
                            onClick = {
                                topic = index
                                HomeFeedCache.topic = index
                                val wantsFollowing = label == "Following"
                                if (following != wantsFollowing) {
                                    following = wantsFollowing
                                    scope.launch { state.refresh() }
                                }
                                if (index > 0 && !wantsFollowing) onSearchTopic(label)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        },
    ) { topPadding ->
        // Pinterest's pull to refresh: dragging the feed down from the top asks for a fresh page.
        PullToRefreshBox(
            isRefreshing = state.loading && state.started && state.items.isNotEmpty(),
            onRefresh = { scope.launch { state.refresh() } },
            modifier = Modifier.fillMaxSize(),
        ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.items.isEmpty() && state.error != null -> {
                    ErrorBox(
                        message = state.error.orEmpty(),
                        onRetry = { scope.launch { state.refresh() } },
                        modifier = Modifier.padding(top = topPadding),
                    )
                }
                state.items.isEmpty() && state.loading -> LoadingBox(modifier = Modifier.padding(top = topPadding))
                state.items.isEmpty() -> {
                    EmptyBox(
                        title = "Your feed is empty",
                        message = "Search for something to start. Pins you save show up on the Saved tab.",
                        modifier = Modifier.padding(top = topPadding),
                    )
                }
                else -> {
                    // The grid fills the screen and pads its first row by the header's height, so
                    // pins slide under the header (and clear it when it scrolls away) instead of
                    // stopping at a hard edge below it.
                    val padding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topPadding,
                            // The bar floats over the page, so the last row needs room to clear it.
                            bottom = 8.dp + LocalNavClearance.current,
                        )
                    PinGridFor(
                        graph = graph,
                        pins = state.items,
                        onOpen = openPin,
                        onSave = savePin,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = padding,
                        footer = { FeedFooter(state = state, scope = scope) },
                        state = gridState,
                    )
                }
            }
        }
        }
    }

    if (showViewSheet) {
        ViewSheet(
            current = graph.pinView,
            onPick = {
                graph.choosePinView(it)
                showViewSheet = false
            },
            onDismiss = { showViewSheet = false },
        )
    }

    if (saveTarget != null) {
        SaveSheet(
            graph = graph,
            pin = saveTarget,
            onDismiss = { saveTarget = null },
            onSaved = {
                saveTarget = null
                Toast.makeText(context, "Saved to $it", Toast.LENGTH_SHORT).show()
            },
        )
    }
}

/** The view chooser the Home tab's button opens: the usual cards, or creative sticky notes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViewSheet(
    current: PinViewStyle,
    onPick: (PinViewStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = pebble.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp)) {
            PebbleSheetHeader(title = "View", onClose = onDismiss)
            PebbleNavRow(
                title = "Normal view",
                subtitle = "Pins as two columns of cards",
                trailing = {
                    if (current == PinViewStyle.NORMAL) {
                        Icon(PebblifyIcons.Check, null, tint = pebble.accent, modifier = Modifier.size(20.dp))
                    }
                },
                onClick = { onPick(PinViewStyle.NORMAL) },
            )
            PebbleNavRow(
                title = "Creative view",
                subtitle = "Pins as tilted sticky notes with tape",
                trailing = {
                    if (current == PinViewStyle.CREATIVE) {
                        Icon(PebblifyIcons.Check, null, tint = pebble.accent, modifier = Modifier.size(20.dp))
                    }
                },
                onClick = { onPick(PinViewStyle.CREATIVE) },
            )
        }
    }
}
