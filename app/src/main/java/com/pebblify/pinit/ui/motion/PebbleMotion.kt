package com.pebblify.pinit.ui.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring as composeSpring
import androidx.compose.animation.core.tween as composeTween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

/**
 * Mochy-Music's motion system, brought over: one curve per kind of motion (sheets, pages, bars,
 * tabs, taps, fades), and every animation in the app takes its numbers from the curve of its
 * kind instead of hard-coding a spring of its own. One curve then reaches every animation, which
 * is what makes the whole app feel like one thing moving.
 */

/** The lengths and the bounce a curve can be given. */
val MotionSeconds = 0.1f..1.2f

val MotionBounce = 0f..0.5f

/** How far below and above its ends a drawn curve can reach. */
val MotionReach = -0.4f..1.5f

/** What's left of the way when a spring counts as landed. */
private const val LANDED_AT = 0.001f

/**
 * One animation curve: a spring by its length and bounce, or a curve drawn by hand with two
 * handles. Both kinds keep their own numbers, so switching between them and back loses nothing.
 */
@Immutable
data class MotionCurve(
    val isSpring: Boolean,
    val seconds: Float,
    val bounce: Float = 0f,
    val x1: Float = 0.3f,
    val y1: Float = 0.7f,
    val x2: Float = 0.1f,
    val y2: Float = 1f,
) {
    val dampingRatio: Float get() = 1f - bounce

    private val omega: Float get() = (2.0 * PI / seconds).toFloat()

    /** The same spring in Compose's terms: a length and a bounce, the way iOS counts them. */
    val stiffness: Float get() = omega * omega

    /** How long it takes to look still; a spring goes on past its own length. */
    val settleSeconds: Float
        get() =
            when {
                !isSpring -> seconds
                // A spring without a bounce crawls the last bit, so its tail is a little longer
                // than its envelope says.
                bounce < 0.02f -> 9.24f / omega
                else -> -ln(LANDED_AT) / (dampingRatio * omega)
            }

    /** Where it is after [time] seconds, 0 at the start and 1 once it's there. */
    fun valueAt(time: Float): Float =
        when {
            time <= 0f -> 0f
            !isSpring -> bezier.transform((time / seconds).coerceIn(0f, 1f))
            else -> springAt(time)
        }

    private fun springAt(time: Float): Float {
        val w = omega
        if (bounce < 0.02f) return 1f - (1f + w * time) * exp(-w * time)
        val z = dampingRatio
        val damped = w * sqrt(1f - z * z)
        return 1f - exp(-z * w * time) * (cos(damped * time) + z * w / damped * sin(damped * time))
    }

    private val bezier: Easing by lazy(LazyThreadSafetyMode.PUBLICATION) { CubicBezierEasing(x1, y1, x2, y2) }

    /** The curve as an easing for animations with a fixed length; a spring is squeezed to land exactly at the end. */
    val easing: Easing by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (!isSpring) return@lazy bezier
        val settle = settleSeconds
        val missing = 1f - springAt(settle)
        Easing { fraction -> if (fraction >= 1f) 1f else springAt(fraction * settle) + missing * fraction }
    }

    /** [easing] that never leaves 0 to 1, for sizes and paddings that would go negative past the end. */
    val steadyEasing: Easing by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val full = easing
        Easing { fraction -> full.transform(fraction).coerceIn(0f, 1f) }
    }

    fun encode(): String = listOf(seconds, bounce, x1, y1, x2, y2).joinToString(",", prefix = if (isSpring) "s," else "c,")

    companion object {
        /** Null for anything that isn't a curve, so a broken saved value falls back to the default. */
        fun decode(text: String): MotionCurve? {
            val parts = text.split(',')
            if (parts.size != 7 || parts[0] !in listOf("s", "c")) return null
            val n = parts.drop(1).map { it.toFloatOrNull()?.takeIf(Float::isFinite) ?: return null }
            return MotionCurve(
                isSpring = parts[0] == "s",
                seconds = n[0].coerceIn(MotionSeconds),
                bounce = n[1].coerceIn(MotionBounce),
                x1 = n[2].coerceIn(0f, 1f),
                y1 = n[3].coerceIn(MotionReach),
                x2 = n[4].coerceIn(0f, 1f),
                y2 = n[5].coerceIn(MotionReach),
            )
        }
    }
}

/** What a curve moves; [bounces] is false where going past the end would break something, like a fade. */
enum class MotionGroup(
    val label: String,
    val default: MotionCurve,
    val bounces: Boolean = true,
) {
    SHEETS("Sheets", MotionCurve(isSpring = true, seconds = 0.42f, bounce = 0.05f)),
    PAGES("Pages", MotionCurve(isSpring = true, seconds = 0.4f, bounce = 0.05f)),
    BARS("Bars", MotionCurve(isSpring = true, seconds = 0.38f, bounce = 0.05f)),
    TABS("Tabs", MotionCurve(isSpring = true, seconds = 0.4f, bounce = 0.08f)),
    TAPS("Taps", MotionCurve(isSpring = true, seconds = 0.3f, bounce = 0.12f)),
    FADES("Fades", MotionCurve(isSpring = false, seconds = 0.35f), bounces = false),
    ;

    /** [curve] kept inside what this kind of motion can take. */
    fun safe(curve: MotionCurve): MotionCurve =
        if (bounces) curve else curve.copy(bounce = 0f, y1 = curve.y1.coerceIn(0f, 1f), y2 = curve.y2.coerceIn(0f, 1f))
}

/** How fast the app's animations run: 1 is the curves' own speed, 2 twice as fast. */
object AppMotion {
    var speed: Float = 1f
}

/** The app's curves, one per kind of motion, read by every spec in the app. */
object MotionCurves {
    private val states = MotionGroup.entries.map { mutableStateOf(it.default) }

    operator fun get(group: MotionGroup): MotionCurve = states[group.ordinal].value

    /** What the setting holds: only the curves someone changed; the rest go back to their defaults. */
    fun load(saved: String?) {
        val changed = decode(saved)
        MotionGroup.entries.forEach { states[it.ordinal].value = changed[it] ?: it.default }
    }

    fun decode(saved: String?): Map<MotionGroup, MotionCurve> =
        saved.orEmpty().split(';').mapNotNull { entry ->
            val group = MotionGroup.entries.firstOrNull { it.name == entry.substringBefore('=') } ?: return@mapNotNull null
            MotionCurve.decode(entry.substringAfter('='))?.let { group to group.safe(it) }
        }.toMap()

    fun encode(curves: Map<MotionGroup, MotionCurve>): String =
        curves
            .filter { (group, curve) -> curve != group.default }
            .map { (group, curve) -> "${group.name}=${curve.encode()}" }
            .joinToString(";")
}

// Small springs around the app keep half the bounce they were written with, so they land softly.
private const val SOFT_BOUNCE = 0.5f

// The soft landing gets most of the way there early, so plain tweens run a quarter longer.
private const val SOFT_LENGTH = 1.25f

/** A spring for a small move, on the taps curve. */
fun <T> curvedSpring(
    dampingRatio: Float = Spring.DampingRatioNoBouncy,
    stiffness: Float = Spring.StiffnessMedium,
    visibilityThreshold: T? = null,
): FiniteAnimationSpec<T> =
    MotionGroup.TAPS.spring(1f - (1f - dampingRatio) * SOFT_BOUNCE, stiffness, visibilityThreshold)

/** A fade or a small move with a fixed length, on the fades curve. */
fun <T> curvedTween(
    durationMillis: Int = 300,
    delayMillis: Int = 0,
    easing: Easing = androidx.compose.animation.core.FastOutSlowInEasing,
): TweenSpec<T> = MotionGroup.FADES.tween(durationMillis, delayMillis, easing)

/** A spring with numbers of its own, lengthened or shortened by how far the group's curve is from its default. */
fun <T> MotionGroup.spring(
    dampingRatio: Float = Spring.DampingRatioNoBouncy,
    stiffness: Float = Spring.StiffnessMedium,
    visibilityThreshold: T? = null,
): FiniteAnimationSpec<T> {
    val curve = MotionCurves[this]
    val length = curve.seconds / default.seconds
    if (!curve.isSpring) {
        val seconds = (2.0 * PI / sqrt(stiffness)).toFloat() * length
        val easing = if (dampingRatio >= 1f) curve.steadyEasing else curve.easing
        return composeTween((seconds * 1000f).roundToInt(), easing = easing)
    }
    return composeSpring(1f - bounceLike(1f - dampingRatio, curve.bounce), stiffness / (length * length), visibilityThreshold)
}

// A spring written without a bounce stays without one; the others gain or lose as much as the curve did.
private fun MotionGroup.bounceLike(own: Float, chosen: Float): Float =
    when {
        own <= 0f || chosen == default.bounce -> own
        chosen < default.bounce -> own * (chosen / default.bounce)
        else -> (own + chosen - default.bounce).coerceAtMost(maxOf(own, MotionBounce.endInclusive))
    }

/** A tween with a length of its own, stretched by how long the group's curve takes to settle. */
fun <T> MotionGroup.tween(
    durationMillis: Int = 300,
    delayMillis: Int = 0,
    easing: Easing = androidx.compose.animation.core.FastOutSlowInEasing,
): TweenSpec<T> {
    if (easing === androidx.compose.animation.core.LinearEasing) return composeTween(durationMillis, delayMillis, easing)
    val curve = MotionCurves[this]
    val standard =
        easing === androidx.compose.animation.core.FastOutSlowInEasing ||
            easing === androidx.compose.animation.core.LinearOutSlowInEasing
    if (!standard && curve == default) return composeTween(durationMillis, delayMillis, easing)
    val length = curve.settleSeconds / default.settleSeconds * if (standard) SOFT_LENGTH else 1f
    return composeTween((durationMillis * length).roundToInt(), delayMillis, curve.steadyEasing)
}

/** A spec kept at the top of a file: built once, and built again after its group's curve is changed. */
fun <T> curved(group: MotionGroup, build: () -> T): ReadOnlyProperty<Any?, T> = CurvedSpec(group, build)

private class CurvedSpec<T>(private val group: MotionGroup, private val build: () -> T) : ReadOnlyProperty<Any?, T> {
    private class Made<T>(val curve: MotionCurve, val speed: Float, val spec: T)

    @Volatile
    private var made: Made<T>? = null

    override fun getValue(thisRef: Any?, property: KProperty<*>): T {
        val curve = MotionCurves[group]
        val speed = AppMotion.speed
        made?.takeIf { it.curve == curve && it.speed == speed }?.let { return it.spec }
        return build().also { made = Made(curve, speed, it) }
    }
}

/** The springs the app's big moves share, each on the curve its kind of motion has. */
object PinitMotion {
    /** Sheets and overlays coming up. */
    val Sheet: FiniteAnimationSpec<Float> by curved(MotionGroup.SHEETS) { exactly(MotionGroup.SHEETS, 0.0005f) }

    /** A sheet leaving: never past the end, or it would peek back up from under the screen. */
    val SheetAway: FiniteAnimationSpec<Float> by curved(MotionGroup.SHEETS) { exactly(MotionGroup.SHEETS, 0.0005f, steady = true) }

    /** One thing turning into another: tab pills, page switches, the bar's highlight. */
    val Morph: FiniteAnimationSpec<Float> by curved(MotionGroup.TABS) { exactly(MotionGroup.TABS, 0.0005f) }

    /** Presses, badges and other small touches. */
    val Snappy: FiniteAnimationSpec<Float> by curved(MotionGroup.TAPS) { exactly(MotionGroup.TAPS, 0.001f) }

    /** Headers folding, bars coming and going. */
    val Header: FiniteAnimationSpec<Float> by curved(MotionGroup.BARS) { exactly(MotionGroup.BARS, 0.001f) }

    /** Pages sliding in and out. */
    val NavSlide: FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset> by curved(MotionGroup.PAGES) { exactly(MotionGroup.PAGES, null) }
}

/** A group's curve just as it was set; [steady] keeps it from going past the end, [length] shortens or lengthens it. */
fun <T> exactly(group: MotionGroup, threshold: T?, steady: Boolean = false, length: Float = 1f): FiniteAnimationSpec<T> {
    val curve = MotionCurves[group]
    val speed = AppMotion.speed.coerceAtLeast(0.1f)
    if (!curve.isSpring) {
        return composeTween(
            (curve.seconds * length * 1000f / speed).roundToInt(),
            easing = if (steady) curve.steadyEasing else curve.easing,
        )
    }
    // A spring runs faster by stiffness, which goes with the square of the speed.
    return composeSpring(
        if (steady) 1f else curve.dampingRatio,
        curve.stiffness / (length * length) * speed * speed,
        threshold,
    )
}
