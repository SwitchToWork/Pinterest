package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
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
import com.pebblify.pinit.ui.pebble.PebbleNavBar
import com.pebblify.pinit.ui.pebble.PebbleNavEntry
import com.pebblify.pinit.ui.pebble.PebblePage

/** The four tabs of the app, under PebbleTube's floating nav slab. */
@Composable
fun MainScaffold(graph: PinitGraph, navController: NavController) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var searchSeed by rememberSaveable { mutableStateOf("") }
    val tabs =
        remember {
            listOf(
                PebbleNavEntry(Icons.Rounded.Home, "Home"),
                PebbleNavEntry(Icons.Rounded.Search, "Search"),
                PebbleNavEntry(Icons.Rounded.Bookmark, "Saved"),
                PebbleNavEntry(Icons.Rounded.Person, "Profile"),
            )
        }

    PebblePage {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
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
                        SavedScreen(
                            graph = graph,
                            onOpenBoard = { navController.navigate(Routes.board(it.ownerUsername, it.slug)) },
                            onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                        )
                    }
                    else -> {
                        ProfileScreen(
                            graph = graph,
                            onOpenBoard = { navController.navigate(Routes.board(it.ownerUsername, it.slug)) },
                            onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        )
                    }
                }
            }
            PebbleNavBar(
                items = tabs,
                selectedIndex = tab,
                onSelect = { tab = it },
            )
        }
    }
}
