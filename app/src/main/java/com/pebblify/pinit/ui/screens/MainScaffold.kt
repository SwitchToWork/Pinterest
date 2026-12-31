package com.pebblify.pinit.ui.screens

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
                CreatePinScreen(graph = graph)
            }
            3 -> {
                NotificationsScreen(
                    graph = graph,
                    onOpenPin = { navController.navigate(Routes.pin(it)) },
                )
            }
            else -> {
                ProfileScreen(
                    graph = graph,
                    onOpenBoard = { navController.navigate(Routes.board(it.ownerUsername, it.slug)) },
                    onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenSaved = { navController.navigate(Routes.SAVED) },
                    onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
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
            Box(modifier = Modifier.fillMaxSize()) {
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
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                    NavStyle.PEBBLIFY -> {
                        PebblifyNavBar(
                            items = tabs,
                            selectedIndex = tab,
                            onSelect = chooseTab,
                            backdrop = backdrop,
                            labels = graph.navLabels,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                    NavStyle.STANDARD -> {
                        PebbleNavBar(
                            items = tabs,
                            selectedIndex = tab,
                            onSelect = chooseTab,
                            backdrop = backdrop,
                            labels = graph.navLabels,
                            modifier = Modifier.align(Alignment.BottomCenter),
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
