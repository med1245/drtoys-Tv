# Testing

## What was verified in this workspace (no Android device / no KVM)

| Check | Result |
| --- | --- |
| `:shared:testDebugUnitTest` | **9/9 pass** — QR payload round-trip, http payload, rejection of bad payloads, default port, `paired`/`state`/`command`/`hello`/`error` JSON shapes, wire-name stability |
| `:tv:assembleDebug` | **passes** → `dist/ZamanTV.apk` (package `com.zamantv.tv`, minSdk 23, leanback launcher) |
| `:remote:assembleDebug` | **passes** → `dist/ZamanRemote.apk` (package `com.zamantv.remote`, minSdk 26) |
| APK metadata | `aapt dump badging` confirms package ids, permissions, SDK levels |
| Media3 stream reachability | The two demo streams were checked over HTTPS (HTTP 200, correct MIME types) from this network |

Not verified here, and why: this VM has **no `/dev/kvm`**, so an Android TV emulator
would run in pure software and cannot be considered a meaningful runtime test. No
television or phone was attached (`adb devices` empty). Therefore **UI appearance,
remote D-pad focus, pairing, playback and reconnection were not executed on a
device** — they are implemented and compiled, not observed.

## Manual test plan (15 minutes, two real devices)

Prerequisites: Android TV / Google TV box with the APK installed, phone with the
remote APK, both on the same Wi-Fi (no guest-network isolation).

1. **Launch / startup** — open Zaman TV. The CRT power-on sequence runs, then the
   channel strip gets focus. Press D-pad DOWN/UP: focus moves with a visible amber
   ring. Press OK on "Test Pattern": the stream plays with scanlines over it.
2. **Channel switching** — OK "Demo DASH" → DASH stream plays. Next/Prev keys and
   the control bar both switch channels; switching while playing must not crash
   or leave a black screen for more than a second or two.
3. **Live channels** — tune Spacetoon and MBC3: the public feeds should start within a
   few seconds. Tune SpacePower or ARTeeNZ: the honest "NO AUTHORIZED SOURCE" panel
   appears with a working "CHANNEL SETUP" button; Retry is offered on errors.
4. **Error handling** — disconnect the TV's network while a demo channel plays:
   the player retries, then shows "SIGNAL LOST" with Retry. Reconnect the network,
   press Retry: playback resumes.
5. **Volume / mute / fullscreen** — volume changes are immediate; mute is a separate
   state; fullscreen hides all chrome and BACK exits it.
6. **Pairing (QR)** — TV: Connect Phone. Phone: Scan QR → camera permission → scan.
   Phone should switch to the remote screen with the TV name.
7. **Pairing (code, no IP address)** — TV: note the 6 digits. Phone: type them into
   "Enter the TV code" → Connect. The phone must find the TV over NSD by itself. Test a
   wrong code: a clear error, and after 5 tries a rate-limit error. With two TVs on the
   network, tap **Use** on the intended one before entering the code.
7b. **Cold start** — relaunch the TV app five times: the boot card must clear as soon as
    the channel strip appears, and the app must never crash or show a black stage.
8. **Phone → TV commands** — every button: CH+/−, VOL+/−, OK, Back, Home, Guide,
   Fullscreen, Mute, Power. TV state must update on the phone within a frame
   (channel name, playing/paused, volume, mute).
9. **Channel list** — open it on the phone, tap a station: the TV tunes instantly
   and the phone's "Now playing" card updates.
10. **Reconnection** — disable phone Wi-Fi for 10 s, re-enable. The phone shows
    "Reconnecting…" and returns to the remote screen using its saved token, without
    asking for the PIN again. Restart the TV app: the phone reconnects within a few
    seconds (token is persisted by the TV).
11. **Unpair** — TV: Unpair all. The phone's next command is rejected with
    "no longer recognises this phone"; pair again with the new PIN.
12. **Persistence** — change volume, mute, favourite a channel, watch a channel,
    then kill and relaunch the TV app: volume/mute/favourite/last channel are restored,
    and the guide shows "Recently watched".
13. **Sleep timer** — set 15 minutes (or temporarily shorten the code) and confirm the
    TV powers off afterwards and the countdown appears in the top bar.
14. **Lifecycle** — press HOME on the TV, reopen the app: playback and pairing state
    survive. With the app fully closed, the phone correctly reports it cannot connect.
15. **Resolutions** — check 720p, 1080p and 4K TV profiles: the channel strip, controls
    and guide must stay fully on screen; the player is letterboxed, never cropped.

## Local build commands

```bash
# JDK 17 and Android SDK 35 are required
./gradlew :shared:testDebugUnitTest
./gradlew :tv:assembleDebug
./gradlew :remote:assembleDebug
```

APKs land in `tv/build/outputs/apk/debug/` and `remote/build/outputs/apk/debug/`.
The shipped APKs in `dist/` are debug-signed for sideloading (not Play Store builds).
