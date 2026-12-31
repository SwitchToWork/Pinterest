@file:OptIn(ExperimentalMaterial3Api::class)

package com.pebblify.pinit.ui.screens.about

import kotlinx.coroutines.CancellationException
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.BuildConfig
import com.pebblify.pinit.data.GithubRelease
import com.pebblify.pinit.data.PinitUpdater
import com.pebblify.pinit.data.UpdateDownload
import com.pebblify.pinit.platform.AppIconController
import com.pebblify.pinit.ui.AppIcons
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleCard
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.pebble.PebbleRoundButton
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/**
 * A new release and the path to installing it, built the way PebbleTube's update page is: the
 * mark, the installed version, what changed, and one big action at the foot — Download, then
 * Install, which hands the APK to Android's own installer.
 */
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val iconController = remember { AppIconController(context) }

    var latest by remember { mutableStateOf<GithubRelease?>(null) }
    var checking by remember { mutableStateOf(true) }
    var checked by remember { mutableStateOf(false) }
    var download by remember { mutableStateOf<UpdateDownload>(UpdateDownload.Idle) }
    var skipped by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    fun check() {
        checking = true
        checked = false
        scope.launch {
            latest = PinitUpdater.latestRelease()
            checking = false
            checked = true
        }
    }

    LaunchedEffect(Unit) {
        // A download from a moment ago is still on disk; offer to install it again.
        if (PinitUpdater.cachedApk(context) != null) download = UpdateDownload.Ready
        check()
    }

    fun startDownload(release: GithubRelease) {
        val url = release.apkUrl
        if (url.isNullOrBlank()) {
            Toast.makeText(context, "This release has no APK attached", Toast.LENGTH_SHORT).show()
            uriHandler.openUri(release.url)
            return
        }
        download = UpdateDownload.Running(null)
        scope.launch {
            try {
                PinitUpdater.download(context, url) { progress ->
                    download = UpdateDownload.Running(progress)
                }
                download = UpdateDownload.Ready
            } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                download = UpdateDownload.Failed(e.message ?: "Could not download the update")
            }
        }
    }

    fun install() {
        val file = PinitUpdater.cachedApk(context) ?: run {
            download = UpdateDownload.Idle
            return
        }
        if (!PinitUpdater.canInstall(context)) {
            Toast.makeText(context, "Allow Pinit to install updates, then come back", Toast.LENGTH_LONG).show()
            runCatching { context.startActivity(PinitUpdater.installPermissionIntent(context)) }
            return
        }
        runCatching { PinitUpdater.install(context, file) }
            .onFailure { Toast.makeText(context, it.message ?: "Could not open the installer", Toast.LENGTH_SHORT).show() }
    }

    val release = latest
    val newer = release != null && release.tag.isNotBlank() && release.tag != BuildConfig.VERSION_NAME

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(
            title = "Update",
            onBack = onBack,
            actions = {
                if (release != null) {
                    Box {
                        PebbleRoundButton(
                            icon = PebblifyIcons.More,
                            description = "More",
                            onClick = { menu = true },
                        )
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Skip this version") },
                                onClick = {
                                    skipped = true
                                    menu = false
                                    Toast.makeText(context, "Skipped ${release.tag}", Toast.LENGTH_SHORT).show()
                                    onBack()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Open on GitHub") },
                                onClick = {
                                    menu = false
                                    uriHandler.openUri(release.url)
                                },
                            )
                        }
                    }
                }
            },
        )

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The mark, the version and where it came from — PebbleTube opens its update page
            // the same way.
            val chosen =
                remember { AppIcons.ALL.firstOrNull { it.suffix == iconController.activeSuffix() } ?: AppIcons.ALL.first() }
            Box(
                modifier =
                    Modifier
                        .padding(top = 10.dp)
                        .size(84.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(colorResource(chosen.colorRes)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = PebblifyIcons.BookmarkHeart,
                    contentDescription = "Pinit",
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier.size(44.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(text = "Pinit ${BuildConfig.VERSION_NAME}", style = PebbleType.sheetTitle, color = pebble.ink)
            Text(
                text = "Installed on this device",
                style = PebbleType.caption,
                color = pebble.muted,
            )
            Spacer(Modifier.height(16.dp))

            when {
                checking -> {
                    Text(
                        text = "Checking GitHub for a newer build…",
                        style = PebbleType.body,
                        color = pebble.muted,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }

                checked && release == null -> {
                    PebbleCard {
                        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                            Text(text = "No release is published yet", style = PebbleType.row, color = pebble.ink)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "So this build is the newest there is. Check again in a while.",
                                style = PebbleType.body,
                                color = pebble.muted,
                            )
                        }
                    }
                }

                release != null && !newer -> {
                    PebbleCard {
                        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                            Text(text = "You are on the latest build", style = PebbleType.row, color = pebble.ink)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "GitHub's newest release is ${release.tag}.",
                                style = PebbleType.body,
                                color = pebble.muted,
                            )
                        }
                    }
                }

                release != null && newer -> {
                    PebbleCard {
                        Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PebblePill(text = "v${release.tag}", selected = true, onClick = {})
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = release.name.ifBlank { "New release" },
                                    style = PebbleType.row,
                                    color = pebble.ink,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (release.apkSize > 0) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${release.apkSize / (1024 * 1024)} MB · APK",
                                    style = PebbleType.caption,
                                    color = pebble.muted,
                                )
                            }
                            if (release.body.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Text(text = release.body, style = PebbleType.body, color = pebble.muted)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            PebbleActionButton(
                text = if (checking) "Checking…" else "Check again",
                onClick = { check() },
                enabled = !checking && download !is UpdateDownload.Running,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }

        // The action bar at the foot, the way PebbleTube's update page ends: one big button that
        // follows the download — Download, then Install.
        if (newer && release != null) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (val state = download) {
                    is UpdateDownload.Running -> {
                        LinearProgressIndicator(
                            progress = { state.progress ?: 0f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = state.progress?.let { "Downloading… ${(it * 100).toInt()}%" } ?: "Downloading…",
                            style = PebbleType.caption,
                            color = pebble.muted,
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    is UpdateDownload.Failed -> {
                        Text(
                            text = state.reason,
                            style = PebbleType.caption,
                            color = pebble.danger,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    else -> Unit
                }
                when (download) {
                    is UpdateDownload.Ready -> {
                        PebbleActionButton(
                            text = "Install update",
                            leading = PebblifyIcons.Download,
                            onClick = { install() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is UpdateDownload.Running -> {
                        PebbleActionButton(
                            text = "Downloading…",
                            enabled = false,
                            onClick = {},
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    else -> {
                        PebbleActionButton(
                            text = if (download is UpdateDownload.Failed) "Try again" else "Download update",
                            leading = PebblifyIcons.Download,
                            onClick = { startDownload(release) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
