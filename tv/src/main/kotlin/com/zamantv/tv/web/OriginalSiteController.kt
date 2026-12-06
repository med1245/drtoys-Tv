package com.zamantv.tv.web

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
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
}

data class SiteLogEntry(val timeMs: Long, val tag: String, val text: String)

/**
 * Owner of the site's WebView plus the diagnostic trail.
 *
 * It clicks the site's own controls and adapts its video viewport to the native player.
 * It never reads or rewrites media requests, cookies or tokens.
 */
class OriginalSiteController {

    private var webView: WebView? = null
    private val main = Handler(Looper.getMainLooper())

    private val _log = MutableStateFlow<List<SiteLogEntry>>(emptyList())
    val log: StateFlow<List<SiteLogEntry>> = _log.asStateFlow()

    private val _probe = MutableStateFlow<String?>(null)
    val probe: StateFlow<String?> = _probe.asStateFlow()

    private val _stationNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val stationNames: StateFlow<Map<String, String>> = _stationNames.asStateFlow()

    private val _activeStationId = MutableStateFlow<String?>(null)
    val activeStationId: StateFlow<String?> = _activeStationId.asStateFlow()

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
            } else if (control == SiteControl.CHANNEL_UP || control == SiteControl.CHANNEL_DOWN) {
                main.postDelayed({ refreshStations() }, 500)
            }
        }
    }

    /** Selects a station using its existing website button, without reading its media source. */
    fun selectStation(id: String) {
        if (!id.matches(STATION_ID)) return
        evaluate(
            "(function(){var el=document.getElementById('btn-$id');" +
                "if(!el||!/^channel|قناة/i.test((el.getAttribute('aria-label')||'').trim()))" +
                "{return 'missing';}el.click();return 'clicked';})()"
        ) { result ->
            if (result == "missing") {
                record("control", "Website station btn-$id is not available.")
            } else {
                main.postDelayed({ refreshStations() }, 350)
            }
        }
    }

    fun reload() {
        webView?.reload()
    }

    fun canGoBack(): Boolean = webView?.canGoBack() == true

    fun goBack(): Boolean = webView?.let { if (it.canGoBack()) { it.goBack(); true } else false } ?: false

    /**
     * Lets the website keep its own video/session while presenting only its TV picture
     * inside the app's native player stage.
     */
    fun injectEmbeddedTvPresentation() {
        evaluate(EMBEDDED_TV_JS) { result ->
            if (result != "ok") {
                record("presentation", "Could not find the website TV picture to embed.")
            }
        }
    }

    /** Reads only visible station labels from the site's own channel buttons. */
    fun refreshStations() {
        evaluate(STATIONS_JS) { raw ->
            val stations = runCatching {
                val result = JSONTokener(raw.orEmpty()).nextValue() as? org.json.JSONObject
                    ?: return@runCatching emptyMap()
                val array = result.optJSONArray("stations") ?: JSONArray()
                val active = result.optString("active")
                    .takeIf { it.matches(STATION_ID) }
                if (active != null) _activeStationId.value = active
                buildMap {
                    for (index in 0 until array.length()) {
                        val station = array.optJSONObject(index) ?: continue
                        val id = station.optString("id")
                        val name = station.optString("name").trim()
                        if (id.matches(STATION_ID) && name.isNotBlank()) put(id, name)
                    }
                }
            }.getOrDefault(emptyMap())
            if (stations.isNotEmpty()) _stationNames.value = stations
        }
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
        val STATION_ID = Regex("[a-z0-9-]{1,40}")

        const val EMBEDDED_TV_JS = """
            (function(){try{
              var stage=document.querySelector('.tv-stage');
              var row=document.querySelector('.scene-row');
              var main=stage&&stage.closest('main');
              if(!stage||!row||!main)return 'missing';
              var id='zaman-embedded-tv';
              var style=document.getElementById(id)||document.createElement('style');
              style.id=id;
              style.textContent=
                'html,body{width:100%!important;height:100%!important;min-height:0!important;'+
                  'margin:0!important;padding:0!important;overflow:hidden!important;background:#000!important}'+
                'main{position:fixed!important;inset:0!important;display:block!important;'+
                  'width:100%!important;height:100%!important;max-width:none!important;'+
                  'margin:0!important;padding:0!important}'+
                '.scene-row{position:fixed!important;inset:0!important;display:block!important;'+
                  'width:100%!important;height:100%!important;max-width:none!important;'+
                  'margin:0!important;padding:0!important;perspective:none!important;transform:none!important}'+
                '.left-game-stage,.remote-stage{display:none!important}'+
                'main .scene-row .tv-stage[data-tv-view="video"]{position:fixed!important;'+
                  'inset:0!important;width:100%!important;height:100%!important;max-width:none!important;'+
                  'margin:0!important;padding:0!important;transform:none!important}'+
                '#tv-viewport-exit{display:none!important}';
              document.head.appendChild(style);
              document.documentElement.style.setProperty('overflow','hidden','important');
              document.body.classList.add('tv-viewport-mode','tv-mode-active');
              stage.dataset.tvView='video';
              var node=stage;
              while(node&&node!==document.body){
                var parent=node.parentElement;
                if(!parent)break;
                Array.prototype.forEach.call(parent.children,function(sibling){
                  if(sibling!==node)sibling.style.setProperty('display','none','important');
                });
                node=parent;
              }
              main.style.setProperty('display','block','important');
              row.style.setProperty('display','block','important');
              stage.style.setProperty('display','block','important');
              window.setTimeout(function(){
                if(stage.classList.contains('is-powered-off')){
                  var power=document.getElementById('tv-btn-power');
                  if(power)power.click();
                }
              },250);
              return 'ok';
            }catch(e){return 'error:'+e.message;}})()
        """

        const val STATIONS_JS = """
            (function(){try{
              return JSON.stringify({
                active:(function(){
                  var video=document.querySelector('.tv-stage .crt-screen-shell video:not(.hidden)');
                  var match=video&&/^ch-(.+)-[ab]$/.exec(video.id);
                  return match?match[1]:(document.documentElement.dataset.theme||'');
                })(),
                stations:[].slice.call(document.querySelectorAll('button[id^="btn-"]'))
                  .filter(function(button){
                    return /^channel|قناة/i.test((button.getAttribute('aria-label')||'').trim());
                  }).map(function(button){
                    var image=button.querySelector('img');
                    return {
                      id:button.id.slice(4),
                      name:(image&&image.alt||button.title||button.getAttribute('aria-label')||'').trim()
                    };
                  })
              });
            }catch(e){return '[]';}})()
        """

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
