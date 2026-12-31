package com.pebblify.pinit.platform

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.pebblify.pinit.ui.AppIcons

/**
 * Switches the launcher icon by enabling exactly one of the manifest's activity aliases and
 * disabling the rest. The list is [AppIcons.ALL_SUFFIXES] and nothing else, so the picker can
 * never leave the app without a launcher entry.
 *
 * Two things here are easy to get wrong, and both were:
 *
 *  - **The alias's component name is not `packageName + suffix`.** The manifest writes the
 *    aliases against the namespace, while the installed package in the debug build ends in
 *    `.debug`, so a name built from `packageName` points at a component that does not exist.
 *    The aliases are therefore asked for from the package manager — the launcher entries of this
 *    package, with disabled components included — and matched on the tail of their names.
 *  - **A launcher caches the icon it read.** The switch can be done and the home screen still
 *    show the old icon, so after switching the launcher's background process is restarted (the
 *    way Pebblify and BitChord do it) and the screen offers a relaunch.
 */
class AppIconController(private val context: Context) {
    private val prefs = context.getSharedPreferences("pinit_launcher_icon", Context.MODE_PRIVATE)

    /** Every alias of this package, keyed by its suffix, with the component name the system gave it. */
    private fun aliases(): Map<String, ComponentName> {
        val packageManager = context.packageManager
        val found = mutableMapOf<String, ComponentName>()
        runCatching {
            val intent =
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(context.packageName)
            @Suppress("DEPRECATION")
            val infos =
                packageManager.queryIntentActivities(
                    intent,
                    PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.MATCH_ALL,
                )
            for (info in infos) {
                val activity = info.activityInfo ?: continue
                val suffix = AppIcons.ALL_SUFFIXES.firstOrNull { activity.name.endsWith(it) } ?: continue
                found[suffix] = ComponentName(activity.packageName, activity.name)
            }
        }.onFailure { Log.w(TAG, "could not list the launcher aliases", it) }
        // Fall back to the manifest's own naming for anything the query missed.
        AppIcons.ALL_SUFFIXES.forEach { suffix ->
            if (suffix !in found) {
                found[suffix] = ComponentName(context.packageName, AppIcons.NAMESPACE + suffix)
            }
        }
        return found
    }

    /** The alias the launcher is showing, read from the package manager. */
    fun activeSuffix(): String {
        val packageManager = context.packageManager
        return aliases().entries.firstOrNull { (_, component) ->
            packageManager.getComponentEnabledSetting(component) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }?.key ?: AppIcons.DEFAULT_SUFFIX
    }

    /** The alias the user picked, falling back to what the launcher shows. */
    fun selectedSuffix(): String =
        prefs.getString("suffix", null)?.takeIf { it in AppIcons.ALL_SUFFIXES } ?: activeSuffix()

    /** The name of the icon the package says is on, for the readout in the picker. */
    fun activeName(): String =
        AppIcons.ALL.firstOrNull { it.suffix == activeSuffix() }?.name ?: "Sage"

    /** Enables [suffix] first, then disables the others, so the launcher always has one entry. */
    fun apply(suffix: String) {
        require(suffix in AppIcons.ALL_SUFFIXES) { "Unknown launcher alias $suffix" }
        val packageManager = context.packageManager
        val components = aliases()
        val target = components[suffix] ?: return
        try {
            packageManager.setComponentEnabledSetting(
                target,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            components.forEach { (other, component) ->
                if (other != suffix) {
                    packageManager.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
            prefs.edit().putString("suffix", suffix).apply()
            Log.i(TAG, "launcher icon -> $suffix (${target.className})")
        } catch (e: Exception) {
            Log.w(TAG, "could not switch the launcher icon to $suffix", e)
        }
        refreshLauncher()
    }

    /**
     * Makes the home launcher re-read the icon: a launcher keeps the icon it read until it is
     * restarted, so its background process is killed and it starts again on the next home press.
     * Needs KILL_BACKGROUND_PROCESSES, and even then it is a request — nothing here depends on it
     * having worked.
     */
    fun refreshLauncher() {
        runCatching {
            val packageManager = context.packageManager
            val activityManager = context.getSystemService(ActivityManager::class.java)
            val home =
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addCategory(Intent.CATEGORY_DEFAULT)
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(home, 0).forEach { info ->
                val pkg = info.activityInfo?.packageName ?: return@forEach
                if (pkg == context.packageName) return@forEach
                Log.i(TAG, "restarting launcher $pkg")
                activityManager?.killBackgroundProcesses(pkg)
            }
        }.onFailure { Log.w(TAG, "launcher restart refused", it) }
    }

    /** Relaunches the app, so the launcher reads the enabled alias on a cold start. */
    fun restart() {
        val intent =
            context.packageManager
                .getLaunchIntentForPackage(context.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                ?: return
        context.startActivity(intent)
        // Exit a moment later: killing the process in the same tick can take the pending launch
        // with it, and then the app closes and does not come back.
        Handler(Looper.getMainLooper()).postDelayed({ Runtime.getRuntime().exit(0) }, 350L)
    }

    private companion object {
        const val TAG = "PinitAppIcon"
    }
}
