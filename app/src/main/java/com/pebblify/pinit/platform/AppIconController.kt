package com.pebblify.pinit.platform

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.pebblify.pinit.ui.AppIcons

/**
 * Switches the launcher icon by enabling exactly one of the manifest's activity aliases and
 * disabling the rest. The list is [AppIcons.ALL_SUFFIXES] and nothing else, so the picker can
 * never leave the app without a launcher entry.
 */
class AppIconController(private val context: Context) {
    private val prefs = context.getSharedPreferences("pinit_launcher_icon", Context.MODE_PRIVATE)

    /** The alias the launcher is showing, read from the package manager. */
    fun activeSuffix(): String =
        AppIcons.ALL_SUFFIXES.firstOrNull { suffix ->
            context.packageManager.getComponentEnabledSetting(componentFor(suffix)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: AppIcons.DEFAULT_SUFFIX

    /** The alias the user picked, falling back to what the launcher shows. */
    fun selectedSuffix(): String =
        prefs.getString("suffix", null)?.takeIf { it in AppIcons.ALL_SUFFIXES } ?: activeSuffix()

    /** Enables [suffix] first, then disables the others, so the launcher always has one entry. */
    fun apply(suffix: String) {
        require(suffix in AppIcons.ALL_SUFFIXES) { "Unknown launcher alias $suffix" }
        val packageManager = context.packageManager
        packageManager.setComponentEnabledSetting(
            componentFor(suffix),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        AppIcons.ALL_SUFFIXES.filter { it != suffix }.forEach { other ->
            packageManager.setComponentEnabledSetting(
                componentFor(other),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        prefs.edit().putString("suffix", suffix).apply()
    }

    private fun componentFor(suffix: String): ComponentName =
        // The manifest expands .IconHeart… against the namespace, which is com.pebblify.pinit even
        // in the debug build whose applicationId ends in .debug — so the class name is the
        // namespace's, not the package's.
        ComponentName(context.packageName, AppIcons.NAMESPACE + suffix)
}
