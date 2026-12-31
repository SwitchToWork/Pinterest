package com.pebblify.pinit.ui.screens

import com.pebblify.pinit.ui.components.layout.navigation.PebbleMotionFloatingNavBar
import com.pebblify.pinit.ui.SharedIntoPinit
import com.pebblify.pinit.ui.components.SignInPrompt
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.LocalNavClearance
import androidx.compose.ui.Alignment
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.navigation.NavController
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.NavStyle
import com.pebblify.pinit.ui.Routes
import com.pebblify.pinit.ui.components.layout.navigation.PebbleFloatingNavBar
import com.pebblify.pinit.ui.components.layout.navigation.PebbleNavBar
import com.pebblify.pinit.ui.components.layout.navigation.PebbleNavEntry
import com.pebblify.pinit.ui.components.layout.navigation.PebbleNavRail
import com.pebblify.pinit.ui.components.layout.navigation.PebbleMotionNavBar
import com.pebblify.pinit.ui.components.layout.navigation.PebblifyNavBar
import com.pebblify.pinit.ui.pebble.PebblePage
import com.pebblify.pinit.ui.theme.NavigationMotion
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebbleBackdropSource
import com.pebblify.pinit.ui.pebble.rememberPebbleBackdrop

/**
 * The five tabs of the app. Navigation is PebbleTube's: the standard slab or the floating pill
 * at the bottom, and a rail down the left edge on a window wide enough to hold it.
 */
@Composable
fun MainScaffold(graph: PinitGraph, navController: NavController) {
    var tab by rememberSaveable { mutableStateOf(0) }

    // A link shared into Pinit opens the Create tab, with the link already in its fields.
    LaunchedEffect(SharedIntoPinit.pending) {
        if (SharedIntoPinit.pending != null) tab = 2
    }
    // The plus tab does not switch pages: it opens Pinterest's "Start creating now" sheet over
    // whatever is on screen, and the chosen option opens its own screen.
    var showCreate by remember { mutableStateOf(false) }
    var searchSeed by rememberSaveable { mutableStateOf("") }
    val tabs =
        remember {
            listOf(
                PebbleNavEntry(PebblifyIcons.Home, "Home"),
                PebbleNavEntry(PebblifyIcons.Search, "Search"),
                PebbleNavEntry(PebblifyIcons.Add, "Create"),
                PebbleNavEntry(PebblifyIcons.CircleNotifications, "Activity"),
                PebbleNavEntry(PebblifyIcons.Person, "Profile"),
            )
        }

    // The page is recorded so the bar can blur what is actually behind it, exactly as PebbleTube does.
    val backdrop = rememberPebbleBackdrop()
    val navScroll = remember { NavBarScrollState() }
    val scrollConnection =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source == NestedScrollSource.Drag) navScroll.onScroll(available.y)
                    return Offset.Zero
                }
            }
        }
    val hideDistance = with(LocalDensity.current) { 110.dp.toPx() }
    val barOffset by animateFloatAsState(
        targetValue = if (navScroll.hidden) hideDistance else 0f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
        label = "navBarHide",
    )
    // A tab change always brings the bar back.
    LaunchedEffect(tab) { navScroll.show() }
    val wide = LocalConfiguration.current.screenWidthDp >= 600

    @Composable
    fun TabContent(current: Int) {
        when (current) {
            0 -> {
                HomeScreen(
                    graph = graph,
                    onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                    onOpenSearch = { tab = 1 },
                    onSearchTopic = {
                        searchSeed = it
                        tab = 1
                    },
                    onOpenActivity = { tab = 3 },
                )
            }
            1 -> {
                SearchScreen(
                    graph = graph,
                    seed = searchSeed,
                    onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                    onOpenBoard = { navController.navigate(Routes.board(it.ownerUsername, it.slug)) },
                    onOpenUser = { navController.navigate(Routes.user(it.username)) },
                )
            }
            2 -> {
                if (graph.loggedIn) {
                    CreatePinScreen(graph = graph)
                } else {
                    SignInPrompt(
                        title = "Create a Pin",
                        message = "Sign in to upload a photo or a link and put it on a board.",
                        onSignIn = { navController.navigate(Routes.LOGIN) },
                    )
                }
            }
            3 -> {
                if (graph.loggedIn) {
                    NotificationsScreen(
                        graph = graph,
                        onOpenPin = { navController.navigate(Routes.pin(it)) },
                    )
                } else {
                    LocalActivityScreen(
                        graph = graph,
                        onOpenPin = { navController.navigate(Routes.pin(it)) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onSignIn = { navController.navigate(Routes.LOGIN) },
                    )
                }
            }
            else -> if (!graph.loggedIn) {
                // Signed out the profile is a local account: what is saved, liked and followed on
                // this device, with signing in offered at the foot rather than demanded.
                LocalProfileScreen(
                    graph = graph,
                    onOpenPin = { navController.navigate(Routes.pin(it)) },
                    onOpenBoard = { navController.navigate("local-board/$it") },
                    onOpenSaved = { navController.navigate(Routes.SAVED) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onSignIn = { navController.navigate(Routes.LOGIN) },
                )
            } else {
                ProfileScreen(
                    graph = graph,
                    onOpenBoard = { navController.navigate(Routes.board(it.ownerUsername, it.slug)) },
                    onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenSaved = { navController.navigate(Routes.SAVED) },
                    onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
                    onOpenEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                    onOpenPeople = { followers ->
                        navController.navigate(Routes.people(graph.session.username, followers))
                    },
                )
            }
        }
    }

    val chooseTab: (Int) -> Unit = { index ->
        if (index == 2) showCreate = true else tab = index
    }

    PebblePage {
        if (wide) {
            Row(modifier = Modifier.fillMaxSize()) {
                PebbleNavRail(
                    items = tabs,
                    selectedIndex = tab,
                    onSelect = chooseTab,
                    labels = graph.navLabels,
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight().pebbleBackdropSource(backdrop)) {
                    TabSwitcher(tab) { TabContent(it) }
                }
            }
        } else {
            // The bar floats over the page rather than sitting in a column under it: the page keeps
            // its full height and runs behind the glass, and the bar blurs what is really there.
            Box(modifier = Modifier.fillMaxSize().nestedScroll(scrollConnection)) {
                Box(modifier = Modifier.fillMaxSize().pebbleBackdropSource(backdrop)) {
                    CompositionLocalProvider(LocalNavClearance provides PebbleDim.navClearance) {
                        TabSwitcher(tab) { TabContent(it) }
                    }
                }
                when (graph.navStyle) {
                    NavStyle.FLOATING -> {
                        PebbleFloatingNavBar(
                            items = tabs,
                            selectedIndex = tab,
                            onSelect = chooseTab,
                            backdrop = backdrop,
                            labels = graph.navLabels,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset { IntOffset(0, barOffset.roundToInt()) },
                        )
                    }
                    NavStyle.MOTION_FLOATING -> {
                        PebbleMotionFloatingNavBar(
                            items = tabs,
                            selectedIndex = tab,
                            onSelect = chooseTab,
                            backdrop = backdrop,
                            labels = graph.navLabels,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset { IntOffset(0, barOffset.roundToInt()) },
                        )
                    }
                    NavStyle.MOTION -> {
                        PebbleMotionNavBar(
                            items = tabs,
                            selectedIndex = tab,
                            onSelect = chooseTab,
                            backdrop = backdrop,
                            labels = graph.navLabels,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset { IntOffset(0, barOffset.roundToInt()) },
                        )
                    }
                    NavStyle.PEBBLIFY -> {
                        PebblifyNavBar(
                            items = tabs,
                            selectedIndex = tab,
                            onSelect = chooseTab,
                            backdrop = backdrop,
                            labels = graph.navLabels,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset { IntOffset(0, barOffset.roundToInt()) },
                        )
                    }
                    NavStyle.STANDARD -> {
                        PebbleNavBar(
                            items = tabs,
                            selectedIndex = tab,
                            onSelect = chooseTab,
                            backdrop = backdrop,
                            labels = graph.navLabels,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .offset { IntOffset(0, barOffset.roundToInt()) },
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateSheet(
            onDismiss = { showCreate = false },
            onPin = {
                showCreate = false
                tab = 2
            },
            onCollage = {
                showCreate = false
                navController.navigate(Routes.COLLAGE)
            },
            onBoard = {
                showCreate = false
                navController.navigate(Routes.CREATE_BOARD)
            },
        )
    }
}

/**
 * PebbleTube's fade-through between top-level tabs: the tab leaving fades out in the first
 * 30% of the 300 ms, and the one arriving comes in over the rest.
 */
@Composable
private fun TabSwitcher(
    tab: Int,
    content: @Composable (Int) -> Unit,
) {
    AnimatedContent(
        targetState = tab,
        transitionSpec = {
            fadeIn(NavigationMotion.TabFadeIn) togetherWith fadeOut(NavigationMotion.TabFadeOut)
        },
        label = "tab",
    ) { current ->
        content(current)
    }
}

/**
 * Hides the navigation bar while a page scrolls down and brings it back as soon as the page is
 * pulled up again. Travel is accumulated in one direction, so a finger wobble cannot flip the bar
 * back and forth; a change of direction starts a fresh count.
 */
private class NavBarScrollState {
    var hidden by mutableStateOf(false)
        private set
    private var travel = 0f

    fun onScroll(dy: Float) {
        if (dy == 0f) return
        // Already hidden and still going down, or shown and still going up: nothing to count.
        if ((dy < 0f) == hidden) {
            travel = 0f
            return
        }
        travel += dy
        if (!hidden && travel < -HIDE_AFTER_PX) {
            hidden = true
            travel = 0f
        } else if (hidden && travel > SHOW_AFTER_PX) {
            hidden = false
            travel = 0f
        }
    }

    fun show() {
        hidden = false
        travel = 0f
    }
}

/** How far a downward scroll must run before the bar leaves, and how far up before it returns. */
private const val HIDE_AFTER_PX = 120f
private const val SHOW_AFTER_PX = 64f
