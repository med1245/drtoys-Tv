package com.zamantv.tv.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.webkit.ServiceWorkerClientCompat
import androidx.webkit.ServiceWorkerControllerCompat
import androidx.webkit.WebViewFeature
import com.zamantv.tv.ui.theme.Amber
import com.zamantv.tv.ui.theme.Cream
import com.zamantv.tv.ui.theme.Ink
import com.zamantv.tv.ui.theme.Muted
import com.zamantv.tv.ui.theme.Panel
import com.zamantv.tv.ui.theme.SignalRed
import com.zamantv.tv.web.ORIGINAL_SITE_HOST
import com.zamantv.tv.web.ORIGINAL_SITE_URL
import com.zamantv.tv.web.OriginalSiteController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A modern phone Chrome user agent. The site and its hosting are tuned for real
 * browsers; WebView's default UA contains "wv" and makes some servers/CDNs and
 * the site's own player treat the session as a low-capability client, which
 * correlates with the playback cutting out after a few seconds. Using a phone
 * Chrome UA keeps the session indistinguishable from the browser where playback
 * is known to work.
 */
private const val PHONE_CHROME_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 13; SM-G991B) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/124.0.0.0 Mobile Safari/537.36"

/**
 * The original Zaman TV website, full screen inside the native television app.
 *
 * There is no browser chrome: no address bar, tabs or navigation buttons. Cookies, DOM
 * and session storage and the site's own service worker are enabled, so its authorized
 * session and player behave exactly as in a normal browser. Media requests are left
 * completely alone — the website owns its player and its playback.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OriginalSiteScreen(
    controller: OriginalSiteController,
    showMenu: Boolean,
    showDiagnostics: Boolean,
    onMenu: (Boolean) -> Unit,
    onShowDiagnostics: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchToNative: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var loading by remember { mutableStateOf(true) }
    var progress by remember { mutableIntStateOf(0) }
    var failure by remember { mutableStateOf<SiteFailure?>(null) }
    var hintVisible by remember { mutableStateOf(true) }

    val host = remember { FrameLayout(context) }
    val fullscreen = remember { FullscreenHolder() }

    val webView: WebView? = remember {
        runCatching {
        val view = WebView(context)
        view.setBackgroundColor(android.graphics.Color.BLACK)
        view.overScrollMode = View.OVER_SCROLL_NEVER
        view.isHorizontalScrollBarEnabled = false
        view.isVerticalScrollBarEnabled = false
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.setOnLongClickListener { true }

        view.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            // The site starts its own player once the television is switched on.
            mediaPlaybackRequiresUserGesture = false
            javaScriptCanOpenWindowsAutomatically = false
            allowFileAccess = false
            allowContentAccess = false
            builtInZoomControls = false
            displayZoomControls = false
            setSupportZoom(false)
            useWideViewPort = true
            loadWithOverviewMode = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            textZoom = 100
            // Behave like a real phone browser: many hosts and the site's own
            // player branch on the user agent, and WebView's default UA makes
            // some servers/CDNs treat the request as a low-capability client.
            userAgentString = PHONE_CHROME_USER_AGENT
            loadsImagesAutomatically = true
            blockNetworkLoads = false
            setSupportMultipleWindows(false)
            // Keep the renderer responsive so media buffering is not starved.
            setRenderPriority(WebSettings.RenderPriority.HIGH)
            safeBrowsingEnabled = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                offscreenPreRaster = true
            }
        }
        // Force hardware acceleration for the WebView itself (the manifest flag
        // alone is not always enough on every TV build).
        view.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
        enableSiteServiceWorker(controller)

        view.webViewClient = object : WebViewClient() {
            override fun onPageStarted(page: WebView?, url: String?, favicon: Bitmap?) {
                loading = true
                failure = null
                controller.record("page", "loading ${shortUrl(url)}")
            }

            override fun onPageFinished(page: WebView?, url: String?) {
                loading = false
                progress = 100
                controller.record("page", "finished ${shortUrl(url)}")
                controller.injectTvFocusStyles()
                // Report the browser capabilities the site actually sees, so a
                // real-device run shows whether service workers / connection
                // info are available. No cookies, tokens or media URLs are read.
                page?.evaluateJavascript(
                    "(function(){try{console.info('zaman-diag', JSON.stringify({" +
                        "sw: !!(navigator.serviceWorker && navigator.serviceWorker.controller)," +
                        "connection: (navigator.connection && navigator.connection.effectiveType) || 'none'," +
                        "saveData: !!(navigator.connection && navigator.connection.saveData)," +
                        "ua: navigator.userAgent" +
                        "}));}catch(e){console.info('zaman-diag-error', e && e.message);}})()",
                    null
                )
                page?.requestFocus()
            }

            override fun shouldOverrideUrlLoading(
                page: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val hostName = uri.host.orEmpty()
                val sameSite = hostName.equals(ORIGINAL_SITE_HOST, ignoreCase = true) ||
                    hostName.equals("www.$ORIGINAL_SITE_HOST", ignoreCase = true)
                if (sameSite) return false
                // Android TV has no browser to hand off to; keep the user inside the app.
                controller.record("nav", "blocked external link to $hostName")
                return true
            }

            override fun onReceivedError(
                page: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                val description = error?.description?.toString().orEmpty()
                if (request?.isForMainFrame != true) {
                    controller.record("http", "resource failed: $description")
                    return
                }
                failure = SiteFailure(
                    code = error?.errorCode ?: 0,
                    reason = description.ifBlank { "The page could not be loaded." },
                    httpStatus = null
                )
                loading = false
            }

            override fun onReceivedHttpError(
                page: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                val status = errorResponse?.statusCode ?: 0
                controller.record("http", "$status ${shortUrl(request?.url?.toString())}")
                if (request?.isForMainFrame == true) {
                    failure = SiteFailure(
                        code = 0,
                        reason = errorResponse?.reasonPhrase ?: "HTTP $status",
                        httpStatus = status
                    )
                    loading = false
                }
            }
        }

        view.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                message ?: return true
                controller.record(
                    "console",
                    "${levelName(message.messageLevel())} ${message.message()} " +
                        "(${message.sourceId()}:${message.lineNumber()})"
                )
                return true
            }

            override fun onProgressChanged(page: WebView?, newProgress: Int) {
                progress = newProgress
                if (newProgress >= 90) loading = false
            }

            override fun onReceivedTitle(page: WebView?, title: String?) {
                controller.record("page", "title: ${title.orEmpty()}")
            }

            override fun onShowCustomView(customView: View?, callback: CustomViewCallback?) {
                if (customView == null || callback == null) return
                controller.record("fullscreen", "entered")
                if (fullscreen.view != null) {
                    callback.onCustomViewHidden()
                    return
                }
                fullscreen.view = customView
                fullscreen.callback = callback
                host.addView(
                    customView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                view.visibility = View.INVISIBLE
                host.requestFocus()
            }

            override fun onHideCustomView() {
                val customView = fullscreen.view ?: return
                controller.record("fullscreen", "exited")
                fullscreen.view = null
                host.removeView(customView)
                view.visibility = View.VISIBLE
                view.requestFocus()
                fullscreen.callback?.onCustomViewHidden()
                fullscreen.callback = null
            }
        }

        controller.attach(view)
        view.loadUrl(ORIGINAL_SITE_URL)
        view
        }.onFailure {
            controller.record("webview", "could not create a WebView: ${it.javaClass.simpleName}")
        }.getOrNull()
    }

    if (webView == null) {
        SiteUnavailable(onNative = onSwitchToNative)
        return
    }

    LaunchedEffect(Unit) {
        controller.record("session", "opening $ORIGINAL_SITE_URL")
    }

    // A website player must not keep decoding while the TV app is in the background.
    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    webView.onPause()
                    webView.pauseTimers()
                }
                Lifecycle.Event.ON_RESUME -> {
                    webView.onResume()
                    webView.resumeTimers()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(webView) {
        onDispose {
            controller.detach(webView)
            host.removeAllViews()
            webView.stopLoading()
            // Keep the website's session cookie across launches, like a browser profile.
            runCatching { CookieManager.getInstance().flush() }
            webView.destroy()
        }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(7_000)
        hintVisible = false
    }

    BackHandler {
        when {
            fullscreen.view != null ->
                webView.loadUrl("javascript:document.exitFullscreen&&document.exitFullscreen()")
            showDiagnostics -> onShowDiagnostics(false)
            showMenu -> onMenu(false)
            controller.canGoBack() -> controller.goBack()
            else -> onMenu(true)
        }
    }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                if (webView.parent == null) {
                    host.addView(
                        webView,
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    )
                }
                host
            }
        )

        if (loading && failure == null) {
            LoadingCard(progress)
        }

        failure?.let { problem ->
            FailureCard(
                failure = problem,
                onRetry = {
                    failure = null
                    loading = true
                    controller.reload()
                },
                onNative = onSwitchToNative,
                onDiagnostics = { onShowDiagnostics(true) }
            )
        }

        if (hintVisible && !showMenu && !showDiagnostics && failure == null) {
            Text(
                "PRESS BACK FOR THE ZAMAN TV MENU",
                color = Cream.copy(alpha = 0.72f),
                fontSize = 10.sp,
                letterSpacing = 2.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp)
                    .background(Ink.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }

        if (showMenu) {
            SiteMenu(
                onReload = {
                    onMenu(false)
                    failure = null
                    loading = true
                    controller.reload()
                },
                onDiagnostics = {
                    onMenu(false)
                    onShowDiagnostics(true)
                },
                onSettings = {
                    onMenu(false)
                    onOpenSettings()
                },
                onNative = {
                    onMenu(false)
                    onSwitchToNative()
                },
                onClose = { onMenu(false) }
            )
        }

        if (showDiagnostics) {
            SiteDiagnostics(controller = controller, onClose = { onShowDiagnostics(false) })
        }
    }
}

private data class SiteFailure(val code: Int, val reason: String, val httpStatus: Int?)

/** Some AOSP TV boxes ship without an Android System WebView package. Never crash for that. */
@Composable
private fun SiteUnavailable(onNative: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2030406)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .width(760.dp)
                .background(Panel)
                .border(1.dp, SignalRed.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "THIS TELEVISION HAS NO ANDROID WEBVIEW",
                color = SignalRed,
                fontSize = 15.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Original website mode needs the Android System WebView package. Install or update " +
                    "\"Android System WebView\" from the Play Store on this device, then reopen the app. " +
                    "The native player still works without it.",
                color = Cream,
                fontSize = 13.sp
            )
            FocusButton(onClick = onNative, accent = Amber) {
                Text(
                    "USE NATIVE PLAYER",
                    color = Cream,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
    }
}

private class FullscreenHolder {
    var view: View? = null
    var callback: WebChromeClient.CustomViewCallback? = null
}

private fun levelName(level: ConsoleMessage.MessageLevel): String = when (level) {
    ConsoleMessage.MessageLevel.ERROR -> "ERROR"
    ConsoleMessage.MessageLevel.WARNING -> "WARN"
    ConsoleMessage.MessageLevel.LOG -> "LOG"
    ConsoleMessage.MessageLevel.DEBUG -> "DEBUG"
    ConsoleMessage.MessageLevel.TIP -> "TIP"
    else -> "INFO"
}

private fun shortUrl(url: String?): String {
    if (url.isNullOrBlank()) return "about:blank"
    return runCatching {
        val parsed = android.net.Uri.parse(url)
        (parsed.path ?: "/").ifBlank { "/" }
    }.getOrDefault(url.take(120))
}

private fun enableSiteServiceWorker(controller: OriginalSiteController) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)) {
        controller.record("serviceWorker", "not supported by this WebView")
        return
    }
    runCatching {
        ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(
            object : ServiceWorkerClientCompat() {
                // Returning null lets the WebView handle the request exactly as a browser
                // would. Nothing is intercepted, rewritten or inspected.
                override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse? = null
            }
        )
    }.onFailure { controller.record("serviceWorker", "could not install client: ${it.javaClass.simpleName}") }
}

@Composable
private fun LoadingCard(progress: Int) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2030406)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "ZAMAN TV",
                color = Cream,
                fontSize = 30.sp,
                letterSpacing = 10.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "OPENING THE ORIGINAL WEBSITE",
                color = Amber,
                fontSize = 11.sp,
                letterSpacing = 3.sp
            )
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .width(320.dp)
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0, 100) / 100f)
                        .height(2.dp)
                        .background(Amber)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "drtoysjo.com/zamantv · $progress%",
                color = Muted,
                fontSize = 10.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun FailureCard(
    failure: SiteFailure,
    onRetry: () -> Unit,
    onNative: () -> Unit,
    onDiagnostics: () -> Unit
) {
    val (title, detail) = when (failure.httpStatus) {
        508 -> "THE WEBSITE IS OVER ITS HOSTING LIMIT" to
            "drtoysjo.com answered HTTP 508 (Resource Limit Is Reached). That is the website's own " +
            "server limit, not an app error — it clears itself, often within minutes."
        403 -> "THE WEBSITE REFUSED THIS DEVICE" to
            "HTTP 403. The site did not authorize this session. Reload, or try again later."
        404 -> "THE WEBSITE PAGE WAS NOT FOUND" to "HTTP 404."
        null -> "CANNOT REACH THE ORIGINAL WEBSITE" to failure.reason
        else -> "THE WEBSITE RETURNED HTTP ${failure.httpStatus}" to failure.reason
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2030406)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .width(760.dp)
                .background(Panel)
                .border(1.dp, SignalRed.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, color = SignalRed, fontSize = 15.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = Cream, fontSize = 13.sp)
            Text(
                "Code ${failure.code} · ${failure.reason}",
                color = Muted,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusButton(onClick = onRetry, accent = Amber) {
                    Text(
                        "RETRY",
                        color = Cream,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
                FocusButton(onClick = onDiagnostics, accent = Muted) {
                    Text(
                        "DIAGNOSTICS",
                        color = Cream,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
                FocusButton(onClick = onNative, accent = Muted) {
                    Text(
                        "NATIVE PLAYER",
                        color = Cream,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SiteMenu(
    onReload: () -> Unit,
    onDiagnostics: () -> Unit,
    onSettings: () -> Unit,
    onNative: () -> Unit,
    onClose: () -> Unit
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(120)
        runCatching { first.requestFocus() }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xB3000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .width(620.dp)
                .background(Panel)
                .border(1.dp, Amber.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                .padding(26.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text(
                "ZAMAN TV · ORIGINAL WEBSITE",
                color = Cream,
                fontSize = 17.sp,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                "The site's own player, channels and phone pairing are running in this window.",
                color = Muted,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            MenuRow("RELOAD THE WEBSITE", onReload)
            MenuRow("SITE DIAGNOSTICS", onDiagnostics)
            MenuRow("TELEVISION SETTINGS", onSettings)
            MenuRow("SWITCH TO NATIVE PLAYER", onNative)
            MenuRow("BACK TO THE SITE", onClose, first = first)
        }
    }
}

@Composable
private fun MenuRow(text: String, onClick: () -> Unit, first: FocusRequester? = null) {
    FocusButton(
        onClick = onClick,
        modifier = if (first != null) Modifier.fillMaxWidth().focusRequester(first) else Modifier.fillMaxWidth(),
        accent = Amber
    ) {
        Text(
            text,
            color = Cream,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 15.dp)
        )
    }
}

@Composable
private fun SiteDiagnostics(controller: OriginalSiteController, onClose: () -> Unit) {
    val log by controller.log.collectAsStateWithLifecycle()
    val probe by controller.probe.collectAsStateWithLifecycle()
    val clock = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(120)
        runCatching { first.requestFocus() }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2030406))
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 44.dp, vertical = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "ORIGINAL SITE · DIAGNOSTICS",
                    color = Cream,
                    fontSize = 18.sp,
                    letterSpacing = 3.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.width(16.dp))
                Text("${log.size} EVENTS", color = Amber, fontSize = 10.sp, letterSpacing = 2.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FocusButton(
                    onClick = { controller.probePlayback() },
                    modifier = Modifier.focusRequester(first),
                    accent = Amber
                ) {
                    Text(
                        "CHECK PLAYBACK",
                        color = Cream,
                        fontSize = 10.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
                FocusButton(onClick = { controller.clearLog() }, accent = Muted) {
                    Text(
                        "CLEAR LOG",
                        color = Cream,
                        fontSize = 10.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
                FocusButton(onClick = onClose, accent = Muted) {
                    Text(
                        "CLOSE",
                        color = Cream,
                        fontSize = 10.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                if (probe == null) {
                    "Tap CHECK PLAYBACK to read the site's own video elements (readyState, current clip, errors)."
                } else {
                    probe.orEmpty()
                },
                color = if (probe == null) Muted else Amber,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Ink)
                    .padding(12.dp)
            )
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Ink)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (log.isEmpty()) {
                    Text("No events yet.", color = Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                log.takeLast(120).forEach { entry ->
                    Text(
                        "${clock.format(Date(entry.timeMs))}  ${entry.tag.padEnd(9)} ${entry.text}",
                        color = when (entry.tag) {
                            "console" -> Cream.copy(alpha = 0.9f)
                            "http", "nav" -> SignalRed.copy(alpha = 0.9f)
                            else -> Muted
                        },
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}
