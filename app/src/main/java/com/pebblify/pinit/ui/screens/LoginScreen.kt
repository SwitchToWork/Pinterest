package com.pebblify.pinit.ui.screens

import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.clickable
import com.pebblify.pinit.ui.pebble.PebbleDim
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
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
import com.pebblify.pinit.ui.components.shared.PebbleSpinner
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
import com.pebblify.pinit.ui.components.shared.PebbleActionButton
import com.pebblify.pinit.ui.pebble.PebbleTopBar
import com.pebblify.pinit.ui.pebble.PebbleType
import com.pebblify.pinit.ui.pebble.pebble
import kotlinx.coroutines.launch

/** Where the login page lives: the session is read back from these origins. */
private val COOKIE_ORIGINS =
    listOf(
        "https://www.pinterest.com",
        "https://id.pinterest.com",
        "https://www.pinterest.co.uk",
    )

/** Pages that are still part of signing in; a page here never counts as a finished login. */
private val LOGIN_PATHS = listOf("/login", "/signup", "/password", "/email", "/reset", "/oauth")

/**
 * Sign in the same way PebbleTube signs in to YouTube: a real Pinterest login
 * page in a WebView, and the cookies that page ends up with are the session.
 *
 * Pinterest's login does not always land back on a page the app can recognise
 * as "signed in", so the screen never relies on that alone:
 *  - every finished page is checked quietly against the session (a real API
 *    call), and
 *  - the "Continue with this session" button is always there to read the
 *    cookies the WebView holds right now, whatever page it is on.
 *
 * Nothing is typed into this app's own fields — the page is Pinterest's own,
 * so a password never passes through Pinit.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginScreen(graph: PinitGraph, onSignedIn: () -> Unit, onBrowseAsGuest: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var webView by remember { mutableStateOf<WebView?>(null) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    /** Every cookie the WebView holds for Pinterest, merged into one header string. */
    fun readCookies(view: WebView?): String {
        val manager = CookieManager.getInstance()
        manager.flush()
        val jar = LinkedHashMap<String, String>()
        val origins = listOfNotNull(view?.url) + COOKIE_ORIGINS
        for (origin in origins) {
            val raw = manager.getCookie(origin) ?: continue
            for (part in raw.split(";")) {
                val index = part.indexOf('=')
                if (index > 0) jar[part.substring(0, index).trim()] = part.substring(index + 1).trim()
            }
        }
        return jar.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    /**
     * Takes the cookies the WebView has right now as the session and proves
     * them with a real call. [report] shows the reason on screen; the quiet
     * page-load check leaves the page alone when it fails.
     */
    fun useSession(view: WebView?, report: Boolean) {
        if (working) return
        val cookies = readCookies(view)
        if (cookies.isBlank()) {
            if (report) error = "No Pinterest session yet — finish logging in on the page first."
            return
        }
        working = true
        error = null
        scope.launch {
            graph.session.adoptCookies(cookies)
            try {
                graph.client.bootstrap()
                val me = graph.client.me()
                if (me.username.isBlank()) throw IllegalStateException("Pinterest did not return the account name")
                graph.session.saveProfile(me.username, me.fullName, me.avatar.orEmpty())
                graph.loggedIn = true
                onSignedIn()
            } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
                if (report) error = e.message ?: "Could not use this session"
                working = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(pebble.bg)) {
        PebbleTopBar(title = "Sign in", eyebrow = "Pinterest")
        Text(
            text = "Log in on Pinterest's own page. When you are signed in, tap “Continue with this session”.",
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
                        // A phone browser identity, so Pinterest serves its touch layout rather than the desktop page.
                        settings.userAgentString =
                            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
                            "Chrome/152.0.0.0 Mobile Safari/537.36"
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webViewClient =
                            object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    val path = url.orEmpty()
                                    if (LOGIN_PATHS.any { path.contains(it) }) return
                                    // Quietly try the session this page now holds.
                                    useSession(view, report = false)
                                }
                            }
                        webView = this
                        loadUrl("https://www.pinterest.com/login/")
                    }
                },
            )
            if (working) {
                Box(
                    modifier = Modifier.fillMaxSize().background(pebble.bg),
                    contentAlignment = Alignment.Center,
                ) {
                    PebbleSpinner()
                }
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = PebbleDim.card, topEnd = PebbleDim.card))
                    .background(pebble.card)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            PebbleActionButton(
                text = "Continue with this session",
                onClick = { useSession(webView, report = true) },
                enabled = !working,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Browse without an account",
                style = PebbleType.row,
                color = pebble.accent,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PebbleDim.pill))
                        .clickable(onClick = onBrowseAsGuest)
                        .padding(vertical = 12.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}
