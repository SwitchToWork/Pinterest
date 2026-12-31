package com.pebblify.pinit.ui.screens

import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import android.widget.Toast
import com.pebblify.pinit.platform.AppIconController
import com.pebblify.pinit.ui.AppIcons
import com.pebblify.pinit.ui.pebble.PebbleDim
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.PebblifyIcons
import com.pebblify.pinit.ui.pebble.pebble

/** The launcher icon picker: the heart in ten styles, one tap to switch the home-screen icon. */
@Composable
fun AppIconScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val controller = remember { AppIconController(context) }
    var selected by remember { mutableStateOf(controller.selectedSuffix()) }
    var activeName by remember { mutableStateOf(controller.activeName()) }

    Column(modifier = Modifier.fillMaxSize()) {
        PebbleTopBar(title = "App icon", onBack = onBack)
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text =
                        "Twelve styles of the BookmarkHeart icon, dark and light. The home screen icon changes as soon as " +
                            "you pick one — some launchers take a moment, or need a restart.",
                    style = PebbleType.body,
                    color = pebble.muted,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            items(AppIcons.ALL, key = { it.suffix }) { icon ->
                val active = icon.suffix == selected
                val bg = colorResource(icon.colorRes)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PebbleDim.card))
                            .background(pebble.card)
                            .then(
                                if (active) {
                                    Modifier.border(2.dp, pebble.accent, RoundedCornerShape(PebbleDim.card))
                                } else {
                                    Modifier
                                },
                            ).clickable {
                                controller.apply(icon.suffix)
                                selected = icon.suffix
                                activeName = controller.activeName()
                                Toast
                                    .makeText(context, "${icon.name} icon set — check your home screen", Toast.LENGTH_SHORT)
                                    .show()
                            }.padding(vertical = 14.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth(0.72f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(28.dp))
                                .background(bg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = PebblifyIcons.BookmarkHeart,
                            contentDescription = null,
                            tint = if (icon.darkGlyph) Color(0xFF1D2A17) else Color.White,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = icon.name,
                        style = PebbleType.caption,
                        color = pebble.ink,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    Text(
                        text = "Launcher icon set to: $activeName",
                        style = PebbleType.caption,
                        color = pebble.muted,
                    )
                    Spacer(Modifier.height(10.dp))
                    PebbleActionButton(
                        text = "Restart the app to apply",
                        onClick = { controller.restart() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
