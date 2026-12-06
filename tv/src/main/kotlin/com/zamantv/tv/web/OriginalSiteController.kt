package com.zamantv.tv.web

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONTokener

/** Canonical address of the original Zaman TV website. Its own session is created by the site. */
const val ORIGINAL_SITE_URL = "https://drtoysjo.com/zamantv/"
const val ORIGINAL_SITE_HOST = "drtoysjo.com"

/**
 * The website's own television controls, captured from the page served on 6 Dec 2026.
 *
 * A command is a click on one of the site's existing buttons — the same thing a phone tap
 * or a D-pad OK press does. No selector here is invented, and nothing is rewritten or
 * extracted: the site keeps owning its player, its session and its media requests.
 */
enum class SiteControl(val elementId: String) {
    POWER("tv-btn-power"),
    CHANNEL_UP("tv-btn-ch-up"),
    CHANNEL_DOWN("tv-btn-ch-down"),
    VOLUME_UP("tv-btn-vol-up"),
    VOLUME_DOWN("tv-btn-vol-down"),
    PLAY_PAUSE("btn-play-toggle"),
    FULLSCREEN("tv-btn-fullscreen"),
    TV_MODE("tv-btn-tv-mode"),
    PAIR_PHONE("tv-auth-pair"),
    STATION_SPACETOON("btn-spacetoon"),
    STATION_MBC3("btn-mbc3"),
    STATION_ARTEENZ("btn-arteenz"),
    STATION_SPACEPOWER("btn-spacepower"),
}

data class SiteLogEntry(val timeMs: Long, val tag: String, val text: String)

/**
 * Owner of the site's WebView plus the diagnostic trail.
 *
 * Deliberately thin: it only clicks the site's own buttons, injects a focus outline so
 * D-pad focus is visible from a sofa, and reports what the page says. It never reads or
 * rewrites media requests, cookies or tokens.
 */
class OriginalSiteController {

    private var webView: WebView? = null
    private val main = Handler(Looper.getMainLooper())

    private val _log = MutableStateFlow<List<SiteLogEntry>>(emptyList())
    val log: StateFlow<List<SiteLogEntry>> = _log.asStateFlow()

    private val _probe = MutableStateFlow<String?>(null)
    val probe: StateFlow<String?> = _probe.asStateFlow()

    fun attach(view: WebView) {
        webView = view
    }

    fun detach(view: WebView) {
        if (webView === view) webView = null
    }

    fun click(control: SiteControl) {
        evaluate(
            "(function(){var el=document.getElementById('${control.elementId}');" +
                "if(!el){return 'missing';}el.click();return 'clicked';})()"
        ) { result ->
            if (result == "missing") {
                record("control", "Site control ${control.elementId} is not on this page (site version changed?)")
            }
        }
    }

    /** Closes the site's own dialogs/fullscreen; the site already listens for Escape. */
    fun pressEscape() {
        evaluate(
            "document.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true,cancelable:true}));'ok'"
        ) {}
    }

    fun reload() {
        webView?.reload()
    }

    fun canGoBack(): Boolean = webView?.canGoBack() == true

    fun goBack(): Boolean = webView?.let { if (it.canGoBack()) { it.goBack(); true } else false } ?: false

    fun injectTvFocusStyles() {
        evaluate(
            "(function(){try{var id='zaman-android-tv-focus';" +
                "var old=document.getElementById(id);if(old){old.remove();}" +
                "var s=document.createElement('style');s.id=id;" +
                "s.textContent=':focus{outline:3px solid #f5b942 !important;outline-offset:3px !important}';" +
                "document.head.appendChild(s);return 'ok';}catch(e){return 'err:'+e.message;}})()"
        ) {}
    }

    /**
     * Reports what the site's own player is doing — video element state only. The result
     * never contains cookies, tokens or request headers.
     */
    fun probePlayback() {
        evaluate(PROBE_JS) { raw ->
            val text = raw?.takeIf { it.isNotBlank() } ?: "The page did not return a probe result."
            _probe.value = text
            record("probe", text)
        }
    }

    fun clearLog() {
        _log.value = emptyList()
    }

    fun record(tag: String, text: String) {
        val clean = text.replace(WHITESPACE, " ").trim().take(MAX_ENTRY_CHARS)
        if (clean.isEmpty()) return
        Log.i(TAG, "$tag: $clean")
        _log.update { entries -> (entries + SiteLogEntry(System.currentTimeMillis(), tag, clean)).takeLast(MAX_ENTRIES) }
    }

    private fun evaluate(js: String, onResult: (String?) -> Unit) {
        val view = webView ?: run {
            onResult(null)
            return
        }
        main.post {
            runCatching { view.evaluateJavascript(js) { raw -> onResult(decodeJsString(raw)) } }
                .onFailure { record("js", "evaluation failed: ${it.javaClass.simpleName}") }
        }
    }

    private fun decodeJsString(raw: String?): String? {
        if (raw == null || raw == "null") return null
        return runCatching { JSONTokener(raw).nextValue() as? String ?: raw }.getOrDefault(raw)
    }

    private companion object {
        const val TAG = "ZamanSite"
        const val MAX_ENTRIES = 200
        const val MAX_ENTRY_CHARS = 400

        val WHITESPACE = Regex("\\s+")

        const val PROBE_JS = """
            (function(){try{
              var videos=[].slice.call(document.querySelectorAll('video'));
              function short(u){if(!u){return '';}try{var p=new URL(u);
                return p.pathname.split('/').slice(-2).join('/');}catch(e){return '';}}
              return JSON.stringify({
                page: location.pathname,
                ready: document.readyState,
                authenticated: document.documentElement.classList.contains('tv-auth-ok'),
                theme: document.documentElement.dataset.theme || '',
                dialogsOpen: document.querySelectorAll('dialog[open]').length,
                videos: videos.map(function(v){return {
                  id: v.id, src: short(v.currentSrc || v.src),
                  readyState: v.readyState, networkState: v.networkState,
                  paused: v.paused, muted: v.muted,
                  time: Math.round(v.currentTime*10)/10,
                  duration: Math.round((v.duration||0)*10)/10,
                  error: v.error ? v.error.code : 0
                };})
              });
            }catch(e){return 'probe failed: '+e.message;}})()
        """
    }
}
