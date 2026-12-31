package com.pebblify.pinit.ui.screens.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.data.DiagnosticResult
import com.pebblify.pinit.data.runDiagnostics
import com.pebblify.pinit.ui.components.LoadingBox
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/**
 * Diagnostics: every endpoint Pinit uses, called against the signed-in account, with the answer
 * each one gave. A failed line carries Pinterest's own HTTP code and the resource that answered.
 */
@Composable
fun DiagnosticsScreen(graph: PinitGraph, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var results by remember { mutableStateOf(listOf<DiagnosticResult>()) }
    var running by remember { mutableStateOf(false) }

    fun run() {
        if (running) return
        running = true
        scope.launch {
            results = runDiagnostics(graph.client, graph.session)
            running = false
        }
    }

    LaunchedEffect(Unit) { run() }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Diagnostics", onBack = onBack)
        if (results.isEmpty() && running) {
            LoadingBox()
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            ) {
                item {
                    Text(
                        text =
                            "Every endpoint Pinit uses, called against your account. A failed line carries " +
                                "the HTTP code and the resource that answered — send it over and it can be fixed.",
                        style = PebbleType.body,
                        color = pebble.muted,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                items(results, key = { it.label }) { result ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(PebbleDim.panel))
                                .background(pebble.card)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (result.ok) PebblifyIcons.CheckCircle else PebblifyIcons.Alert,
                                contentDescription = null,
                                tint = if (result.ok) pebble.accent else pebble.danger,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = result.label, style = PebbleType.row, color = pebble.ink)
                            Text(
                                text = result.detail,
                                style = PebbleType.caption,
                                color = if (result.ok) pebble.muted else pebble.danger,
                            )
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(12.dp))
                    PebbleActionButton(
                        text = if (running) "Running…" else "Run again",
                        onClick = { run() },
                        enabled = !running,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
