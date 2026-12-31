package com.pebblify.pinit.ui

import androidx.annotation.ColorRes
import com.pebblify.pinit.R

/** One launcher icon style: its manifest alias, the name the picker shows and the tile colour. */
data class LauncherIcon(
    val suffix: String,
    val name: String,
    @ColorRes val colorRes: Int,
)

object AppIcons {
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
            LauncherIcon(".IconHeartCookie", "Cookie", R.color.ic_launcher_heart_cookie),
            LauncherIcon(".IconHeartBurst", "Burst", R.color.ic_launcher_heart_burst),
        )

    val ALL_SUFFIXES: List<String> = ALL.map { it.suffix }
}
