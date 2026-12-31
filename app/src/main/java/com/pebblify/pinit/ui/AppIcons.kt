package com.pebblify.pinit.ui

import androidx.annotation.ColorRes
import com.pebblify.pinit.R

/** One launcher icon style: its manifest alias, the name the picker shows and the tile colour. */
data class LauncherIcon(
    val suffix: String,
    val name: String,
    @ColorRes val colorRes: Int,
    /** A light tile wears a dark mark instead of a white one. */
    val darkGlyph: Boolean = false,
)

object AppIcons {
    /** The package the manifest's class names are written against. */
    const val NAMESPACE = "com.pebblify.pinit"

    /** The alias enabled by default in the manifest, also the safe fallback. */
    const val DEFAULT_SUFFIX = ".IconHeartSage"

    /** Every alias, in manifest order. The suffix is the manifest's activity-alias name. */
    val ALL: List<LauncherIcon> =
        listOf(
            LauncherIcon(".IconHeartSage", "Sage", R.color.ic_launcher_heart_sage),
            LauncherIcon(".IconHeartBlack", "Black", R.color.ic_launcher_heart_black),
            LauncherIcon(".IconHeartRose", "Rose", R.color.ic_launcher_heart_rose),
            LauncherIcon(".IconHeartAmber", "Amber", R.color.ic_launcher_heart_amber),
            LauncherIcon(".IconHeartClay", "Clay", R.color.ic_launcher_heart_clay),
            LauncherIcon(".IconHeartOcean", "Ocean", R.color.ic_launcher_heart_ocean),
            LauncherIcon(".IconHeartMint", "Mint", R.color.ic_launcher_heart_mint),
            LauncherIcon(".IconHeartIndigo", "Indigo", R.color.ic_launcher_heart_indigo),
            LauncherIcon(".IconHeartLight", "Light", R.color.ic_launcher_heart_light, darkGlyph = true),
            LauncherIcon(".IconHeartPaper", "Paper", R.color.ic_launcher_heart_paper, darkGlyph = true),
            LauncherIcon(".IconHeartCookie", "Cookie", R.color.ic_launcher_heart_cookie, darkGlyph = true),
            LauncherIcon(".IconHeartBurst", "Burst", R.color.ic_launcher_heart_burst, darkGlyph = true),
        )

    val ALL_SUFFIXES: List<String> = ALL.map { it.suffix }
}
