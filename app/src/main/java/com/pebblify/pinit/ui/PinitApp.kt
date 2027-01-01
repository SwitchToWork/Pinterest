package com.pebblify.pinit.ui

import com.pebblify.pinit.ui.taste.TasteScreen
import com.pebblify.pinit.ui.screens.LocalBoardScreen
import com.pebblify.pinit.ui.screens.LocalSavedScreen
import com.pebblify.pinit.ui.screens.onboarding.OnboardingScreen
import com.pebblify.pinit.ui.screens.AccountScreen
import com.pebblify.pinit.ui.pebble.PebblePage
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.pebblify.pinit.ui.components.SignInPrompt
import com.pebblify.pinit.ui.motion.AppMotion
import com.pebblify.pinit.ui.motion.PinitMotion
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pebblify.pinit.PinitApplication
import com.pebblify.pinit.ui.screens.BoardScreen
import com.pebblify.pinit.ui.screens.LoginScreen
import com.pebblify.pinit.ui.screens.MainScaffold
import com.pebblify.pinit.ui.screens.PinDetailScreen
import com.pebblify.pinit.ui.screens.AppearanceScreen
import com.pebblify.pinit.ui.screens.AppIconScreen
import com.pebblify.pinit.ui.screens.CollageScreen
import com.pebblify.pinit.ui.screens.EditProfileScreen
import com.pebblify.pinit.ui.screens.CreateBoardScreen
import com.pebblify.pinit.ui.screens.DownloadsScreen
import com.pebblify.pinit.ui.screens.PeopleScreen
import com.pebblify.pinit.ui.screens.SavedScreen
import com.pebblify.pinit.ui.screens.about.AboutScreen
import com.pebblify.pinit.ui.screens.about.DiagnosticsScreen
import com.pebblify.pinit.ui.screens.about.ShapesScreen
import com.pebblify.pinit.ui.screens.about.FeatureRequestsScreen
import com.pebblify.pinit.ui.screens.about.HallOfFameScreen
import com.pebblify.pinit.ui.screens.about.UpdateScreen
import com.pebblify.pinit.ui.screens.about.WhatsNewScreen
import com.pebblify.pinit.ui.screens.SettingsScreen
import com.pebblify.pinit.ui.screens.UserScreen
import com.pebblify.pinit.ui.theme.PinitTheme
import com.pebblify.pinit.ui.theme.NavigationMotion
import com.pebblify.pinit.ui.theme.fontFamilyFor
import com.pebblify.pinit.ui.theme.ThemeMode
import com.pebblify.pinit.ui.pebble.pebble

/** Routes of the app. A board is `username/slug`, the way Pinterest writes it. */
object Routes {
    const val LOGIN = "login"
    const val MAIN = "main"
    const val SETTINGS = "settings"
    const val SAVED = "saved"
    const val ABOUT = "about"
    const val DOWNLOADS = "downloads"
    const val APPEARANCE = "appearance"
    const val WHATS_NEW = "whats_new"
    const val HALL_OF_FAME = "hall_of_fame"
    const val FEATURE_REQUESTS = "feature_requests"
    const val UPDATE = "update"
    const val DIAGNOSTICS = "diagnostics"
    const val SHAPES = "shapes"
    const val APP_ICON = "app-icon"
    const val EDIT_PROFILE = "edit-profile"
    const val ACCOUNT = "account"
    const val ONBOARDING = "onboarding"
    const val TASTE = "taste"
    const val COLLAGE = "collage"
    const val CREATE_BOARD = "create-board"

    fun people(username: String, followers: Boolean): String = "people/$username/${if (followers) 1 else 0}"

    fun pin(id: String) = "pin/$id"

    fun board(username: String, slug: String) = "board/${Uri.encode(username)}/${Uri.encode(slug)}"

    fun user(username: String) = "user/${Uri.encode(username)}"
}

@Composable
fun PinitApp() {
    val context = LocalContext.current
    val graph = remember { (context.applicationContext as PinitApplication).graph }
    val systemDark = isSystemInDarkTheme()
    val mode = graph.themeMode
    val dark =
        when (mode) {
            ThemeMode.LIGHT, ThemeMode.CREAM_LIGHT -> false
            ThemeMode.SYSTEM -> systemDark
            else -> true
        }
    val fontFamily = fontFamilyFor(graph.fontChoice)

    // Mochy's animation speed: one number every spec in the app reads as it builds.
    AppMotion.speed = graph.animSpeed

    PinitTheme(mode = mode, systemDark = systemDark, fontFamily = fontFamily) {
        // MainActivity draws edge to edge, so every page has to be pushed clear of the status bar,
        // the gesture bar and the keyboard. One padding here does all of them, and consuming it
        // stops the Scaffold inside from adding the same insets a second time.
        val view = LocalView.current
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }

        val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    var guestBootstrap by remember { mutableStateOf(!graph.loggedIn) }
    LaunchedEffect(guestBootstrap) {
        if (guestBootstrap && !graph.loggedIn) {
            runCatching { graph.client.bootstrap() }
            guestBootstrap = false
        }
    }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(pebble.bg)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .consumeWindowInsets(WindowInsets.safeDrawing),
        ) {
            NavHost(
                navController = navController,
                startDestination =
                    when {
                        !graph.onboarded -> Routes.ONBOARDING
                        graph.loggedIn || graph.guest -> Routes.MAIN
                        else -> Routes.LOGIN
                    },
                // PebbleTube's page motion: a page slides in over the one it came from, which
                // drifts a quarter of the way out underneath; going back is the same slide in
                // reverse. Critically damped, about 250 ms — never a shrink to the middle.
                enterTransition = {
                    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, PinitMotion.NavSlide)
                },
                exitTransition = {
                    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, PinitMotion.NavSlide) {
                        it / UNDERNEATH_SHARE
                    }
                },
                popEnterTransition = {
                    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, PinitMotion.NavSlide) {
                        it / UNDERNEATH_SHARE
                    }
                },
                popExitTransition = {
                    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, PinitMotion.NavSlide)
                },
                // A back gesture seeks these by its progress, so they run on one linear duration and
                // follow the finger: the page slides back out the way it came in. Without them the
                // system's own back animation shrinks the page to the middle of the screen.
                predictivePopEnterTransition = {
                    slideIntoContainer(
                        AnimatedContentTransitionScope.SlideDirection.End,
                        tween(PREDICTIVE_BACK_MS, easing = LinearEasing),
                    ) { it / UNDERNEATH_SHARE }
                },
                predictivePopExitTransition = {
                    slideOutOfContainer(
                        AnimatedContentTransitionScope.SlideDirection.End,
                        tween(PREDICTIVE_BACK_MS, easing = LinearEasing),
                    )
                },
            ) {
                composable(Routes.ONBOARDING) {
                    PebblePage {
                        OnboardingScreen(
                            onFinish = {
                                graph.finishOnboarding()
                                navController.navigate(Routes.MAIN) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            },
                            onWithAccount = {
                                graph.finishOnboarding()
                                navController.navigate(Routes.LOGIN) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            },
                            onInterests = { topics -> graph.chooseInterests(topics) },
                            onWithoutAccount = {
                                graph.finishOnboarding()
                                graph.browseAsGuest()
                                guestBootstrap = true
                                navController.navigate(Routes.MAIN) {
                                    popUpTo(Routes.ONBOARDING) { inclusive = true }
                                }
                            },
                        )
                    }
                }
                composable(Routes.LOGIN) {
                    PebblePage {
                    LoginScreen(
                        graph = graph,
                        onSignedIn = {
                            graph.leaveGuest()
                            navController.navigate(Routes.MAIN) {
                                popUpTo(Routes.LOGIN) { inclusive = true }
                            }
                        },
                        onBrowseAsGuest = {
                            graph.browseAsGuest()
                            // The public endpoints still want the page's csrf cookie.
                            guestBootstrap = true
                            navController.navigate(Routes.MAIN) {
                                popUpTo(Routes.LOGIN) { inclusive = true }
                            }
                        },
                    )
                
                    }
                }
                composable(Routes.MAIN) {
                    PebblePage {
                    MainScaffold(graph = graph, navController = navController)
                
                    }
                }
                composable("pin/{pinId}") { entry ->
                    PebblePage {
                    val pinId = entry.arguments?.getString("pinId").orEmpty()
                    PinDetailScreen(
                        graph = graph,
                        pinId = pinId,
                        onBack = { navController.popBackStack() },
                        onOpenPin = { navController.navigate(Routes.pin(it)) },
                        onOpenUser = { navController.navigate(Routes.user(it)) },
                    )
                
                    }
                }
                composable("local-board/{boardId}") { entry ->
                    PebblePage {
                        val boardId = entry.arguments?.getString("boardId").orEmpty()
                        LocalBoardScreen(
                            graph = graph,
                            boardId = boardId,
                            onBack = { navController.popBackStack() },
                            onOpenPin = { navController.navigate(Routes.pin(it)) },
                        )
                    }
                }
                composable("board/{username}/{slug}") { entry ->
                    PebblePage {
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
                }
                composable("user/{username}") { entry ->
                    PebblePage {
                    val username = entry.arguments?.getString("username").orEmpty()
                    UserScreen(
                        graph = graph,
                        username = username,
                        onBack = { navController.popBackStack() },
                        onOpenBoard = { navController.navigate(Routes.board(it.ownerUsername, it.slug)) },
                        onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                        onOpenPeople = { followers -> navController.navigate(Routes.people(username, followers)) },
                    )
                
                    }
                }
                composable(Routes.SAVED) {
                    PebblePage {
                    if (!graph.loggedIn) {
                        LocalSavedScreen(
                            graph = graph,
                            onBack = { navController.popBackStack() },
                            onOpenPin = { navController.navigate(Routes.pin(it)) },
                            onOpenBoard = { navController.navigate("local-board/$it") },
                        )
                    } else
                    SavedScreen(
                        graph = graph,
                        onBack = { navController.popBackStack() },
                        onOpenBoard = { navController.navigate(Routes.board(it.ownerUsername, it.slug)) },
                        onOpenPin = { navController.navigate(Routes.pin(it.id)) },
                    )
                
                    }
                }
                composable(Routes.DOWNLOADS) {
                    PebblePage { DownloadsScreen(onBack = { navController.popBackStack() }, graph = graph) 
                    }
                }
                composable(Routes.APPEARANCE) {
                    PebblePage {
                    AppearanceScreen(
                        graph = graph,
                        onBack = { navController.popBackStack() },
                        onOpenShapes = { navController.navigate(Routes.SHAPES) },
                    )
                
                    }
                }
                composable(Routes.ABOUT) {
                    PebblePage {
                    AboutScreen(
                        onBack = { navController.popBackStack() },
                        onOpenWhatsNew = { navController.navigate(Routes.WHATS_NEW) },
                        onOpenHallOfFame = { navController.navigate(Routes.HALL_OF_FAME) },
                        onOpenFeatureRequests = { navController.navigate(Routes.FEATURE_REQUESTS) },
                        onOpenUpdate = { navController.navigate(Routes.UPDATE) },
                        onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                    )
                
                    }
                }
                composable(Routes.WHATS_NEW) {
                    PebblePage { WhatsNewScreen(
                        graph = graph,
                        onBack = { navController.popBackStack() },
                        onOpenAccount = { navController.navigate(Routes.ACCOUNT) },
                        onOpenHallOfFame = { navController.navigate(Routes.HALL_OF_FAME) },
                        onOpenFeatureRequests = { navController.navigate(Routes.FEATURE_REQUESTS) },
                    ) 
                    }
                }
                composable(Routes.HALL_OF_FAME) {
                    PebblePage { HallOfFameScreen(onBack = { navController.popBackStack() }) 
                    }
                }
                composable(Routes.FEATURE_REQUESTS) {
                    PebblePage { FeatureRequestsScreen(onBack = { navController.popBackStack() }) 
                    }
                }
                composable(Routes.UPDATE) {
                    PebblePage { UpdateScreen(onBack = { navController.popBackStack() }) 
                    }
                }
                composable(Routes.SHAPES) {
                    PebblePage { ShapesScreen(onBack = { navController.popBackStack() }) 
                    }
                }
                composable(Routes.APP_ICON) {
                    PebblePage { AppIconScreen(onBack = { navController.popBackStack() }) 
                    }
                }
                composable(Routes.ACCOUNT) {
                    PebblePage {
                    AccountScreen(
                        graph = graph,
                        onBack = { navController.popBackStack() },
                        onOpenProfile = {
                            navController.navigate(Routes.MAIN) { popUpTo(Routes.MAIN) { inclusive = true } }
                        },
                        onOpenEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                        onSignInAgain = { navController.navigate(Routes.LOGIN) },
                        onSignedOut = {
                            navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                        },
                    )
                    }
                }
                composable(Routes.EDIT_PROFILE) {
                    PebblePage {
                    EditProfileScreen(graph = graph, onBack = { navController.popBackStack() })
                
                    }
                }
                composable(Routes.COLLAGE) {
                    PebblePage {
                    CollageScreen(graph = graph, onBack = { navController.popBackStack() })
                
                    }
                }
                composable(Routes.CREATE_BOARD) {
                    PebblePage {
                    CreateBoardScreen(graph = graph, onBack = { navController.popBackStack() })
                
                    }
                }
                composable("people/{username}/{followers}") { entry ->
                    PebblePage {
                    val username = entry.arguments?.getString("username").orEmpty()
                    val followers = entry.arguments?.getString("followers") == "1"
                    PeopleScreen(
                        graph = graph,
                        username = username,
                        followers = followers,
                        onBack = { navController.popBackStack() },
                        onOpenUser = { navController.navigate(Routes.user(it)) },
                    )
                
                    }
                }
                composable(Routes.DIAGNOSTICS) {
                    PebblePage {
                    DiagnosticsScreen(graph = graph, onBack = { navController.popBackStack() })
                
                    }
                }
                composable(Routes.TASTE) {
                    PebblePage { TasteScreen(graph = graph, onBack = { navController.popBackStack() }) }
                }
                composable(Routes.SETTINGS) {
                    PebblePage {
                    SettingsScreen(
                        graph = graph,
                        onBack = { navController.popBackStack() },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                        onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
                        onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                        onOpenAppIcon = { navController.navigate(Routes.APP_ICON) },
                        onOpenAccount = { navController.navigate(Routes.ACCOUNT) },
                        onOpenTaste = { navController.navigate(Routes.TASTE) },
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
    }
}

/** The Activity behind a (possibly wrapped) Compose context. */
private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/** How much of the page underneath stays in place while a page slides over it: a quarter. */
private const val UNDERNEATH_SHARE = 4

/** The back gesture's slide, matched to how long a full swipe takes to settle. */
private const val PREDICTIVE_BACK_MS = 300
