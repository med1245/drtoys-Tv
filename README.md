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
| [`dist/ZamanRemote.apk`](dist/ZamanRemote.apk) | `com.zamantv.remote` | 26 | Phone app: QR/code pairing, D-pad, channel picker, live TV state |

Both APKs are signed with the committed sideload key `keystore/zaman-release.jks`, so a new
build installs straight over the previous one. They are sideload builds, not Play Store
releases — the key is public on purpose so GitHub Actions can produce matching APKs.

> Upgrading from a build made before v1.1.0? That APK used the debug key. Uninstall the old
> app once, then install the new APK.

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

## Pair the phone — QR code or 6-digit code, never an IP address

1. On the TV: **Connect Phone** (top-right, phone icon).
2. A QR code and a 6-digit **code** appear. The code rotates every 5 minutes.
3. On the phone, either **Scan the QR code** (camera) or type the 6 digits and tap
   **Connect with code**. The phone finds the television over the LAN with Android NSD —
   you never type or look up an address.
4. The phone reconnects silently from then on. "Unpair all" on the TV revokes every phone
   and issues a new code.

If several TVs are listed under *Televisions on this network*, tap **Use** on the right one
before entering the code; the phone tries that set only.

The control server listens on TCP **8765** (8774 fallback) and **rejects any peer that is
not on the private LAN**, so it cannot be reached from the internet even if a port is
forwarded. No account, no cloud, no internet required.

---

## Content sources (read this)

The reference site streams its stations from **access-controlled media folders** — direct
requests return 404 and playlists come from a protected proxy, so its own URLs cannot be
reused. Instead each channel is pointed at the broadcaster's **own public HLS feed** where
one exists:

* **Spacetoon** — public Spacetoon MENA live feed (`spacetoongo.com` CDN). Plays out of the box.
* **MBC3** — MBC's public MBC 3 live feed (Arabic audio) from MBC's CDN. Plays out of the box.
* **SpacePower, ARTeeNZ** — no public feed exists on any CDN. The app does **not** substitute
  a different channel or invent a URL: they show an honest "NO AUTHORIZED SOURCE" screen
  that explains the situation and links to setup.
* **Test Pattern** (HLS) and **Demo DASH** use public test streams (Blender Foundation /
  Akamai test assets) so playback, channel switching and error handling are genuinely
  demonstrable.

Public feeds can be geo-blocked, moved or taken down by their owner. When that happens the
TV shows a SIGNAL LOST card with **RETRY**, and you can point the channel at any source you
are allowed to use.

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
* Pairing host: QR + rotating 6-digit code, paired-device list, unpair, NSD advertisement.
* Configurable channel catalogue (bundled JSON + remote catalogue with cache).
* Startup work (socket bind, NSD, catalogue) runs off the main thread; a source that never
  starts is reported after 20 s instead of buffering forever.

**Phone app**
* QR scanning (CameraX + ZXing) and code-only pairing over NSD — no IP address is ever typed.
* NSD discoveries are resolved one at a time and all NSD calls are guarded, so discovery can
  no longer throw on Android 10+. Saved-TV one-tap reconnect.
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
./gradlew :tv:assembleRelease         # ZamanTV.apk
./gradlew :remote:assembleRelease     # ZamanRemote.apk
```

Outputs: `tv/build/outputs/apk/release/tv-release.apk`,
`remote/build/outputs/apk/release/remote-release.apk`.

### Automatic GitHub Releases

`.github/workflows/android.yml` builds both APKs on every push to `main`/`master` and
publishes them to GitHub Releases:

* a versioned release per build (`v1.1.0-build.<run>`), and
* a rolling **latest** release that always holds the newest APKs.

Download them from the repository's **Releases** page — no local build needed. The workflow
can also be started by hand from the **Actions** tab (*Build APKs* → *Run workflow*).

---

## Honest limitations

* **No device testing was possible in the build environment** (no KVM, no TV/phone
  attached). The apps compile, both APKs pass `aapt` inspection, and the protocol/QR logic
  is unit-tested — but UI, D-pad focus, pairing, playback and reconnection have **not been
  observed on hardware**. Use [`docs/TESTING.md`](docs/TESTING.md) as the 15-minute manual
  acceptance pass.
* Spacetoon and MBC3 depend on the broadcasters' public CDNs; if a feed is geo-blocked or
  removed the channel shows SIGNAL LOST + RETRY. SpacePower and ARTeeNZ need an authorized
  stream URL (see above).
* The control server runs while the TV app process is alive; closing the app ends the
  remote. It deliberately has no boot-time background service.
* Not implemented: custom channel ordering, a separate idle screensaver (the sleep timer
  covers power-off), in-app programme EPG data (no legitimate schedule source), and
  channel-transition animations beyond the existing fades.
* Sideload-signed with a public key (fine for personal installs, not acceptable for a store
  listing).

## Attribution

Independent fan project inspired by [drtoysjo.com/zamantv](https://drtoysjo.com/zamantv/).
No affiliation with the site, Spacetoon, MBC, ART or Sony. All channel names are used
descriptively; no third-party logos, artwork or streams are bundled.
