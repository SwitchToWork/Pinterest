package com.pebblify.pinit.ui.theme

import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.pebblify.pinit.R
import com.pebblify.pinit.ui.FontChoice

private val FontWeights =
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)

/** The family for a font choice, the same set PebbleTube offers: OneGitSans, Google Sans Flex, condensed, serif, system. */
fun fontFamilyFor(choice: FontChoice): FontFamily =
    when (choice) {
        FontChoice.ONEGIT -> PebbleFontFamily
        FontChoice.GOOGLE_SANS -> FontFamily(FontWeights.map { Font(R.font.google_sans_flex, it) })
        FontChoice.CONDENSED -> FontFamily(FontWeights.map { Font(DeviceFontFamilyName("sans-serif-condensed"), it) })
        FontChoice.SERIF -> FontFamily.Serif
        FontChoice.SYSTEM -> FontFamily.Default
    }
