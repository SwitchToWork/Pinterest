package com.pebblify.pinit.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pebblify.pinit.PinitApplication
import com.pebblify.pinit.ui.screens.BoardScreen
import com.pebblify.pinit.ui.screens.LoginScreen
import com.pebblify.pinit.ui.screens.MainScaffold
import com.pebblify.pinit.ui.screens.PinDetailScreen
import com.pebblify.pinit.ui.screens.SettingsScreen
import com.pebblify.pinit.ui.screens.UserScreen
import com.pebblify.pinit.ui.theme.PinitTheme
import com.pebblify.pinit.ui.theme.ThemeChoice
import com.pebblify.pinit.ui.theme.pebble

/** Routes of the app. A board is `username/slug`, the way Pinterest writes it. */
object Routes {
    const val LOGIN = "login"
    const val MAIN = "main"
    const val SETTINGS = "settings"

    fun pin(id: String) = "pin/$id"

    fun board(username: String, slug: String) = "board/${Uri.encode(username)}/${Uri.encode(slug)}"

    fun user(username: String) = "user/${Uri.encode(username)}"
}

@Composable
fun PinitApp() {
    val context = LocalContext.current
    val graph = remember { (context.applicationContext as PinitApplication).graph }
    val systemDark = isSystemInDarkTheme()
    val choice = graph.themeChoice
    val dark =
        when (choice) {
            ThemeChoice.LIGHT -> false
            ThemeChoice.DARK, ThemeChoice.PITCH_BLACK -> true
            ThemeChoice.SYSTEM -> systemDark
        }

    PinitTheme(darkTheme = dark, pitchBlack = choice == ThemeChoice.PITCH_BLACK) {
        val navController = rememberNavController()
        NavHost(
            navController = navController,
            startDestination = if (graph.loggedIn) Routes.MAIN else Routes.LOGIN,
        ) {
            composable(Routes.LOGIN) {
                LoginScreen(
                    graph = graph,
                    onSignedIn = {
                        navController.navigate(Routes.MAIN) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    },
                )
            }
            composable(Routes.MAIN) {
                MainScaffold(graph = graph, navController = navController)
            }
            composable("pin/{pinId}") { entry ->
                val pinId = entry.arguments?.getString("pinId").orEmpty()
                PinDetailScreen(
                    graph = graph,
                    pinId = pinId,
                    onBack = { navController.popBackStack() },
                    onOpenPin = { navController.navigate(Routes.pin(it)) },
                    onOpenUser = { navController.navigate(Routes.user(it)) },
                )
            }
            composable("board/{username}/{slug}") { entry ->
                val username = entry.arguments?.getString("username").orEmpty()
                val slug = entry.arguments?.getString("slug").orEmpty()
                BoardScreen(
                    graph = graph,
                    username = username,
                    slug = slug,
                    onBack = { navController.popBackStack() },
                    onOpenPin = { navController.navigate(Routes.pin(it)) },
                )
            }
            composable("user/{username}") { entry ->
                val username = entry.arguments?.getString("username").orEmpty()
                UserScreen(
                    graph = graph,
                    username = username,
                    onBack = { navController.popBackStack() },
                    onOpenBoard = { navController.navigate(Routes.board(it.ownerUsername, it.slug)) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    graph = graph,
                    onBack = { navController.popBackStack() },
                    onSignedOut = {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                )
            }
        }
    }
}

/** A bare page ground, so every screen starts on the same wash. */
@Composable
fun PinitPage(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier = modifier.fillMaxSize().background(pebble.bg)) { content() }
}
