package com.pebblify.pinit.ui.screens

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
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(username, followers, reload) {
        loading = true
        error = null
        try {
            users = if (followers) graph.client.followers(username) else graph.client.following(username)
        } catch (e: Exception) {
            error = e.message ?: "Could not load this list"
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = if (followers) "Followers" else "Following", onBack = onBack)
        when {
            loading && users.isEmpty() -> LoadingBox()
            users.isEmpty() && error != null -> ErrorBox(error.orEmpty(), { reload += 1 })
            users.isEmpty() -> EmptyBox(
                title = if (followers) "No followers yet" else "Not following anyone",
                message = "People appear here once the account follows or is followed.",
            )
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    items(users, key = { it.username }) { user ->
                        PebbleNavRow(
                            leading = { Avatar(url = user.avatar, name = user.displayName) },
                            title = user.displayName,
                            subtitle = "@${user.username} · ${user.followers} followers",
                            chevron = true,
                            onClick = { scope.launch { onOpenUser(user.username) } },
                        )
                    }
                }
            }
        }
    }
}
