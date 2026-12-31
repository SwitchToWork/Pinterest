package com.pebblify.pinit.ui.screens.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.BuildConfig
import com.pebblify.pinit.ui.pebble.PebbleCard
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** A release as GitHub describes it. */
data class GithubRelease(
    val tag: String,
    val name: String,
    val body: String,
    val url: String,
)

private suspend fun fetchLatestRelease(): GithubRelease? =
    withContext(Dispatchers.IO) {
        runCatching {
            val client = OkHttpClient()
            val request =
                Request
                    .Builder()
                    .url("https://api.github.com/repos/SwitchToWork/Pinterest/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Pinit")
                    .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string().orEmpty())
                GithubRelease(
                    tag = json.optString("tag_name").removePrefix("v"),
                    name = json.optString("name"),
                    body = json.optString("body"),
                    url = json.optString("html_url"),
                )
            }
        }.getOrNull()
    }

/** Check for updates: the newest GitHub release of the repository, against the installed build. */
@Composable
fun UpdateScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var latest by remember { mutableStateOf<GithubRelease?>(null) }
    var checking by remember { mutableStateOf(true) }
    var checked by remember { mutableStateOf(false) }

    fun check() {
        checking = true
        checked = false
        scope.launch {
            latest = fetchLatestRelease()
            checking = false
            checked = true
        }
    }

    LaunchedEffect(Unit) { check() }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Update", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            PebbleCard {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                    Text(text = "Pinit ${BuildConfig.VERSION_NAME}", style = PebbleType.sheetTitle, color = pebble.ink)
                    Text(
                        text = "Installed on this device",
                        style = PebbleType.caption,
                        color = pebble.muted,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))

            val release = latest
            when {
                checking -> {
                    Text(
                        text = "Checking GitHub for a newer build…",
                        style = PebbleType.body,
                        color = pebble.muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                checked && release == null -> {
                    Text(
                        text = "No release is published yet, so this build is the newest there is.",
                        style = PebbleType.body,
                        color = pebble.muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                release != null && release.tag.isNotBlank() && release.tag != BuildConfig.VERSION_NAME -> {
                    PebbleCard {
                        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                            Text(
                                text = "Pinit ${release.tag} is out",
                                style = PebbleType.row,
                                color = pebble.accentDeep,
                            )
                            if (release.body.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(text = release.body, style = PebbleType.body, color = pebble.muted)
                            }
                            Spacer(Modifier.height(12.dp))
                            PebbleActionButton(
                                text = "Download on GitHub",
                                onClick = { uriHandler.openUri(release.url) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                release != null -> {
                    Text(
                        text = "You are on the latest build.",
                        style = PebbleType.body,
                        color = pebble.muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            PebbleActionButton(
                text = if (checking) "Checking…" else "Check again",
                onClick = { check() },
                enabled = !checking,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
