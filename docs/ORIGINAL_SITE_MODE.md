# Original website mode — technical report (v1.2.0)

Target: <https://drtoysjo.com/zamantv/>
Captured and inspected from this workspace on **6 December 2026**.
This document records what the site actually does, what the app now does, and what could
not be verified here. Nothing here is a guess presented as a result.

---

## 1. What the live website serves

A plain `GET` of the page from an Android-TV user agent returned **HTTP 200** with the real
HTML, not a login wall or an error page:

| Signal | Observed |
| --- | --- |
| Status | `200`, `server: nginx`, `x-powered-by: PHP/8.4.28` |
| Session | `Set-Cookie: ZamanTV=<opaque>; path=/zamantv/; Secure; HttpOnly; SameSite=Strict` and the document root already has `class="tv-auth-ok zaman-watch"` |
| Security policy | `Content-Security-Policy: default-src 'self'; script-src 'self' 'unsafe-inline' 'unsafe-eval'; media-src 'self' blob:; frame-ancestors 'self'` |
| Player | Eight `<video>` elements: two decks (`a`/`b`) for each of `spacetoon`, `mbc3`, `arteenz`, `spacepower` |
| Media mode | The inline player sets `LOCAL_MEDIA_MODE = true` and `MEDIA_BASE_URL = ""`, so clips are addressed as same-origin relative files described by `./data/local-<channel>.json` |
| Scheduling | Clip index and offset are derived from the site's KSA-time broadcast schedule, refreshed from `./live.php` |
| Range helper | `live-worker.js` is a service worker that adds `X-TV-Range` when proxying byte ranges through `media.php` |
| Phone remote | The site's own QR dialog opens a server-side "remote room" (`remoteRoom.url` + rotating code); the phone loads that URL and posts commands with the TV page's CSRF token |

Practical consequences for an app that loads the page as a top-level document:

* The site authorizes **the browser session**, not a specific device model, so a WebView
  that keeps its cookies is treated like any other browser.
* Media stays same-origin, so the site's own player and its service worker work unchanged.
* `frame-ancestors 'self'` only forbids embedding the page in another site's iframe. It does
  not affect loading the page as the app's own top-level document.
* The site's phone remote is a **separate system** from this app's WebSocket remote. It does
  not need our protocol: the QR code points at the site's own remote page.

### During investigation the host rate-limited this VM

The shared host answered `508 Resource Limit Is Reached` with `Retry-After: 14400` after a
burst of requests, and `403`/`404` for some sub-resources while limited. That is the
website's hosting guard, not an app defect. It is why the app has a dedicated **HTTP 508**
error card that says so explicitly instead of a generic failure.

---

## 2. What "original mode" implements

`OriginalSiteScreen` (Compose + `androidx.webkit`) renders the site full screen:

| Requirement | Implementation |
| --- | --- |
| Fullscreen website, no browser UI | `WebView` fills the window; no address bar, tabs or navigation controls are created |
| JavaScript / DOM storage | `javaScriptEnabled`, `domStorageEnabled`, `databaseEnabled` |
| Cookies and sessions | `CookieManager` accepts cookies and third-party cookies; WebView keeps its own profile across launches |
| Hardware acceleration | `android:hardwareAccelerated="true"` on the application |
| HTML5 video | Chromium's own `<video>` implementation; `mediaPlaybackRequiresUserGesture = false` so the site can start playback after power-on |
| Fullscreen video | `WebChromeClient.onShowCustomView` / `onHideCustomView` add and remove the site's fullscreen view in the same container |
| Audio | Played by WebView; TV volume/media keys are routed to the site's own volume buttons |
| Keep awake | `FLAG_KEEP_SCREEN_ON` on the activity |
| Navigation | Same-origin navigation is allowed; external links are blocked and logged (a TV has no browser to hand off to) |
| Loading / errors | Progress card, then a specific failure card for 508 / 403 / 404 / offline, with Retry, Diagnostics and Native Player |
| Service worker | `ServiceWorkerControllerCompat` installs a pass-through client so the site's range helper can register |
| TV remote | Chromium D-pad focus traversal, plus a small injected focus outline so focus is visible from a sofa |
| App menu | BACK opens a native menu: reload, diagnostics, settings, switch to native player, close |

The app **never** intercepts, rewrites, extracts or replays a media request. There is no
URL scraping, no token copying and no access-control bypass.

### Diagnostics (for a real device)

`WebChromeClient.onConsoleMessage`, `onReceivedError`, `onReceivedHttpError`,
`onShowCustomView`/`onHideCustomView`, page titles and navigation blocks are recorded in a
ring buffer (200 entries). Settings → **Original site diagnostics** shows the log and a
**CHECK PLAYBACK** probe that reads, from inside the site's own page:

* `document.readyState`, `tv-auth-ok` presence and the active theme,
* every `<video>`: `readyState`, `networkState`, `paused`, `muted`, current time/duration,
  error code, and the **last two path segments** of `currentSrc` only.

No cookies, tokens, headers or query strings are read or displayed.

---

## 3. Two viewing modes

| Mode | What runs | Where |
| --- | --- | --- |
| **Original Zaman TV** (default, primary) | The real website in a dedicated WebView | Settings → Viewing mode |
| **Native player** | Existing Media3/ExoPlayer + channel catalogue | Settings → Viewing mode |

Original mode is the default for new installs and is stored in DataStore. The native mode is
untouched: channel rail, guide, favourites, sleeping timer, catalogue URL, QR/PIN pairing and
the WebSocket protocol all still work. The phone remote's D-pad, channel, volume, play/pause,
power and fullscreen actions are translated onto the site's own buttons while original mode
is active; the site's own QR/phone pairing remains the pairing system in that mode.

---

## 4. Verified here / not verified here

**Verified from this workspace (real HTTP and real page source):**

* The page is reachable and returns its authorized player document (`200`).
* The document uses session cookies, DOM storage, same-origin media and its own service worker.
* The control IDs the app clicks exist in the served page:
  `tv-btn-power`, `tv-btn-ch-up`, `tv-btn-ch-down`, `tv-btn-vol-up`, `tv-btn-vol-down`,
  `btn-play-toggle`, `tv-btn-fullscreen`, `tv-btn-tv-mode`, `tv-auth-pair`,
  `btn-spacetoon`, `btn-mbc3`, `btn-arteenz`, `btn-spacepower`.
* The site's QR pairing is a server-hosted remote room with a rotating code.
* Both APKs compile; `:shared` protocol tests pass; APKs are signed and inspected.

**Not verified here — no Android device and no `/dev/kvm` in this VM:**

* Whether this TV's WebView decoder plays the site's exact clip codecs.
* Actual playback, channel switching, audio, fullscreen and D-pad traversal on a TV.
* The site's own QR pairing with a real phone while the site runs in the WebView.
* The site's behaviour when its host returns 508 (the app has a card for it, but it was not
  seen on a TV).

The app logs exactly what is needed to answer those questions on the first real run.

### The one WebView-specific compatibility risk

Android WebView is Chromium: it plays **progressive MP4/WebM** through `<video>` and uses the
device's hardware decoders. It does **not** implement HLS natively. The live page currently
uses `LOCAL_MEDIA_MODE` clip files, so progressive playback is the expected path. If the site
were switched to HLS playlists without an MSE player, WebView would not play them and only a
native player (ExoPlayer, kept in this app) could. The **CHECK PLAYBACK** probe distinguishes
these cases immediately (`currentSrc` extension, `readyState`, `error.code`).

---

## 5. What would need the site owner's cooperation

Only if the checks above fail on a real television:

1. **Codec confirmation** — which container/codec the clips use, and whether the TV's WebView
   advertises a decoder for it (the probe shows this).
2. **A TV-friendly player path** — if the site later moves to HLS, an `hls.js`/MSE path in the
   page (or permission to implement one natively) is required.
3. **Hosting capacity** — the 508 limit blocks everyone equally; an app cannot fix a server
   resource cap.

No private API, DRM key or protected URL is needed or requested for the current page.
