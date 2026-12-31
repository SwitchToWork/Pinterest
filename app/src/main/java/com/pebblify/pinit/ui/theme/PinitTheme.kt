package com.pebblify.pinit.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebblify.pinit.ui.pebble.PebblePal
import com.pebblify.pinit.ui.pebble.PebblePalette
import com.pebblify.pinit.ui.pebble.ProvidePebblePal

/**
 * Pebble, stated in Material's vocabulary.
 *
 * Pebble does not ask a screen for "white" or "black". It asks for a *card*, a
 * *panel*, *ink*, *muted ink* and a *hairline*, and the palette decides what
 * those are. Material's role names carry that mapping: `surface` is the card,
 * `surfaceVariant` is the inset panel, `outline` is the hairline, `primary` is
 * the accent.
 *
 * Pinit takes the same palette, shapes and type scale PebbleTube wears, so a
 * screen here and a screen there read as one app family.
 */

/** Black or white, whichever reads on [background]. */
internal fun onColor(background: Color): Color =
    if (background.luminance() > 0.45f) Color(0xFF151515) else Color.White

/** The full Material scheme for a Pebble palette. */
fun PebblePal.toColorScheme(): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = soft,
        onPrimaryContainer = accentDeep,
        inversePrimary = accentDeep,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = soft,
        onSecondaryContainer = accentDeep,
        tertiary = ok,
        onTertiary = onColor(ok),
        tertiaryContainer = soft,
        onTertiaryContainer = accentDeep,
        background = bg,
        onBackground = ink,
        surface = card,
        onSurface = ink,
        surfaceVariant = panel,
        onSurfaceVariant = muted,
        surfaceTint = accent,
        inverseSurface = ink,
        inverseOnSurface = bg,
        error = danger,
        onError = onColor(danger),
        errorContainer = lerp(danger, card, if (dark) 0.76f else 0.86f),
        onErrorContainer = if (dark) lerp(danger, Color.White, 0.45f) else lerp(danger, Color.Black, 0.35f),
        outline = hair,
        outlineVariant = hair,
        scrim = Color.Black,
        surfaceBright = panel,
        surfaceDim = bg,
        surfaceContainerLowest = bg,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = panel,
        surfaceContainerHighest = panel,
    )
}

/** Pebble's three radii, as Material's five shape slots. */
@Composable
fun pebbleShapes(): Shapes =
    remember {
        Shapes(
            extraSmall = RoundedCornerShape(14.dp),
            small = RoundedCornerShape(18.dp),
            medium = RoundedCornerShape(22.dp),
            large = RoundedCornerShape(26.dp),
            extraLarge = RoundedCornerShape(32.dp),
        )
    }

/** Pebble's type scale, mapped onto Material's. */
@Composable
fun pebbleTypography(family: FontFamily): Typography {
    fun t(size: Int, weight: FontWeight, tracking: Float, lineHeight: Int): TextStyle =
        TextStyle(
            fontFamily = family,
            fontSize = size.sp,
            fontWeight = weight,
            letterSpacing = tracking.sp,
            lineHeight = lineHeight.sp,
        )

    return remember(family) {
        Typography(
            displayLarge = t(40, FontWeight.Bold, -1.2f, 44),
            displayMedium = t(32, FontWeight.Bold, -0.7f, 36),
            displaySmall = t(28, FontWeight.Bold, -0.6f, 32),
            headlineLarge = t(28, FontWeight.Bold, -0.6f, 32),
            headlineMedium = t(24, FontWeight.Bold, -0.4f, 28),
            headlineSmall = t(20, FontWeight.SemiBold, -0.2f, 25),
            titleLarge = t(20, FontWeight.SemiBold, -0.2f, 25),
            titleMedium = t(16, FontWeight.SemiBold, -0.1f, 20),
            titleSmall = t(15, FontWeight.SemiBold, 0.1f, 19),
            bodyLarge = t(16, FontWeight.Normal, 0f, 21),
            bodyMedium = t(14, FontWeight.Normal, 0f, 19),
            bodySmall = t(13, FontWeight.Normal, 0f, 18),
            labelLarge = t(14, FontWeight.Bold, 0f, 18),
            labelMedium = t(13, FontWeight.SemiBold, 0.2f, 17),
            labelSmall = t(11, FontWeight.SemiBold, 0.1f, 14),
        )
    }
}

/** Pebble sage, at the night mode the device is in. */
fun pebbleColorScheme(dark: Boolean, pitchBlack: Boolean = false): ColorScheme =
    PebblePalette.sage(dark = dark || pitchBlack, pitchBlack = pitchBlack).toColorScheme()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PinitTheme(
    mode: ThemeMode,
    systemDark: Boolean,
    fontFamily: FontFamily = PebbleFontFamily,
    content: @Composable () -> Unit,
) {
    val dark =
        when (mode) {
            ThemeMode.LIGHT, ThemeMode.CREAM_LIGHT -> false
            ThemeMode.SYSTEM -> systemDark
            else -> true
        }
    val variant = if (dark) ThemeVariant.DARK else ThemeVariant.LIGHT
    val scheme = remember(mode, dark) { schemeFor(mode, dark, variant) }
    val pal =
        remember(mode, dark, scheme) {
            when (mode) {
                ThemeMode.SAGE, ThemeMode.SYSTEM -> PebblePalette.sage(dark = dark)
                ThemeMode.OLED -> PebblePalette.sage(dark = true, pitchBlack = true)
                ThemeMode.LIGHT, ThemeMode.CREAM_LIGHT -> PebblePalette.sage(dark = false)
                else -> PebblePalette.fromScheme(scheme)
            }
        }
    val shapes = pebbleShapes()
    val typography = pebbleTypography(fontFamily)
    // Material 3 Expressive: the same motion scheme PebbleTube runs on — springs on every
    // expanding control, so a chip, a sheet and a tab move the way the rest of the app family does.
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        typography = typography,
        shapes = shapes,
    ) {
        ProvidePebblePal(pal, content = content)
    }
}

/** The colour scheme a palette resolves to: Pebble sage for its own modes, the catalogue for the rest. */
private fun schemeFor(mode: ThemeMode, dark: Boolean, variant: ThemeVariant): ColorScheme =
    when (mode) {
        ThemeMode.OLED -> pebbleColorScheme(dark = true, pitchBlack = true)
        ThemeMode.SAGE, ThemeMode.SYSTEM -> pebbleColorScheme(dark = dark, pitchBlack = false)
        ThemeMode.LIGHT, ThemeMode.CREAM_LIGHT -> pebbleColorScheme(dark = false, pitchBlack = false)
        else -> PebblePalettes.forMode(mode).colorsFor(variant).toColorScheme(variant)
    }
