package com.pebblify.pinit.ui.components.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.ui.pebble.PebbleTopBar

/** Air between the top bar and the first row of a settings page. */
private val SettingsTopSpacing = 8.dp

private val SettingsHorizontalPadding = 20.dp

private val SettingsBottomSpacing = 32.dp

private val SettingsRowGap = 8.dp

/**
 * PebbleTube's settings-page frame, kept for the pages ported from it whole: the top bar, one lazy
 * column, and the `item(key) { … }` DSL those pages are written in.
 */
@Composable
fun SettingsPage(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    highlight: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    header: (@Composable () -> Unit)? = null,
    snackbarHostState: SnackbarHostState? = null,
    listState: LazyListState = rememberLazyListState(),
    content: SettingsListScope.() -> Unit,
) {
    val keys = remember { SettingsKeyRecorder() }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = { PebbleTopBar(title = title, eyebrow = subtitle, onBack = onBack, actions = actions) },
        snackbarHost = { snackbarHostState?.let { SnackbarHost(it) } },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (header != null) {
                header()
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(SettingsRowGap),
                contentPadding =
                    PaddingValues(
                        top = SettingsTopSpacing,
                        bottom = SettingsBottomSpacing,
                    ),
            ) {
                keys.reset()
                SettingsListScope(this, keys).content()
            }
        }
    }
}

/** The item keys a [SettingsPage] emitted, in order. */
class SettingsKeyRecorder {
    private val keys = mutableListOf<String>()

    fun reset() = keys.clear()

    fun add(key: String): String {
        val occurrence = keys.count { it == key }
        keys += key
        return if (occurrence == 0) key else "$key#$occurrence"
    }

    fun indexOf(key: String): Int = keys.indexOf(key)
}

/** The `item(key) { … }` DSL a ported settings page is written in. */
class SettingsListScope internal constructor(
    private val lazy: androidx.compose.foundation.lazy.LazyListScope,
    private val keys: SettingsKeyRecorder,
) {
    /** A free-standing item, such as a preview card or a notice between groups. */
    fun item(
        key: String,
        content: @Composable () -> Unit,
    ) {
        lazy.item(key = keys.add(key)) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = SettingsHorizontalPadding)) {
                content()
            }
        }
    }
}
