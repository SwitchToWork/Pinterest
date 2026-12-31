package com.pebblify.pinit.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.pebblify.pinit.R

/**
 * The app's face: OneGitSans, the face Pebble is set in — PebbleTube's own font file.
 *
 * It is a variable font, so one file carries every weight the type scale asks for.
 */
@OptIn(ExperimentalTextApi::class)
val PebbleFontFamily: FontFamily =
    FontFamily(
        listOf(400, 500, 600, 700, 800).map { weight ->
            Font(
                resId = R.font.onegit_sans,
                weight = FontWeight(weight),
                variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
            )
        },
    )
