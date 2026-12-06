# Testing

## What was verified in this workspace (no Android device / no KVM)

| Check | Result |
| --- | --- |
| `:shared:testDebugUnitTest` | **9/9 pass** — QR payload round-trip, http payload, rejection of bad payloads, default port, `paired`/`state`/`command`/`hello`/`error` JSON shapes, wire-name stability |
| `:tv:assembleDebug` | **passes** → `dist/ZamanTV.apk` (package `com.zamantv.tv`, minSdk 23, leanback launcher) |
| `:remote:assembleDebug` | **passes** → `dist/ZamanRemote.apk` (package `com.zamantv.remote`, minSdk 26) |
| APK metadata | `aapt dump badging` confirms package ids, permissions, SDK levels |
| Media3 stream reachability | The two demo streams were checked over HTTPS (HTTP 200, correct MIME types) from this network |
| Original site reachability | `https://drtoysjo.com/zamantv/` returned HTTP 200 with its authorized player document; session cookie, CSP, eight `<video>` decks, `LOCAL_MEDIA_MODE`, service worker and QR-remote code were inspected from the served page |
| Site control IDs | Every element id used by original mode was confirmed present in the served HTML |

Not verified here, and why: this VM has **no `/dev/kvm`**, so an Android TV emulator
would run in pure software and cannot be considered a meaningful runtime test. No
television or phone was attached (`adb devices` empty). Therefore **UI appearance,
remote D-pad focus, pairing, playback and reconnection were not executed on a
device** — they are implemented and compiled, not observed.

## Hybrid website player mode — run this first

This is the primary mode and the one no build machine could exercise. Perform it on the TV
before the native-player checks below. The app keeps its native CRT layout and embeds only
the website's player picture in the screen area.

1. **Load** — launch the app. Confirm the native channel strip, Zaman TV header and bottom
   controls appear around the video stage. The website's room, toy remote and page controls
   should not appear in the screen area.
2. **Player initializes** — the app should power on the website's TV automatically. Open
   **BACK → SITE DIAGNOSTICS → CHECK PLAYBACK**: the
   probe prints each `<video>` element's `readyState`, `networkState`, `currentSrc` tail and
   error code. `readyState 4`, `error 0` on the active deck is a healthy player.
3. **Actual playback** — a channel should play with sound. If the probe shows `error 4`
   (SRC_NOT_SUPPORTED), report the clip extension/codec; WebView supports the site's current
   progressive clips, not native HLS.
4. **Channel switching** — select Spacetoon, SpacePower, ARTeeNZ and MBC3 from the native
   channel strip, then test CH +/−. The picture and selected channel should follow.
5. **Audio** — VOL +/− on the TV remote is routed to the site's volume keys. Confirm the
   site's volume meter moves and sound changes.
6. **Fullscreen** — press FULL in the bottom controls. The native rail and toolbar should
   hide while the website picture fills the app; press BACK to return.
7. **D-pad navigation** — arrows must move the native amber focus ring through the channel
   strip and controls; OK selects stations and buttons.
8. **QR phone pairing** — press Connect Phone, scan the app's QR code with Zaman Remote, and
   test channel up/down, volume and play/pause. The native phone remote must control the
   website player through its existing controls.
9. **Failure behaviour** — if the site answers 508, the player area must show "THE WEBSITE IS OVER ITS
    HOSTING LIMIT" with RETRY and a diagnostics button, not a blank screen.
10. **Mode switch** — use Settings → Viewing mode to switch to the independent Media3 player,
    then switch back. The selected mode must survive a restart.

Record, for the report: TV model, WebView version (Settings → About → WebView, or
`adb shell dumpsys webviewupdate`), the CHECK PLAYBACK output, and whether audio/fullscreen
worked. That is exactly the information needed to decide the next step if anything fails.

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
The shipped APKs in `dist/` are release-signed with the committed sideload key (not Play Store builds).
