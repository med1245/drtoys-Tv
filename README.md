# Zaman TV — native Android TV + phone remote

A native recreation of the nostalgic **Zaman TV** living-room experience
([reference](https://drtoysjo.com/zamantv/)): a CRT-styled television app for Android TV /
Google TV / TV boxes, plus a separate premium smartphone remote that controls it over
your own Wi-Fi.

Not a WebView, not a mockup. Two real Android applications sharing one documented
LAN protocol.

| Artifact | Package | Min SDK | Purpose |
| --- | --- | --- | --- |
| [`dist/ZamanTV.apk`](dist/ZamanTV.apk) | `com.zamantv.tv` | 23 | Android TV app: player, channel strip, guide, settings, pairing host |
| [`dist/ZamanRemote.apk`](dist/ZamanRemote.apk) | `com.zamantv.remote` | 26 | Phone app: QR/PIN pairing, D-pad, channel picker, live TV state |

Both APKs are **debug-signed** (root `debug.keystore`) so they can be sideloaded. They are
not Play Store release builds.

---

## Install

### Android TV / Google TV / TV box

1. Enable developer options on the TV: **Settings → System → About →** tap *Build* 7×.
2. Enable **USB debugging** (or **Network debugging** on Google TV).
3. From a computer with `adb` on the same network:

   ```bash
   adb connect 192.168.1.50:5555      # if using network debugging
   adb install -r dist/ZamanTV.apk
   ```

   Alternatively copy `ZamanTV.apk` to a USB stick and install it with a file manager, or
   use the **Downloader** app on the TV to fetch the file, then open it and allow installs
   from unknown sources for that app.
4. **Zaman TV** appears in the TV launcher row. It launches straight into the player.

### Android phone

```bash
adb install -r dist/ZamanRemote.apk
```

or transfer the APK to the phone and tap it (allow "install unknown apps" for your file
manager / browser). Android may warn about an unknown developer — that is expected for a
sideloaded build.

Both devices must be on the **same local network** (avoid guest Wi-Fi / AP isolation).

---

## Pair the phone

1. On the TV: **Connect Phone** (top-right, phone icon).
2. A QR code and a 6-digit **PIN** appear. The PIN rotates every 5 minutes.
3. On the phone, either **Scan the QR code** (camera) or **Pair with a code** and type the
   TV's LAN address + PIN. Nearby TVs are also discovered automatically via Android NSD.
4. The phone reconnects silently from then on. "Unpair all" on the TV revokes every phone
   and issues a new PIN.

The control server listens on TCP **8765** (8774 fallback) and **rejects any peer that is
not on the private LAN**, so it cannot be reached from the internet even if a port is
forwarded. No account, no cloud, no internet required.

---

## Content sources (read this)

The reference site streams its four nostalgic stations from **access-controlled media
folders** — direct requests return 404 and playlists come from a protected proxy. There is
no public, authorized stream URL to reuse, so this project **ships no borrowed streams and
invents none**:

* **Spacetoon, SpacePower, ARTeeNZ, MBC3** are present with original retro artwork and an
  honest "NO AUTHORIZED SOURCE" screen that links to setup.
* **Test Pattern** (HLS) and **Demo DASH** use public test streams (Blender Foundation /
  Akamai test assets) so playback, channel switching and error handling are genuinely
  demonstrable.

### Add a legitimate source — three ways

1. **Edit the bundled catalogue**: `tv/src/main/assets/channels.json`, then rebuild.
2. **Host a catalogue** (HTTPS or LAN HTTP) and enter its URL in
   **TV → Setup → Authorized channel catalogue**. It is validated, cached, and merged by
   channel `id`; it can override `streamUri` or add channels.
3. Ship the JSON inside an app update.

Schema (see [`docs/channels.example.json`](docs/channels.example.json)):

```json
{
  "version": 1,
  "channels": [{
    "id": "spacetoon",
    "name": "Spacetoon",
    "nameAr": "سبيستون",
    "logoText": "ST",
    "category": "Classic Cartoons",
    "description": "Morning cartoons.",
    "accent": "#F2A03B",
    "streamUri": "https://your-host/master.m3u8",
    "playback": "hls",          // auto | hls | dash | mp4 | none
    "demo": false
  }]
}
```

Only use sources you are allowed to rebroadcast. DRM-protected services are out of scope.

---

## What is implemented

**TV app**
* Media3/ExoPlayer with HLS, DASH, MP4, live streams, automatic retry with backoff,
  buffering and friendly error screens, instant channel switching on one player instance.
* Retro CRT interface: warm amber palette, glass bezel, scanlines/vignette (switchable),
  startup power-on sequence, live clock, ON AIR badge.
* Channel strip + guide grouped by category, original per-channel emblems, focus rings and
  1.05× focus scale; full D-pad / OK / Back navigation plus media, channel and volume keys.
* Favourites, recently watched, last-channel and volume memory, sleep timer, fullscreen.
* Pairing host: QR + rotating PIN, paired-device list, unpair, NSD advertisement.
* Configurable channel catalogue (bundled JSON + remote catalogue with cache).

**Phone app**
* QR scanning (CameraX + ZXing), PIN pairing, NSD discovery, saved-TV one-tap reconnect.
* Remote with live TV state: Now Playing card, channel chips, channel picker grid,
  D-pad (up/down = channels, left/right = volume, OK = play/pause), Back/Home/Guide/
  Fullscreen/Mute/Power, volume rocker, connection status, haptics.
* Automatic reconnection using the persisted token.

**Protocol** — documented in [`docs/PROTOCOL.md`](docs/PROTOCOL.md), implemented in
`shared/`. Design notes in [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md); the reference-site
study is in [`docs/RESEARCH.md`](docs/RESEARCH.md).

---

## Build from source

Requirements: JDK 17, Android SDK Platform 35 + Build-Tools 35, Gradle wrapper included.

```bash
./gradlew :shared:testDebugUnitTest   # 9 protocol tests
./gradlew :tv:assembleDebug           # ZamanTV.apk
./gradlew :remote:assembleDebug       # ZamanRemote.apk
```

Outputs: `tv/build/outputs/apk/debug/tv-debug.apk`,
`remote/build/outputs/apk/debug/remote-debug.apk`.

---

## Honest limitations

* **No device testing was possible in the build environment** (no KVM, no TV/phone
  attached). The apps compile, both APKs pass `aapt` inspection, and the protocol/QR logic
  is unit-tested — but UI, D-pad focus, pairing, playback and reconnection have **not been
  observed on hardware**. Use [`docs/TESTING.md`](docs/TESTING.md) as the 15-minute manual
  acceptance pass.
* The four nostalgic stations need an authorized stream URL (see above). Demo channels are
  clearly labelled and stream from public test assets over the internet.
* The control server runs while the TV app process is alive; closing the app ends the
  remote. It deliberately has no boot-time background service.
* Not implemented: custom channel ordering, a separate idle screensaver (the sleep timer
  covers power-off), in-app programme EPG data (no legitimate schedule source), and
  channel-transition animations beyond the existing fades.
* Debug signing only.

## Attribution

Independent fan project inspired by [drtoysjo.com/zamantv](https://drtoysjo.com/zamantv/).
No affiliation with the site, Spacetoon, MBC, ART or Sony. All channel names are used
descriptively; no third-party logos, artwork or streams are bundled.
