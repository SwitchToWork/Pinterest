@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.pebblify.pinit.ui.screens.onboarding

import com.pebblify.pinit.ui.components.shared.PebbleChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import com.pebblify.pinit.ui.motion.PinitMotion
import com.pebblify.pinit.ui.motion.curvedTween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.pebblify.pinit.R
import com.pebblify.pinit.platform.AppIconController
import com.pebblify.pinit.ui.AppIcons
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.components.shared.drawMorph
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import com.pebblify.pinit.ui.screens.about.TELEGRAM_CHANNEL
import com.pebblify.pinit.ui.screens.about.TELEGRAM_CHANNEL_URL
import com.pebblify.pinit.ui.screens.about.TELEGRAM_GROUP
import com.pebblify.pinit.ui.screens.about.TELEGRAM_GROUP_URL
import com.pebblify.pinit.ui.screens.about.TelegramChannelCard
import androidx.compose.ui.platform.LocalContext

/**
 * The setup steps in order, PebbleTube's: welcome, the interests cloud, the developer, all set —
 * and Pinit's own account choice last, where the action decides where the app opens.
 */
enum class SetupStep { WELCOME, INTERESTS, DEVELOPER, READY, ACCOUNT }

/** The fewest topics the interests page lets you continue with, as PebbleTube counts it. */
private const val MIN_TOPICS = 3

/** Pinterest's categories and the topics under them, for the interests page. */
private val PINTEREST_CATEGORIES: List<Pair<String, List<String>>> =
    listOf(
        "Home" to listOf("Home decor", "Interior design", "Bedroom ideas", "Kitchen", "Plants", "Small spaces"),
        "Food" to listOf("Recipes", "Desserts", "Healthy eating", "Coffee", "Baking", "Street food"),
        "Style" to listOf("Outfits", "Streetwear", "Accessories", "Hair", "Nails", "Sneakers"),
        "Travel" to listOf("Travel", "Beaches", "Mountains", "City breaks", "Road trips", "Hidden gems"),
        "Creative" to listOf("Art", "Drawing", "Photography", "DIY", "Crafts", "Tattoos"),
        "Life" to listOf("Quotes", "Motivation", "Fitness", "Wellness", "Books", "Wallpapers"),
    )

private const val DEV_GITHUB = "https://github.com/SwitchToWork"
private const val DEV_REPO = "https://github.com/SwitchToWork/Pinterest"
private const val DEV_AVATAR = "https://github.com/SwitchToWork.png?size=144"
private val DEV_STACK = listOf("Kotlin", "Compose", "Gradle", "XML")

private val HeroSize = 132.dp
private val PortraitSize = 180.dp

private fun shapeOf(step: SetupStep): androidx.graphics.shapes.RoundedPolygon =
    when (step) {
        SetupStep.WELCOME -> MaterialShapes.SoftBurst
        SetupStep.INTERESTS -> MaterialShapes.Clover4Leaf
        SetupStep.DEVELOPER -> MaterialShapes.Cookie12Sided
        SetupStep.READY -> MaterialShapes.SoftBurst
        SetupStep.ACCOUNT -> MaterialShapes.Cookie6Sided
    }.normalized()

/**
 * Pinit's setup, built the way PebbleTube's is: one big statement per page, the hero shape that
 * morphs from step to step with the app's mark inside it, and one big action at the foot.
 *
 * The account page is Pinit's own: with an account goes to the Pinterest sign-in, without one
 * opens the app as a guest.
 */
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    onWithAccount: () -> Unit,
    onWithoutAccount: () -> Unit,
    onInterests: (Set<String>) -> Unit = {},
) {
    var step by remember { mutableStateOf(SetupStep.WELCOME) }
    var previous by remember { mutableStateOf(SetupStep.WELCOME) }
    var chosen by remember { mutableStateOf(setOf<String>()) }

    fun go(next: SetupStep) {
        previous = step
        step = next
    }

    Column(
        modifier = Modifier.fillMaxSize().background(pebble.bg),
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                // The app's Pages curve, the same one a pushed page slides on, and the fades on the
                // Fades curve, so the setup steps obey the motion-speed setting too.
                (slideInHorizontally(PinitMotion.NavSlide) { if (forward) it / 4 else -it / 4 } + fadeIn(curvedTween(280))) togetherWith
                    (slideOutHorizontally(PinitMotion.NavSlide) { if (forward) -it / 4 else it / 4 } + fadeOut(curvedTween(200)))
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "setupStep",
        ) { current ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(24.dp))
                Hero(step = current, fromStep = previous)
                Spacer(Modifier.height(26.dp))
                when (current) {
                    SetupStep.WELCOME -> WelcomePage()
                    SetupStep.INTERESTS -> InterestsPage(chosen, onToggle = { topic ->
                        chosen = if (topic in chosen) chosen - topic else chosen + topic
                    })
                    SetupStep.DEVELOPER -> DeveloperPage()
                    SetupStep.READY -> ReadyPage(chosen)
                    SetupStep.ACCOUNT -> AccountPage()
                }
            }
        }

        // The foot: PebbleTube's one big action, full width.
        when (step) {
            SetupStep.WELCOME -> {
                PebbleActionButton(
                    text = "Get started",
                    onClick = { go(SetupStep.INTERESTS) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }

            SetupStep.INTERESTS -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text =
                            if (chosen.size >= MIN_TOPICS) {
                                "${chosen.size} picked"
                            } else {
                                "${MIN_TOPICS - chosen.size} more to go"
                            },
                        style = PebbleType.caption,
                        color = pebble.muted,
                    )
                    Spacer(Modifier.height(8.dp))
                    PebbleActionButton(
                        text = "Continue",
                        enabled = chosen.size >= MIN_TOPICS,
                        onClick = {
                            onInterests(chosen)
                            go(SetupStep.DEVELOPER)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SetupStep.ACCOUNT -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PebbleActionButton(
                        text = "Use with an account",
                        leading = PebblifyIcons.Person,
                        onClick = onWithAccount,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PebbleActionButton(
                        text = "Use without an account",
                        leading = PebblifyIcons.Globe,
                        tonal = true,
                        onClick = onWithoutAccount,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SetupStep.DEVELOPER -> {
                PebbleActionButton(
                    text = "Continue",
                    onClick = { go(SetupStep.READY) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }

            SetupStep.READY -> {
                PebbleActionButton(
                    text = "Start pinning",
                    leading = PebblifyIcons.Check,
                    onClick = { go(SetupStep.ACCOUNT) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
        }
    }
}

/** The step's shape, morphing from the one before it, with the app's mark or the portrait inside. */
@Composable
private fun Hero(step: SetupStep, fromStep: SetupStep) {
    val context = LocalContext.current
    val iconController = remember { AppIconController(context) }
    val chosen =
        remember { AppIcons.ALL.firstOrNull { it.suffix == iconController.activeSuffix() } ?: AppIcons.ALL.first() }
    val entry = remember { Animatable(0f) }
    val heroFill = pebble.soft
    val morph = remember(step, fromStep) { Morph(shapeOf(fromStep), shapeOf(step)) }
    val path = remember { Path() }

    // One shape turning into the next is the app's Morph curve.
    LaunchedEffect(step) { entry.animateTo(1f, PinitMotion.Morph) }

    Box(
        modifier =
            Modifier
                .size(HeroSize)
                .graphicsLayer {
                    val scale = 0.86f + 0.14f * entry.value
                    scaleX = scale
                    scaleY = scale
                },
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            drawMorph(
                morph = morph,
                progress = entry.value,
                path = path,
                center = center,
                extent = size.minDimension,
                degrees = -45f * (1f - entry.value),
                color = heroFill,
            )
        }
        if (step == SetupStep.DEVELOPER) {
            // The portrait fills the hero's shape, the way PebbleTube's developer page does.
            Image(
                painter = painterResource(R.drawable.dev_avatar),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(PortraitSize).clip(CircleShape),
            )
        } else {
            // The tile wears the launcher icon's own colour, and the mark takes the contrast the
            // style asks for: a light tile (Light, Paper, Cookie, Burst) gets a dark heart, every
            // other one a white heart — the same pair the home screen shows.
            Box(
                modifier =
                    Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colorResource(chosen.colorRes)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PebblifyIcons.BookmarkHeart,
                    contentDescription = "Pinit",
                    tint = if (chosen.darkGlyph) Color(0xFF161A14) else Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
}

@Composable
private fun WelcomePage() {
    Text(
        text = "Make Pinit yours",
        style = PebbleType.title,
        color = pebble.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = "Pinterest, in PebbleTube's design. A minute to set up.",
        style = PebbleType.body,
        color = pebble.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(24.dp))

    // What the app does, before the setup asks anything: three lines, each on its own slab.
    WelcomePoint(
        icon = PebblifyIcons.Spark,
        title = "A feed built around you",
        line = "Pick a few topics on the next page and Home is filled with Pins from them.",
    )
    Spacer(Modifier.height(10.dp))
    WelcomePoint(
        icon = PebblifyIcons.Bookmark,
        title = "Save, like and organise",
        line = "Boards you make, Pins you keep and people you follow stay on this device.",
    )
    Spacer(Modifier.height(10.dp))
    WelcomePoint(
        icon = PebblifyIcons.Globe,
        title = "Works without an account",
        line = "Browse and search signed out; sign in whenever you want the rest.",
    )
}

@Composable
private fun WelcomePoint(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, line: String) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pebble.card)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(pebble.soft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = pebble.accentDeep, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = PebbleType.row, color = pebble.ink)
            Text(text = line, style = PebbleType.caption, color = pebble.muted)
        }
    }
}

/** The page Pinit adds: with a Pinterest account, or without one. */
@Composable
private fun AccountPage() {
    Text(
        text = "How do you want to use Pinit?",
        style = PebbleType.title,
        color = pebble.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = "With an account you can save Pins, follow people and comment. Without one you can still browse and search.",
        style = PebbleType.body,
        color = pebble.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** PebbleTube's developer page, word for word, with Pinit's own repository and channel. */
@Composable
private fun DeveloperPage() {
    val uri = LocalUriHandler.current
    val open: (String) -> Unit = { url -> runCatching { uri.openUri(url) } }

    Text(
        text = "Maintained by",
        style = PebbleType.title,
        color = pebble.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = "Pinit is built by one person, and he reads the support channel.",
        style = PebbleType.body,
        color = pebble.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = "BonkerUnkil (Bonki)",
        style = PebbleType.row,
        color = pebble.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text = "Age 20 · Prompt Engineering · Android Debugging · UI/UX Designer",
        style = PebbleType.caption,
        color = pebble.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text = "Owned by · MockUpToAlive",
        style = PebbleType.caption,
        color = pebble.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )

    Spacer(Modifier.height(12.dp))
    TelegramChannelCard(handle = TELEGRAM_CHANNEL, onJoin = { open(TELEGRAM_CHANNEL_URL) })
    Spacer(Modifier.height(8.dp))
    TelegramChannelCard(handle = TELEGRAM_GROUP, onJoin = { open(TELEGRAM_GROUP_URL) })
    Spacer(Modifier.height(12.dp))

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pebble.card)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Builds Android apps in Kotlin and Compose — prompt engineering, debugging and UI/UX design. Say hello on Telegram.",
            style = PebbleType.caption,
            color = pebble.muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DEV_STACK.forEach { item ->
                Text(
                    text = item,
                    style = PebbleType.caption,
                    color = pebble.accentDeep,
                    modifier =
                        Modifier
                            .background(pebble.soft, RoundedCornerShape(percent = 50))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SocialPill(PebblifyIcons.Star, "Star") { open(DEV_REPO) }
            SocialPill(PebblifyIcons.PersonAdd, "Follow") { open(DEV_GITHUB) }
            SocialPill(PebblifyIcons.ChatBubble, "Join") { open(TELEGRAM_CHANNEL_URL) }
        }
        Text(text = "@$TELEGRAM_CHANNEL", style = PebbleType.caption, color = pebble.accentDeep)
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SocialPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(pebble.chip)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = pebble.accentDeep, modifier = Modifier.size(18.dp))
        Text(label, style = PebbleType.label, color = pebble.ink, maxLines = 1)
    }
}

@Composable
private fun ReadyPage(chosen: Set<String>) {
    Text(
        text = "You're all set",
        style = PebbleType.title,
        color = pebble.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = "Your feed is ready. It gets sharper as you save and search.",
        style = PebbleType.body,
        color = pebble.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(18.dp))

    // What the setup collected, so the page says what is about to happen.
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PebbleDim.card))
                .background(pebble.card)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text =
                if (chosen.isEmpty()) {
                    "No topics picked yet — Home will use its own."
                } else {
                    "${chosen.size} ${if (chosen.size == 1) "topic" else "topics"} picked for your feed"
                },
            style = PebbleType.row,
            color = pebble.ink,
        )
        if (chosen.isNotEmpty()) {
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                chosen.take(8).forEach { topic -> PebbleChip(label = topic, selected = true, onClick = {}) }
            }
        }
        Text(
            text = "Next: whether Pinit opens with a Pinterest account or without one.",
            style = PebbleType.caption,
            color = pebble.muted,
        )
    }
}

/** The interests cloud: Pinterest's categories, a chip per topic, three needed to continue. */
@Composable
private fun InterestsPage(chosen: Set<String>, onToggle: (String) -> Unit) {
    Text(
        text = "What are you into?",
        style = PebbleType.title,
        color = pebble.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(10.dp))
    Text(
        text = "Pick at least three topics. Your feed is built from them, and you can change them any time.",
        style = PebbleType.body,
        color = pebble.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(18.dp))

    PINTEREST_CATEGORIES.forEachIndexed { index, (category, topics) ->
        // The sections fade up one after another, the way PebbleTube's interests cloud does.
        val shown = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(index * 60L)
            shown.animateTo(1f, PinitMotion.Snappy)
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = shown.value
                        translationY = (1f - shown.value) * 24f
                    }
                    .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = category,
                style = PebbleType.row,
                color = pebble.ink,
            )
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                topics.forEach { topic ->
                    PebbleChip(
                        label = topic,
                        selected = topic in chosen,
                        onClick = { onToggle(topic) },
                    )
                }
            }
        }
    }
}
