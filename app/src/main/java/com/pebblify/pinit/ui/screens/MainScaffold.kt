package com.pebblify.pinit.ui.screens

import com.pebblify.pinit.ui.pebble.PebblifyIcons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.Routes
import com.pebblify.pinit.ui.components.layout.navigation.PebbleNavBar
import com.pebblify.pinit.ui.components.layout.navigation.PebbleNavEntry
import com.pebblify.pinit.ui.pebble.PebblePage
import com.pebblify.pinit.ui.pebble.pebbleBackdropSource
import com.pebblify.pinit.ui.pebble.rememberPebbleBackdrop

/** The four tabs of the app, under PebbleTube's floating nav slab. */
@Composable
fun MainScaffold(graph: PinitGraph, navController: NavController) {
    var tab by rememberSaveable { mutableStateOf(0) }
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

    PebblePage {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth().pebbleBackdropSource(backdrop)) {
                when (tab) {
                    0 -> {
                        HomeScreen(
                            graph = graph,
                            onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                            onOpenSearch = { tab = 1 },
                            onSearchTopic = {
                                searchSeed = it
                                tab = 1
                            },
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
                        )
                    }
                }
            }
            PebbleNavBar(
                items = tabs,
                selectedIndex = tab,
                onSelect = { tab = it },
                backdrop = backdrop,
            )
        }
    }
}
