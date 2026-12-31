package com.pebblify.pinit.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.pebblify.pinit.PinitGraph
import com.pebblify.pinit.ui.components.PinitTopBar
import com.pebblify.pinit.ui.theme.PebbleType
import com.pebblify.pinit.ui.theme.pebble
import kotlinx.coroutines.launch

/**
 * Sign in the same way PebbleTube signs in to YouTube: a real Pinterest login
 * page in a WebView, and the cookies that page ends up with are the session.
 *
 * Nothing is typed into this app's own fields — the page is Pinterest's own,
 * so a password never passes through Pinit.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(graph: PinitGraph, onSignedIn: () -> Unit) {
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun finish(cookies: String) {
        if (working) return
        working = true
        error = null
        scope.launch {
            graph.session.adoptCookies(cookies)
            try {
                graph.client.bootstrap()
                val me = graph.client.me()
                graph.session.saveProfile(me.username, me.fullName, me.avatar.orEmpty())
                graph.loggedIn = true
                onSignedIn()
            } catch (e: Exception) {
                error = e.message ?: "Could not finish signing in"
                working = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(pebble.bg)) {
        PinitTopBar(title = "Sign in to Pinterest")
        Text(
            text = "Log in on Pinterest's own page. Pinit keeps only the session cookies, the same way it would keep a browser session.",
            style = PebbleType.caption,
            color = pebble.muted,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        if (error != null) {
            Text(
                text = error.orEmpty(),
                style = PebbleType.body,
                color = pebble.danger,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient =
                            object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    val cookies =
                                        CookieManager.getInstance().getCookie("https://www.pinterest.com")
                                            ?: return
                                    // `_auth=1` is the cookie Pinterest sets on a real login.
                                    if (cookies.contains("_auth=1")) finish(cookies)
                                }
                            }
                        loadUrl("https://www.pinterest.com/login/")
                    }
                },
            )
            if (working) {
                Box(
                    modifier = Modifier.fillMaxSize().background(pebble.bg),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = pebble.accent)
                }
            }
        }
    }
}
