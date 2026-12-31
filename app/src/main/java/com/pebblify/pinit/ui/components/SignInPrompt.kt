package com.pebblify.pinit.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble

/**
 * What an account tab shows when the app is being used without a Pinterest account: the page's
 * name and one line on what signing in adds, with the way to do it.
 */
@Composable
fun SignInPrompt(
    title: String,
    message: String,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = PebbleType.title, color = pebble.ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text = message, style = PebbleType.body, color = pebble.muted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        PebbleActionButton(
            text = "Sign in to Pinterest",
            onClick = onSignIn,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
