package com.pebblify.pinit.ui.screens

import androidx.compose.foundation.layout.padding
import com.pebblify.pinit.ui.pebble.PebbleSegmented
import kotlinx.coroutines.CancellationException
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.PebblePill
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.User
import com.pebblify.pinit.ui.components.Avatar
import com.pebblify.pinit.ui.components.EmptyBox
import com.pebblify.pinit.ui.components.ErrorBox
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.pebble.PebbleNavRow
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import kotlinx.coroutines.launch

/** Followers or Following of an account: a list of people, each opening their profile. */
@Composable
fun PeopleScreen(
    graph: PinitGraph,
    username: String,
    followers: Boolean,
    onBack: () -> Unit,
    onOpenUser: (String) -> Unit,
) {
    var users by remember { mutableStateOf(listOf<User>()) }
    // Both lists are one tap apart: the switch swaps Followers and Following on this page.
    var showFollowers by remember(followers) { mutableStateOf(followers) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Whose Follow button is on, by username: a list has no other way to know who is followed.
    val followed = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(username, showFollowers, reload) {
        loading = true
        error = null
        try {
            users = if (showFollowers) graph.client.followers(username) else graph.client.following(username)
            // A following list starts with everyone followed; a followers list starts unknown, so
            // each row offers Follow until it is tapped.
            users.forEach { followed[it.username] = !showFollowers }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Could not load this list"
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = if (showFollowers) "Followers" else "Following", onBack = onBack)
        PebbleSegmented(
            options = listOf("Followers", "Following"),
            selected = if (showFollowers) 0 else 1,
            onSelect = { showFollowers = it == 0 },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        when {
            loading && users.isEmpty() -> LoadingBox()
            users.isEmpty() && error != null -> ErrorBox(error.orEmpty(), { reload += 1 })
            users.isEmpty() -> EmptyBox(
                title = if (showFollowers) "No followers yet" else "Not following anyone",
                message = "People appear here once the account follows or is followed.",
            )
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(users, key = { it.username }) { user ->
                        val isFollowed = followed[user.username] == true
                        PebbleNavRow(
                            leading = { Avatar(url = user.avatar, name = user.displayName) },
                            title = user.displayName,
                            subtitle =
                                "@${user.username} · ${user.followers} followers" +
                                    (user.about.takeIf { it.isNotBlank() }?.let { "\n$it" } ?: ""),
                            trailing = {
                                if (user.username != graph.session.username && user.id.isNotBlank()) {
                                    PebblePill(
                                        text = if (isFollowed) "Following" else "Follow",
                                        selected = isFollowed,
                                        icon = if (isFollowed) PebblifyIcons.Check else PebblifyIcons.PersonAdd,
                                        onClick = {
                                            if (!graph.loggedIn) {
                                                followed[user.username] = graph.toggleLocalFollow(user.username)
                                            } else scope.launch {
                                                val target = !isFollowed
                                                runCatching { graph.client.followUser(user.id, target) }
                                                    .onSuccess { followed[user.username] = target }
                                                    .onFailure {
                                                        Toast
                                                            .makeText(
                                                                context,
                                                                it.message ?: "Could not update the follow",
                                                                Toast.LENGTH_SHORT,
                                                            ).show()
                                                    }
                                            }
                                        },
                                    )
                                }
                            },
                            chevron = true,
                            onClick = { scope.launch { onOpenUser(user.username) } },
                        )
                    }
                }
            }
        }
    }
}
