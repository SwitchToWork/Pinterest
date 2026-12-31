package com.pebblify.pinit.ui.pebble

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The app's top bar on a root tab, the way PebbleTube draws it: the page's name in
 * Pebble's title size, the bar sitting on the page itself rather than lifting or
 * tinting as content scrolls, and no window insets of its own (the root already
 * applied them).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PebbleTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val pal = pebble
    TopAppBar(
        modifier = modifier.padding(bottom = 6.dp),
        title = {
            Column {
                Text(
                    text = title,
                    style = PebbleType.title,
                    color = pal.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = PebbleType.eyebrow,
                        color = pal.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        navigationIcon = {
            when {
                leading != null -> leading()
                onBack != null -> {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = PebblifyIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = pal.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        actions = actions,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = pal.bg,
                scrolledContainerColor = pal.bg,
                titleContentColor = pal.ink,
                navigationIconContentColor = pal.muted,
                actionIconContentColor = pal.muted,
            ),
        windowInsets = WindowInsets(0.dp),
    )
}
