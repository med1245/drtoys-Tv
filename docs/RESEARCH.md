# Phase 1 — Reference study: drtoysjo.com/zamantv

Research was done against the live page and its scripts on 6 December 2026.
The goal was to reproduce the *experience* with native code — not to copy the site's assets.

> **Update (hybrid website mode).** The project loads the real page in a WebView for its
> player and fits the site's video-only TV view into the app's native CRT screen.
> See [`ORIGINAL_SITE_MODE.md`](ORIGINAL_SITE_MODE.md) for the current findings: the page is
> served with `LOCAL_MEDIA_MODE = true`, same-origin clip files, a session cookie that
> authorizes the browser, and a server-hosted QR phone remote. The app keeps its own native
> guide and QR/PIN phone remote; the independent Media3 mode remains available in settings.

## What the reference site actually offers

| Element | Finding |
| --- | --- |
| Frame | A 90s living room scene: wooden TV cabinet, CRT screen with scanlines and glare, a physical-looking "Sony" handset next to it. |
| Channels | Four nostalgic cartoon stations — **سبيستون / Spacetoon**, **سبيس باور / SpacePower**, **آرتينز / ARTeeNZ**, **إم بي سي ٣ / MBC3** — plus a fifth "غرفة سوني / Sony room" visual theme (it is a skin, not a station). |
| Channel art | Station logos and per-theme logos (`assets/brand/themes/*-logo.webp`, `assets/brand/stations/*.webp`) plus programme thumbnails. Themed accent colours per station. |
| Video | Native `<video>` elements with two "decks" per channel (A/B) for gapless switching. Each channel has a numbered folder of clips that is played as a synchronised broadcast: the site calculates the current clip index and playback offset from a KSA-time broadcast schedule. |
| Guide | A live schedule (`live.php`, `guide.php`) with "now playing", progress, next programme, day tabs, and a nightly audience vote. |
| Controls | Power on/off, channel up/down, numeric station keys, volume up/down, mute, play/pause, fullscreen, TV mode, CRT static/scanline toggle, station theme switcher. |
| Phone remote | A "التحكم من الهاتف" dialog showing a QR code and a short pairing code. The phone opens a URL served by the same Apache instance, then posts commands to `remote.php` using a CSRF token. The TV polls and applies them. |
| Pairing | QR encodes the LAN address of the TV page; a short code is also displayed for manual entry. The phone page is bound to the TV's origin/CSRF token. |
| Sources | Media is served from the site's own media folders. Direct requests to `/zamantv/spacetoon/1/`, `/zamantv/__playlist?...` return **404** to unauthenticated clients; playlists come from a protected proxy and the player calls `authorizedMediaUrl()` / `refreshMediaAccess()` hooks. |

## Consequences for this project (and what was deliberately not done)

1. **No public stream URLs exist to reuse.** The four stations are real content owned by
   third parties, served to the site's own audience behind access controls. The app
   therefore ships them as configured-but-unavailable channels with original artwork,
   honest "no authorized source" UI, and a supported way to attach a legitimate
   HLS/DASH/MP4 URL (bundled JSON or a remote catalogue in Settings).
   No URL was invented and no channel is claimed to work.
2. **The on-air scheduling algorithm was not cloned.** It depends on the site's private
   clip folders and durations. The native app instead exposes real live playback with
   Media3, plus programme metadata support via the channel catalogue (`nowPlaying` is
   intentionally omitted until a legitimate source provides it).
3. **The phone remote was rebuilt as a native protocol, not the site's polling/CSRF
   flow.** The site's remote model (phone loads the site, posts to PHP) cannot be used
   without the website. The native equivalent is a WebSocket hosted by the TV with
   QR + PIN pairing, described in `docs/PROTOCOL.md`.
4. **Visual identity was translated, not copied.** Original CRT furniture, scanlines,
   vignette, station emblems drawn in Compose, warm valve-amber accent palette. No
   third-party logos or copyrighted artwork are bundled.

## Design translation table

| Reference | Native TV app |
| --- | --- |
|Wooden CRT cabinet|CRT bezel, glass inset, warm bloom gradient, scanlines/vignette toggle|
|Station theme colours|Per-channel `accent` colour from the catalogue|
|A/B video decks|One ExoPlayer instance re-tuned per channel (fast, low memory)|
|Sony handset|Native remote app with the same physical layout vocabulary|
|Phone remote dialog (QR + code)|"Connect Phone" overlay: QR, 6-digit PIN, live status, paired devices|
|TV mode|Full-screen player mode with a discreet exit control|
|Clock/status readout|Live clock, ON AIR badge, volume and sleep readouts|
|Guide page|Programme guide grouped by category, D-pad navigable|

## Addendum — what changed in the diagnosis (6 Dec 2026)

Re-reading the live page (HTTP 200) showed more than the first pass did:

* The document arrives already authorized for the browser (`tv-auth-ok`) via a
  `Secure; HttpOnly; SameSite=Strict` session cookie — there is no login wall for playback.
* The player inline script sets `LOCAL_MEDIA_MODE = true`, so clips are requested as
  same-origin files from `./<channel folder>/` described by `./data/local-<channel>.json`,
  rather than from a protected Cloudflare playlist proxy.
* Eight `<video>` decks (A/B per station) are used for gapless switching; a service worker
  (`live-worker.js`) preserves byte-range requests through `media.php`.
* The QR phone remote is a **server-side remote room** with a rotating code; the phone page
  posts commands with the TV page's CSRF token. It is independent of this app's WebSocket
  protocol.
* The host enforces a resource cap (`508 Resource Limit Is Reached`, `Retry-After: 14400`)
  under load; that is a hosting limit, not an access control.

This is why the app's primary mode now loads the site itself, while keeping the native
Media3 mode for authorized independent streams.

## Preserved behaviours

* Auto-reconnection and a friendly error state when a stream drops.
* Remembered volume, mute and last channel.
* Fast channel switching with previous/next.
* CRT effects can be switched off for a clean 4K picture.
* Phone and TV work entirely on the LAN, without internet.
