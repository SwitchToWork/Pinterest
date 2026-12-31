package com.pebblify.pinit.ui.screens

import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.layout.width
import com.pebblify.pinit.ui.pebble.PebblePill
import com.pebblify.pinit.ui.components.Avatar
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.UserSettings
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleSwitch
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/**
 * Pinterest's Edit profile page: the name, username, about, location and website the account
 * carries, saved through `UserSettingsResource/update` — the call Pinterest's own settings form
 * makes. The switch hides the profile from search engines (`exclude_from_search`).
 */
@Composable
fun EditProfileScreen(graph: PinitGraph, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf<UserSettings?>(null) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var exclude by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var photoBusy by remember { mutableStateOf(false) }
    var avatar by remember { mutableStateOf(graph.session.avatarUrl) }

    suspend fun load() {
        loading = true
        error = null
        try {
            val loaded = graph.client.userSettings()
            settings = loaded
            firstName = loaded.firstName
            lastName = loaded.lastName
            username = loaded.username
            about = loaded.about
            location = loaded.location
            website = loaded.website
            exclude = loaded.excludeFromSearch
            email = loaded.email
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load your account settings"
        }
        loading = false
    }

    LaunchedEffect(Unit) { load() }

    // The phone's photo picker, for the profile picture: it is uploaded straight away.
    val pickPhoto =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null && !photoBusy) {
                photoBusy = true
                error = null
                scope.launch {
                    try {
                        val bytes =
                            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                ?: throw IllegalStateException("Could not read that photo")
                        val saved = graph.client.uploadProfilePhoto(bytes)
                        settings = saved
                        // The new picture's own address comes back on the profile, not the upload.
                        val me = runCatching { graph.client.me() }.getOrNull()
                        if (me != null) {
                            avatar = me.avatar ?: avatar
                            graph.session.saveProfile(me.username, me.fullName, me.avatar.orEmpty())
                        }
                        Toast.makeText(context, "Profile photo changed", Toast.LENGTH_SHORT).show()
                    } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                        error = e.message ?: "Could not change the photo"
                    }
                    photoBusy = false
                }
            }
        }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Edit profile", onBack = onBack)
        when {
            loading && settings == null -> LoadingBox()
            settings == null && error != null -> ErrorBox(error.orEmpty(), { scope.launch { load() } })
            else -> {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                ) {
                    if (error != null) {
                        Text(
                            text = error.orEmpty(),
                            style = PebbleType.body,
                            color = pebble.danger,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(url = avatar, name = firstName.ifBlank { username }, size = 64.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Profile photo", style = PebbleType.row, color = pebble.ink)
                            Text(
                                text = if (photoBusy) "Uploading…" else "A photo of you, shown on your profile",
                                style = PebbleType.caption,
                                color = pebble.muted,
                            )
                        }
                        PebblePill(
                            text = if (photoBusy) "Wait…" else "Change",
                            onClick = {
                                if (!photoBusy) {
                                    pickPhoto.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }
                            },
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    CreateField(
                        label = "First name",
                        value = firstName,
                        onValueChange = { firstName = it },
                        placeholder = "Your first name",
                        singleLine = true,
                    )
                    Spacer(Modifier.height(10.dp))
                    CreateField(
                        label = "Last name",
                        value = lastName,
                        onValueChange = { lastName = it },
                        placeholder = "Your last name",
                        singleLine = true,
                    )
                    Spacer(Modifier.height(10.dp))
                    CreateField(
                        label = "Username",
                        value = username,
                        onValueChange = { username = it.trim().lowercase() },
                        placeholder = "yourname",
                        singleLine = true,
                    )
                    Spacer(Modifier.height(10.dp))
                    CreateField(
                        label = "About",
                        value = about,
                        onValueChange = { about = it },
                        placeholder = "Tell people a little about yourself",
                        maxLength = 500,
                        minHeight = 96.dp,
                    )
                    Spacer(Modifier.height(10.dp))
                    CreateField(
                        label = "Location",
                        value = location,
                        onValueChange = { location = it },
                        placeholder = "Where you are",
                        singleLine = true,
                    )
                    Spacer(Modifier.height(10.dp))
                    CreateField(
                        label = "Website",
                        value = website,
                        onValueChange = { website = it },
                        placeholder = "https://…",
                        singleLine = true,
                    )
                    Spacer(Modifier.height(10.dp))
                    CreateField(
                        label = "Email",
                        value = email,
                        onValueChange = { email = it },
                        placeholder = "you@example.com",
                        singleLine = true,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Hide my profile from search engines", style = PebbleType.row, color = pebble.ink)
                            Text(
                                text = "Pinterest will not list your profile in search results",
                                style = PebbleType.caption,
                                color = pebble.muted,
                            )
                        }
                        PebbleSwitch(checked = exclude, onCheckedChange = { exclude = it })
                    }
                    Spacer(Modifier.height(16.dp))
                    settings?.let { current ->
                        val parts =
                            listOfNotNull(
                                current.email.takeIf { it.isNotBlank() }?.let { "Email $it" },
                                current.country.takeIf { it.isNotBlank() }?.let { "Country $it" },
                                current.locale.takeIf { it.isNotBlank() }?.let { "Locale $it" },
                                current.accountType.takeIf { it.isNotBlank() }?.let { "Account $it" },
                            )
                        if (parts.isNotEmpty()) {
                            Text(
                                text = parts.joinToString(" · "),
                                style = PebbleType.caption,
                                color = pebble.muted,
                                modifier = Modifier.padding(start = 4.dp, bottom = PebbleDim.gutter),
                            )
                        }
                    }
                }
                // Save is pinned to the foot of the page, in thumb reach, instead of sitting at the
                // end of a form the thumb had to scroll all the way down first.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PebbleActionButton(
                        text = if (saving) "Saving…" else "Save",
                        enabled = !saving && username.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            saving = true
                            error = null
                            scope.launch {
                                try {
                                    val saved =
                                        graph.client.updateProfile(
                                            firstName = firstName.trim(),
                                            lastName = lastName.trim(),
                                            username = username.trim(),
                                            about = about.trim(),
                                            location = location.trim(),
                                            website = website.trim(),
                                            excludeFromSearch = exclude,
                                            email = email.trim().takeIf { it.isNotBlank() && it != settings?.email },
                                        )
                                    settings = saved
                                    graph.session.saveProfile(saved.username, saved.fullName, graph.session.avatarUrl.orEmpty())
                                    Toast.makeText(context, "Profile saved", Toast.LENGTH_SHORT).show()
                                    onBack()
                                } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                                    error = e.message ?: "Could not save the profile"
                                }
                                saving = false
                            }
                        },
                    )
                }
            }
        }
    }
}
