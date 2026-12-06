# Zaman Remote Protocol v1 (LAN only)

Shared implementation: `shared/src/main/kotlin/com/zamantv/shared/Protocol.kt`.
The TV is the host; the phone is the controller. All payloads are UTF-8 JSON text
frames. No internet, no accounts, no cloud relay.

## Discovery

| Mechanism | Details |
| --- | --- |
| QR code | TV shows `zamanremote://pair?v=1&host=<ipv4>&port=<port>&pin=<6 digits>&name=<tv>` |
| Code entry | Phone asks only for the 6-digit code; the TV is located over NSD (the QR payload still carries host/port so scanning is a single step) |
| NSD | TV registers `_zamanremote._tcp.` with TXT `name`, `v`, `pin=1`; the phone resolves it |
| Manual | `192.168.1.24` or `192.168.1.24:8765` |

Port defaults to **8765**; if it is busy the TV tries 8766…8774 and advertises the
port it actually bound.

## HTTP surface

`GET /zaman/info` →

```json
{"app":"ZamanTV","protocol":1,"device":"Zaman TV · BRAVIA","port":8765,
 "pairing":true,"pairedDevices":1,"requiresPin":true}
```

`GET /zaman/channels` →

```json
{"channels":[{"id":"spacetoon","name":"Spacetoon","logoText":"ST",
 "category":"Classic Cartoons","accent":"#F2A03B","available":false}]}
```

The PIN is **never** in HTTP responses; it is only displayed on screen and inside the
QR code (which is why it rotates every 5 minutes).

## WebSocket

`ws://<tv-ip>:<port>/zaman/control`

Server frame immediately after upgrade:

```json
{"type":"hello","device":"Zaman TV · BRAVIA","protocol":1,"requiresPair":true}
```

### Pairing a new phone

```json
// phone → TV
{"type":"pair","pin":"482913","device":"Pixel 8"}

// TV → phone on success
{"type":"paired","token":"<64 hex chars>","device":"Zaman TV · BRAVIA",
 "state":{...TvSnapshot...},"channels":[...]}

// TV → phone on failure
{"type":"error","code":"bad_pin","message":"That pairing code is incorrect or has expired."}
{"type":"error","code":"rate_limited","message":"Too many attempts. Wait a minute."}
```

The TV rotates the PIN after every successful pairing.

### Reconnecting a known phone

```json
{"type":"auth","token":"<saved token>"}
```

Success → `paired` (with a fresh state + channels snapshot).
Unknown token → `{"type":"error","code":"unauthorized"}` and the TV closes the socket.

### Commands

```json
{"type":"command","action":"channelNext"}
{"type":"command","action":"setChannel","channelId":"mbc3"}
```

| action | Effect on the TV |
| --- | --- |
| `up` / `channelPrev` | previous channel |
| `down` / `channelNext` | next channel |
| `left` / `volumeDown` | volume −5 % |
| `right` / `volumeUp` | volume +5 % |
| `select` / `playPause` | play/pause (powers on if off) |
| `back` | close overlay → exit fullscreen → power off |
| `home` | return to the player screen |
| `mute` | toggle mute |
| `fullscreen` | toggle fullscreen |
| `power` | power on/off |
| `setChannel` | tune `channelId` |
| `openGuide` | open the programme guide |
| `openPairing` | open the pairing panel |

The phone's D-pad is therefore semantic: **up/down = channels, left/right = volume,
OK = play/pause**. The labels on the pad say so.

### State

The TV pushes a snapshot on every change:

```json
{"type":"state","powerOn":true,"channelId":"spacetoon","channelName":"Spacetoon",
 "volume":0.7,"muted":false,"playing":true,"fullscreen":false,"error":null}
```

`error` is `"no_source"` when the channel has no authorized URL, `"playback"` when
the stream failed, otherwise `null`.

Channel list updates: `{"type":"channels","channels":[...]}`.

Keep-alive: either side may send `{"type":"ping"}`; the peer answers
`{"type":"pong"}`. OkHttp sends WebSocket pings every 20 s; the TV times out idle
sockets after 90 s.

## Errors

| code | meaning |
| --- | --- |
| `bad_pin` | wrong or expired PIN |
| `rate_limited` | more than 5 PIN attempts per minute from one IP |
| `unauthorized` | command before pairing, or revoked token |
| `lan_only` | HTTP request from a non-private address (403) |
| `not_found` | unknown HTTP path |

## Security rules

1. Requests whose peer address is not private (RFC1918 / loopback / link-local /
   IPv6 ULA) are rejected before any parsing.
2. PIN = 6 digits from `SecureRandom`, 5-minute lifetime, 5 attempts per minute per IP.
3. Tokens = 32 random bytes, persisted on both sides, revoked by "Unpair all".
4. Commands are rate-limited to 30 per second per socket.
5. The server is not exposed by the app; it must not be port-forwarded. Both apps
   work on the LAN only by design.

## Compatibility

Protocol version is `1`. Additive fields are allowed; clients must ignore unknown
message types and unknown JSON fields (the reference clients do).
