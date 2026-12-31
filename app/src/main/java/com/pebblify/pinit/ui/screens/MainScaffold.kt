package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.Routes
import com.pebblify.pinit.ui.theme.PebbleType
import com.pebblify.pinit.ui.theme.pebble

private data class PinitTab(val label: String, val icon: ImageVector)

private val TABS =
    listOf(
        PinitTab("Home", Icons.Rounded.Home),
        PinitTab("Search", Icons.Rounded.Search),
        PinitTab("Saved", Icons.Rounded.Bookmark),
        PinitTab("Profile", Icons.Rounded.Person),
    )

/** The four tabs of the app, under one bottom bar. */
@Composable
fun MainScaffold(graph: PinitGraph, navController: NavController) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val pal = pebble

    Scaffold(
        containerColor = pal.bg,
        bottomBar = {
            NavigationBar(containerColor = pal.card) {
                TABS.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(imageVector = item.icon, contentDescription = item.label) },
                        label = { Text(text = item.label, style = PebbleType.tab) },
                        colors =
                            NavigationBarItemDefaults.colors(
                                selectedIconColor = pal.accent,
                                selectedTextColor = pal.accent,
                                indicatorColor = pal.soft,
                                unselectedIconColor = pal.muted,
                                unselectedTextColor = pal.muted,
                            ),
                    )
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> {
                    HomeScreen(
                        graph = graph,
                        onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                        onOpenSearch = { tab = 1 },
                    )
                }
                1 -> {
                    SearchScreen(
                        graph = graph,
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
    }
}
