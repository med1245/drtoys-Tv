# Architecture — Zaman TV + Zaman Remote

Two installable applications share one pure-Kotlin protocol module.

```
ZamanTV/  (Gradle root)
├── shared/   com.zamantv.shared   protocol models + pairing payload (Android library)
├── tv/       com.zamantv.tv       Android TV app (applicationId com.zamantv.tv)
├── remote/   com.zamantv.remote   phone remote app (applicationId com.zamantv.remote)
├── docs/     research, architecture, protocol, testing
└── dist/     installable APKs
```

## TV application

**Stack:** Kotlin, Jetpack Compose (TV-first focus handling, `androidx.tv:tv-material`),
Media3 ExoPlayer (HLS + DASH + MP4), Coroutines/Flow, DataStore, MVVM.

```
ZamanTvApplication
 └── ControlHub (process-wide, created once)
      ├── PairingManager   PIN + device tokens, SecureRandom, rotation
      ├── ControlServer    HTTP /zaman/info, /zaman/channels + WS /zaman/control
      │                    (plain ServerSocket + RFC6455 codec, LAN-only guard)
      ├── NsdAdvertiser    _zamanremote._tcp for phone discovery
      └── TvPrefs          DataStore: volume, mute, last channel, favourites,
                           recents, CRT, sleep, catalogue URL, pairing tokens

MainActivity ── TvViewModel ── PlayerEngine (single ExoPlayer)
                    │               └── retry/backoff, no-source vs error states
                    ├── ChannelRepository (assets/channels.json + cached remote catalogue)
                    └── TvUiState (screen, fullscreen, overlays, timers)
                         └── ui/ Compose screens
```

Why the control server lives in the Application: the phone must be able to connect
while the user is anywhere in the app, and the process-wide hub keeps the PIN stable
across activity recreation. The server is intentionally not a foreground service —
it exists while the TV app runs, which is the moment the remote is useful.

### Channel model

`Channel` = id, name, Arabic name, emblem text, category, description, accent,
`streamUri` (nullable), `PlaybackType` (auto/hls/dash/mp4/none), demo flag.

* Loaded from `tv/src/main/assets/channels.json`.
* Optional remote catalogue (Settings) is fetched over HTTPS, validated, cached in
  `filesDir/catalog_cache.json`, and merged by id: remote fields override bundled
  ones, new ids are appended. A bad catalogue is rejected without touching playback.
* `available` is derived from `streamUri`, never from optimism.

### Player behaviour

* One `ExoPlayer` reused for every channel: switching is a `setMediaItem` + `prepare`.
* Buffering / retrying / no-source / error are distinct UI states.
* Transient errors retry three times with 1.5 s → 4.5 s backoff; then a friendly
  error screen with Retry. Errors are mapped from `PlaybackException` codes.
* Audio is applied immediately on tune; mute is modelled separately from volume.
* PlayerView uses `texture_view` so the CRT scanline overlay can be composited over
  the video (SurfaceView would punch through it).

### Navigation and remote keys

Compose focus drives D-pad movement: channel strip → player controls → top bar.
Every control is a `FocusButton` with a 2.5 dp accent ring and 1.05× scale, so TV
focus is obvious across a room. `MainActivity.onKeyDown` adds the keys a TV remote
sends but Compose does not own: MEDIA_PLAY_PAUSE / PLAY / PAUSE / NEXT / PREVIOUS,
CHANNEL_UP/DOWN, MUTE, VOLUME_UP/DOWN. Back is handled by the activity and closes
overlays before leaving.

## Phone application

**Stack:** Kotlin, Compose Material 3, CameraX + ZXing core (QR), OkHttp WebSocket,
DataStore, MVVM.

```
MainActivity ── RemoteViewModel
                  ├── RemotePrefs      saved TV (host, port, token, name)
                  ├── DeviceDiscovery  NSD resolve → nearby TVs
                  └── RemoteClient     OkHttp WS, pairing, auto-reconnect/backoff
                        └── Connection / TvSnapshot / channels StateFlows
RemoteApp (navigation)
 ├── ConnectScreen   reconnect card, QR scan, manual address+PIN, nearby TVs
 ├── QrScannerScreen CameraX preview + luma-plane QR decode
 ├── RemoteControlScreen  now playing, channel chips, D-pad, rockers, actions
 └── ChannelPickerOverlay grid of stations with logos/availability
```

The remote never needs internet: it resolves the TV on the LAN and speaks WebSocket
to it. The TV name, current channel, volume, mute, play state and channel list are
pushed by the TV, so both screens stay in sync without polling.

## Data flow for one tap

1. Phone `send(SET_CHANNEL, id)` → WS frame → TV `ControlServer`.
2. Server validates the session token + rate limit, emits `RemoteCommand`.
3. `TvViewModel` tunes `PlayerEngine`, saves last channel/recents.
4. New `TvSnapshot` is published to every paired phone → phone UI updates.

Latency is one LAN round trip; no polling loop.

## Security posture

* Server binds all interfaces but **rejects non-private peers before parsing any
  request** (site-local, loopback, link-local only) → not usable from the internet.
* Pairing requires the rotating PIN (5-minute lifetime, 5 attempts/minute/IP).
* After pairing, a 32-byte random token identifies the phone; unpairing invalidates
  all tokens and rotates the PIN.
* No cloud service, no account, no telemetry.

## Known constraints

* The control server is available while the TV app process is alive (documented).
* NSD is best-effort on some routers; QR and manual entry are the fallbacks.
* The four nostalgic stations need an authorized stream URL supplied by the operator.
