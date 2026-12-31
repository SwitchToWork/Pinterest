@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.pebblify.pinit.ui.taste

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.components.shared.PebbleChip
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val RADAR_RINGS = 4
private const val RADAR_FILL = 0.86f
private const val PROFILE_FILL_ALPHA = 0.28f
private val START_ANGLE = -PI / 2

/**
 * PebbleTube's "Your taste" page, on Pinit's own signals: the persona the taste adds up to, the
 * taste shape drawn twice (the whole profile filled, what was looked at lately outlined), and a
 * meter per trait. Everything is read from the device, so it works with no account at all.
 */
@Composable
fun TasteScreen(graph: PinitGraph, onBack: () -> Unit) {
    val context = LocalContext.current
    val taste = remember { readTaste(graph) }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "Your taste", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // The persona: its glyph on a tonal tile, its name and line, and the maturity meter.
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(pebble.card)
                        .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(pebble.soft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = taste.persona.icon, style = PebbleType.title)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = taste.persona.title, style = PebbleType.sheetTitle, color = pebble.ink)
                        Text(text = taste.persona.description, style = PebbleType.body, color = pebble.muted)
                    }
                }
                Meter(label = "Profile maturity", value = taste.maturity)
            }

            Text(
                text = "Taste shape",
                style = PebbleType.row,
                color = pebble.ink,
                modifier = Modifier.padding(top = 4.dp),
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(pebble.card)
                        .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TasteRadar(
                    profile = taste.traits,
                    now = taste.recent,
                    modifier =
                        Modifier
                            .widthIn(max = 280.dp)
                            .fillMaxWidth()
                            .aspectRatio(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendItem("Profile", pebble.accent)
                    LegendItem("Now", pebble.muted)
                }
                Text(
                    text = "Your profile against what you looked at lately",
                    style = PebbleType.caption,
                    color = pebble.muted,
                    textAlign = TextAlign.Center,
                )
            }

            // One meter per trait, then the three summary meters.
            taste.traits.forEach { trait ->
                MeterRow(label = trait.name, value = trait.value)
            }
            MeterRow(label = "Variety", value = taste.variety)
            MeterRow(label = "Freshness", value = taste.freshness)
            MeterRow(label = "Depth", value = taste.depth)

            if (taste.topics.isNotEmpty()) {
                Text(
                    text = "What your feed is built from",
                    style = PebbleType.row,
                    color = pebble.ink,
                    modifier = Modifier.padding(top = 4.dp),
                )
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    taste.topics.forEach { topic -> PebbleChip(label = topic, selected = true, onClick = {}) }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Meter(label: String, value: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(text = label, style = PebbleType.caption, color = pebble.ink, modifier = Modifier.weight(1f))
            Text(text = value.percentLabel(), style = PebbleType.caption, color = pebble.muted)
        }
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}

@Composable
private fun MeterRow(label: String, value: Float) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(pebble.card)
                .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text = label, style = PebbleType.row, color = pebble.ink, modifier = Modifier.weight(1f))
            Text(text = value.percentLabel(), style = PebbleType.caption, color = pebble.muted)
        }
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(text = label, style = PebbleType.caption, color = pebble.ink)
    }
}

/** The five-or-six-axis radar: the profile filled, the recent shape outlined. */
@Composable
private fun TasteRadar(profile: List<TasteTrait>, now: List<TasteTrait>, modifier: Modifier = Modifier) {
    val grid = pebble.hair
    val fill = pebble.accent
    val outline = pebble.muted
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f * RADAR_FILL
        val axes = profile.size
        if (axes < 3) return@Canvas
        val gridStroke = Stroke(width = 1.dp.toPx())
        val lineStroke = Stroke(width = 2.dp.toPx())

        for (ring in 1..RADAR_RINGS) {
            val path = polygonPath(center, radius * ring / RADAR_RINGS, List(axes) { 1f })
            drawPath(path, grid, style = gridStroke)
        }
        for (index in 0 until axes) {
            drawLine(grid, center, center + direction(index, axes) * radius, strokeWidth = gridStroke.width)
        }
        val profilePath = polygonPath(center, radius, profile.map { it.value.coerceIn(0f, 1f) })
        drawPath(profilePath, fill.copy(alpha = PROFILE_FILL_ALPHA))
        drawPath(profilePath, fill, style = lineStroke)
        if (now.size == axes) {
            val nowPath = polygonPath(center, radius, now.map { it.value.coerceIn(0f, 1f) })
            drawPath(nowPath, outline, style = lineStroke)
        }
    }
}

private fun direction(index: Int, axes: Int): Offset {
    val angle = START_ANGLE + (2 * PI * index / axes)
    return Offset(cos(angle).toFloat(), sin(angle).toFloat())
}

private fun polygonPath(center: Offset, radius: Float, values: List<Float>): Path {
    val path = Path()
    values.forEachIndexed { index, value ->
        val point = center + direction(index, values.size) * (radius * value)
        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    path.close()
    return path
}

internal fun Float.percentLabel(): String = "${(coerceIn(0f, 1f) * 100).roundToInt()}%"
