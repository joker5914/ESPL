# ESPL — Backyard Fence Lights: Design

Date: 2026-11-28
Status: Draft for approval
Mockups: https://claude.ai/artifact/GA7PKhwSxDtCqYZYw26YT7 (private design canvas — 7 clickable screens)

## 1. Intent

The owner is stringing addressable LEDs along their backyard fence, driven by several ESP8266 boards (HiLetgo NodeMCU ESP-12E, CP2102 USB), one per fence section. The fence may be one continuous run or broken by a gate or gaps. ESPL is the Android app (plus the firmware on the boards) that sets the mood of the backyard: pick a scene in a couple of taps, or play with colours, patterns, chases, flashes and fades that run in a chosen order along the fence — for fun.

The existing repo is an early prototype: a Compose app that lists individual pixels from Firebase Realtime Database (RTDB) with RGB sliders. No firmware exists. This design replaces the prototype's per-pixel model with a scene/effect model and adds the firmware and device onboarding.

**What success looks like:** the owner installs the app from Firebase App Distribution, sets up each controller from inside the app without editing code, and can walk outside and change the whole fence's look in a few taps, with animations running smoothly and in sync across sections.

## 2. Goals, non-goals, anti-goals

**Goals**
- Scene-first control: one tap applies a mood to the whole fence.
- Effects that run on the boards (smooth, no streaming from the phone) and flow across section boundaries as one continuous fence.
- A live top-down fence view in the app mirroring what's playing.
- Works for a continuous fence and for a fence split by a gate or gaps: effects keep their speed and flow across a gap as if the lights continued through it.
- In-app onboarding of new controllers (Wi-Fi provisioning, naming, placement, blink test).
- Device health: online/offline, signal, firmware, identify, restart, power limit.
- Schedules: sunset/time triggers that apply scenes or turn lights off, running even when the phone is off.
- Pixel paint mode for fine control.
- Control works from anywhere with internet (through Firebase).
- Every push to `main` lands a testable build on the owner's phone (existing GitHub Actions → Firebase App Distribution pipeline; verified working, secrets set).

**Non-goals (v1)**
- iOS, web app, tablets-specific layouts.
- Multiple users / sharing / households.
- Music-reactive effects, voice assistants, Home Assistant integration.
- WLED compatibility.
- Fully offline/local-only control (internet is required in v1).
- Firmware OTA updates from the app (USB flash is acceptable for v1; OTA is a follow-up).

**Anti-goals (failures even if it "works")**
- Laggy control: more than ~1 s from tap to visible change on the fence.
- Effects stuttering, or sections visibly out of step with each other.
- Setup that requires editing code or re-flashing to change Wi-Fi.
- Boards that need manual reboots to recover from Wi-Fi/router blips.
- Strangers controlling the lights (the Firebase API key is public in the repo).
- A generic-looking app — the futuristic look in the mockups is part of the product.

## 3. Constraints

- **Hardware:** HiLetgo NodeMCU ESP-12E boards (ESP8266, ~80 KB RAM of which ~40–50 KB is usable heap, 4 MB flash, 2.4 GHz Wi-Fi only, CP2102 USB, 5 V on Vin, FLASH button on GPIO0). Owner has 3. LED data on **GPIO2 (D4)**. Assumed WS2812B LEDs, 5 V, one board per fence section, ~40–100 pixels per board, ~150 total. Owner flashes each board once over its built-in USB (Windows may need the Silicon Labs CP210x driver). A 74AHCT125 level shifter on the data line is recommended for long runs but optional. (The repo's device IDs say `esp01`; ESP-01s were the original plan and were replaced because they need a separate programmer and 3.3 V regulator.)
- **Memory is the main firmware risk:** a BearSSL TLS connection to Firebase needs ~20–25 KB (Firebase doesn't support max-fragment-length negotiation), so two simultaneous connections may not fit. See §7 for the go/no-go spike and fallback.
- **Cloud:** existing Firebase project (RTDB + Auth), `google-services.json` committed. Spark (free) plan assumed — **no Cloud Functions**.
- **App:** Kotlin, Jetpack Compose, Material 3, minSdk 26, targetSdk 35, package `com.purcell.esp32lights`. Target device: a Pixel (Android 14+).
- **CI:** `.github/workflows/deploy.yml` builds `assembleDebug` with Gradle 8.11.1 on push to `main` and uploads to App Distribution group `testers`. Today each CI run signs with a fresh debug key, so updates can't install over each other — fixed in §10.

## 4. Approaches considered

### 4.1 Where effects run
| | Approach | Trade-offs | Decision |
|---|---|---|---|
| **A** | **Custom firmware on each board; app writes desired state to Firebase; boards render effects locally, synced by shared clock** | Works from anywhere; reuses Firebase; effects designed for the fence. We write the effects ourselves; TLS to Firebase is heavy on ESP8266 RAM. | **Chosen** |
| B | Flash WLED; app talks to it over LAN JSON API | 100+ effects free, built-in sync. Home Wi-Fi only; drops Firebase; app becomes a skin. | Rejected |
| C | WLED + cloud bridge | Extra moving part for little gain. | Dropped |

Board choice: ESP-01 (owner's original plan) vs NodeMCU/D1 mini. ESP-01 needs a USB programmer with a PROG switch, a 3.3 V regulator per board, and has 512 KB–1 MB flash. **NodeMCU ESP-12E chosen by the owner**: same chip family, USB built in, 4 MB flash, 5 V input.

### 4.2 How a new board gets onto Wi-Fi
| | Approach | Trade-offs | Decision |
|---|---|---|---|
| **A** | **In-app provisioning: board broadcasts `ESPL-Setup-xxxx` AP; app joins it, sends Wi-Fi creds over HTTP, rejoins home Wi-Fi; plus a browser fallback page on the same AP** | Smoothest, product-like. More Android code (Wi-Fi network switching APIs). | **Chosen** |
| B | Browser captive page only | Little app code, reliable; less polished, leaves the app. | Kept only as fallback |
| C | Hard-coded creds in firmware | Least work; router change = re-flash every board. | Rejected |

## 5. System overview

```
 Android app ──writes desired state──▶ Firebase RTDB ◀──streams── Board #1 (Left)
      ▲                                   │   ▲                     Board #2 (Back)
      └──────── live state, device status ┘   └──heartbeats─────── Board #3 (Right)

 Setup only:  Android app ──HTTP over board's own AP (192.168.4.1)──▶ new board
```

- The app never streams frames. It writes a small **show state** (effect, palette, speed, direction, brightness, start time). Every board subscribes, computes the animation for its own slice of the fence, and renders locally.
- **Sync:** every board gets wall-clock time via NTP. The show state carries `startedAt` (server timestamp). Each effect is a pure function `colour(globalPixelIndex, t)` where `t = now − startedAt`. A board's `globalPixelIndex` = sum of (`gapBefore` + `pixelCount`) of all sections before it in fence order, plus its own `gapBefore`, plus its local index (reversed if `reversed`). Same function + same clock ⇒ sections line up, and a chase flows from Left into Back into Right.
- **Gates and gaps:** each section has `gapBefore`, a count of *virtual* pixels between it and the previous section (e.g. a 1 m gate with 30 LEDs/m strip ≈ 30). Virtual pixels exist only in the index maths — nothing is rendered there — so a chase disappears into the gate and reappears on the other side on time, instead of jumping. `gapBefore = 0` is a continuous run. The setup flow and Edit placement ask "Is there a gap before this section?" with a length in metres and the LED density (default 30/m), converted to pixels. Effects that use the fence length (e.g. "from center") use the total including gaps.

## 6. Data model (RTDB)

```
/owner                      : "<uid>"               # first app user to claim; see §9
/config
  location                  : { lat, lon }           # set from phone once, for sunset
  fenceOrder                : ["a3f9c2","7c21aa","19be03"]   # chipIds, pixel 0 → end
/show                       # the live, desired state everyone renders
  power                     : true
  brightness                : 0–255
  effect                    : "chase" | "breathe" | "sparkle" | "wave" | "flicker" | "strobe" | "rainbow" | "solid" | "paint"
  palette                   : ["#FF4E1A", "#FFB347", ...]    # 1–6 colours
  speed                     : 1–10
  direction                 : "forward" | "reverse" | "center"
  sceneId                   : "campfire" | null      # which scene this came from, for UI
  startedAt                 : <server timestamp ms>
  fadeMs                    : 0–600000               # crossfade into this state
/scenes/{sceneId}           : { name, tag: "chill"|"party"|"holiday"|"custom", effect, palette, speed, direction, brightness, builtIn }
/schedules/{id}             : { enabled, trigger: { type: "time"|"sunset"|"sunrise", time: "20:00", offsetMin }, days: [0–6], action: { type: "scene"|"off", sceneId }, fadeMs }
/paint/{chipId}             : "FF4E1AFF8A2B..."      # hex string, 6 chars per pixel, used when effect == "paint"
/devices/{chipId}
  name                      : "Back fence"
  side                      : "left" | "back" | "right" | "front"   # where it's drawn on the yard map
  pixelCount                : 70
  gapBefore                 : 0                      # virtual pixels between this and the previous section (gate/gap)
  reversed                  : false
  maxMilliamps              : 3000
  uid                       : "<device auth uid>"
  status                    : { online, lastSeen (server ts), rssi, ip, fw, uptimeS, freeHeap }
  commands                  : { identify: <ts>, restart: <ts> }   # board acts on changes newer than its boot
/pending/{chipId}           : { uid, fw, seenAt }    # board registered but not yet claimed
/deviceUids/{uid}           : true                   # index of claimed device auth UIDs, written by the owner when claiming; lets rules check "is a device" in O(1)
```

The old `/lights/...` per-pixel tree is retired; the app no longer reads it.

**Built-in scenes** (seeded by the app on first run if `/scenes` is empty): Campfire, Aurora, Ocean Drift, Dinner Glow, Party, Lightning, Candy Cane, Haunted — palettes as in the mockups.

## 7. Firmware (ESP8266 / NodeMCU)

**Stack:** PlatformIO (`board = nodemcuv2`), Arduino ESP8266 core, in a new top-level `firmware/` directory.

**LED driver:** **NeoPixelBus with the UART1 method on GPIO2 / D4** (`NeoEsp8266Uart1Ws2812xMethod`). GPIO2 is UART1 TX, so pixel output is hardware-timed and doesn't glitch when Wi-Fi interrupts fire — a known problem with bit-banged drivers on ESP8266. (The NodeMCU's onboard blue LED shares GPIO2 and will flicker with data; harmless.)

**First task of M2 — memory go/no-go spike:** on one real board, run TLS stream + a second TLS connection for writes + 150 pixels at 50 fps, and log free heap for 30 minutes.
- Pass (≥ 15 KB free, no crashes/reconnect loops) → design as below.
- Fail → **fallback (builder's call, no owner input needed):** one persistent keep-alive HTTPS connection; poll `/boards/{chipId}.json`-style combined reads with ETag every ~400 ms (keeps tap-to-light < 1 s) and send heartbeat/leader writes on the same connection. If needed, mirror the data a board reads into one combined node per board so a single request gets everything.
- If even the fallback can't hold, stop and tell the owner before going further (an ESP32-C3 board is the escape hatch).

**Boot behaviour**
1. No saved Wi-Fi → **setup mode**: start AP `ESPL-Setup-<last 4 of chipId>` (WPA2, password `espl-setup` printed in the app), first pixel pulses cyan.
2. Saved Wi-Fi → connect; on success, NTP sync, sign in to Firebase, stream `/show`, `/devices/{me}`, `/paint/{me}`, `/config/fenceOrder` and the `pixelCount` of other devices (needed for global index).
3. Wi-Fi lost → keep rendering the last show, retry with backoff. If saved Wi-Fi fails for 5 minutes after boot, also raise the setup AP (alongside retrying) so creds can be changed without re-flashing.
4. Factory reset: hold the board's **FLASH** button (GPIO0) for 5 s while running → wipe Wi-Fi, back to setup mode. (Read GPIO0 only after boot; holding it during power-up enters the bootloader instead.)

**Setup-mode HTTP API (192.168.4.1)**
- `GET /info` → `{ chipId, fw, mac }`
- `GET /scan` → nearby networks seen by the board (naturally 2.4 GHz only) with RSSI
- `POST /provision` `{ ssid, password }` → saves, replies `200`, then reboots and joins
- `GET /` → minimal HTML form doing the same (browser fallback)

**Cloud**
- Firebase API key and DB URL are compile-time constants (owner's own project).
- Board signs in with Firebase Auth **anonymous** via REST, persists its refresh token in flash, and writes `/pending/{chipId}` until claimed.
- Talks to RTDB over its REST/streaming (server-sent events) API using BearSSL. The builder picks the client library, but it **must** leave enough heap for 150 pixels and stable TLS (budget: ≥ 15 KB free heap at steady state; report `freeHeap` in status so it's visible). See the spike above.
- Heartbeat: write `/devices/{me}/status` every 30 s. App treats `lastSeen` older than 90 s as offline.

**Rendering**
- ~50 fps target loop; effects are pure functions of `(globalIndex, t, params)`.
- Crossfade over `fadeMs` when `/show` changes.
- **Power limiting:** estimate current as `Σ (r+g+b)/255 × 20 mA` per pixel and scale brightness so it stays ≤ `maxMilliamps`.
- `identify` command: flash white for 5 s with a cyan dot running from pixel 0 (also used by the setup blink test).

**Schedules** run on the boards (the phone may be off and there are no Cloud Functions). Only the **leader** — the first online board in `fenceOrder` — evaluates schedules (NTP time + sunrise/sunset computed from `/config/location`) and writes the resulting `/show`. If the leader is offline for > 2 min, the next online board in order takes over (each board can see others' `lastSeen`).

## 8. Android app

**Stack:** Kotlin, Compose, Material 3 with a fully custom dark theme, Navigation Compose, ViewModels + a repository layer over RTDB (Kotlin Flows). Fonts bundled in `res/font`: Space Grotesk (headings), Inter (body), JetBrains Mono (readouts). Single-activity.

**Visual language** (from the mockups): near-black ground `#06070C`, panels `#0D1019` with `#1C2233` borders, primary text `#E8ECF5`, secondary `#9AA3B8`, accent electric cyan `#5EE7FF`, online green `#3DFFA2`. Large rounded corners (16–28 dp). Light colours are the brightest thing on screen — glowing dots with soft halos. Floating bottom nav bar: Yard, Scenes, Studio, Fence, Schedule.

**Screens** (match the mockups):
1. **Yard (home):** live top-down yard map. Sections are drawn on their `side` (left/back/right/front, any number per side) in `fenceOrder`, sized by pixel count; gaps (`gapBefore > 0`) are drawn as a visible break labelled "Gate"/"Gap". Default is the U from the mockup, animated with the same effect function as the firmware (a Kotlin port, so preview ≈ reality); current scene name + effect; power button; brightness slider; 4 quick scenes; "x of y online" pill.
2. **Scenes:** filter chips All/Chill/Party/Holiday; 2-column cards with animated mini strip; tap = apply (writes `/show` with the scene's params, `startedAt = server time`); "PLAYING" badge; + opens Studio. Long-press a custom scene → rename/delete.
3. **Studio:** live preview strip; 8 effect tiles; 4 palettes plus a custom palette editor (pick up to 6 colours); speed 1–10; direction →/↔/←; **Send to fence** (writes `/show`); **Save as scene**.
4. **Fence:** list of controllers with status; tap one to select for **paint mode** (brushes incl. eraser, tap pixels, Fill all) — painting switches `/show.effect` to `paint` and writes `/paint/{chipId}`; **+** → Setup; "Controller health →".
5. **Schedule:** tonight timeline; list of automations with toggles; add/edit automation (trigger time or sunset/sunrise ± offset, days, scene or off, fade). On first schedule using sunset, ask for location once and store in `/config/location`.
6. **Add Controller (setup flow):** power-up instructions → scan for `ESPL-Setup-*` (Wi-Fi scan; needs `ACCESS_FINE_LOCATION` / `NEARBY_WIFI_DEVICES` on 33+) → pick home network from the **board's** `/scan` list + password (option to remember creds locally, encrypted) → progress checklist (join AP via `WifiNetworkSpecifier` + `bindProcessToNetwork`, `POST /provision`, release network, wait for `/pending/{chipId}`) → claim: name, side, position in fence order, pixel count, which end is pixel 1, "gap before this section?" (length + LEDs/m) → blink test with "Runs backwards" / "Wrong section" fixes → done. Fallback text points to the browser page at 192.168.4.1. On API < 29, skip the auto-join and show the browser fallback directly.
7. **Controller Health:** online/last heartbeat/uptime, signal bars, chip ID, firmware, Wi-Fi + RSSI, pixels; power supply limit slider (writes `maxMilliamps`) with explanation; Identify, Restart, Change Wi-Fi (sends board back to setup mode via a command), Edit placement; Remove controller (deletes `/devices/{id}`, removes from `fenceOrder`).

**Demo mode (for testing before hardware):** a debug-build-only "Add demo controller" action on the Fence screen creates fake `/devices` entries (no real board) so every screen is exercisable on the phone before any board is flashed. (The App Distribution build is the debug build, so demo mode is available there.) Demo devices are clearly labelled and removable.

## 9. Security

The Firebase API key is public (committed `google-services.json` in a public repo), so anyone can create an anonymous Firebase user. RTDB rules must therefore restrict by UID, not just `auth != null`:

- `/owner` may be written only if it doesn't exist yet (first app launch claims ownership); after that only the owner can change it.
- `/show`, `/scenes`, `/schedules`, `/config`, `/paint`, `/devices/*` (except `status`): read/write by the owner; **read** by any UID listed in `/devices/*/uid`.
- `/devices/{id}/status`: written only by that device's `uid`.
- `/show`: also writable by device UIDs (needed for the schedule leader).
- `/pending/{chipId}`: a device may create its own entry; the owner reads and deletes it.
- Claiming = owner writes `/devices/{chipId}` with the pending `uid` and `/deviceUids/{uid} = true`, then deletes `/pending/{chipId}`. Rules check device access through `/deviceUids`.

Rules are committed as `database.rules.json` and deployed by the owner via the Firebase console or CLI.

Update (2026-11-28): the app signs in with Google (Credential Manager → Firebase `GoogleAuthProvider`), so the owner UID is stable across reinstalls and phones. A pre-existing anonymous session is linked to Google, keeping its UID. Controllers still use anonymous auth, so both providers stay enabled. Recovery for a wrong account: switch account in-app, or clear `/owner` in the console.

## 10. Delivery & testing

**Stable signing (owner approved adding the secrets):** generate one keystore; store it base64-encoded plus its passwords/alias as GitHub secrets (e.g. `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`); CI decodes it and the debug build type signs with it. The keystore is never committed (`.gitignore` it); a copy is kept outside the repo for the owner. Result: every App Distribution build installs as an update over the last one and the owner stays the owner. The first build with the new key needs one uninstall, since it's signed differently from today's — after which the owner re-claims `/owner` once (fresh database, nothing lost).

Milestones, each pushed to `main` so it lands on the phone via App Distribution:

1. **M1 — App on Firebase, no hardware needed:** stable signing, new theme, navigation, Yard/Scenes/Studio/Fence/Schedule screens wired to the new RTDB model, effect preview engine, demo mode, security rules. Owner can test every screen on their phone.
2. **M2 — Firmware + onboarding:** memory spike first (§7), then `firmware/` project, setup AP + HTTP API, Firebase auth/stream, effects, sync, power limit, heartbeat, commands; app setup flow and Controller Health. Owner flashes boards over USB and onboards them.
3. **M3 — Schedules + polish:** leader election and schedule execution on the boards, sunset support, paint mode end-to-end, custom palettes, edge cases (offline boards, re-provisioning).

Testing: unit tests for effect functions (shared expectations between Kotlin and C++ versions — same inputs, same colours), data mapping and rules (Firebase emulator if practical); manual on-device test checklist per milestone. CI keeps building the debug APK on push to `main`.

## 11. Left to the builder

- Choice of ESP8266 Firebase/REST client library, within the heap budget in §7.
- Exact effect maths and palette interpolation, as long as Kotlin preview and firmware produce the same colours.
- Code structure/module layout inside the app and firmware.
- Whether to add a Gradle wrapper for local builds (CI doesn't need it).
- Custom palette editor UI details and the add/edit automation form layout (follow the visual language).
- Exact heartbeat/backoff timings within the bounds above.

## 12. Calls made on the owner's behalf (not explicitly requested)

- Hardware assumptions: WS2812B, 5 V, one NodeMCU per section, Left/Back/Right with 40/70/40 px placeholders (all editable in setup).
- Gaps modelled as virtual pixels (`gapBefore`), entered as metres × LEDs/m in setup.
- The memory fallback design (single keep-alive connection with polling) is decided up front so M2 isn't blocked on a question.
- FLASH-button hold for Wi-Fi reset.
- Schedules, sunset triggers, paint mode, power-supply limiting, demo mode.
- Visual language and fonts.
- Retiring the old per-pixel `/lights` data.
- Google sign-in for the phone (owner UID survives reinstalls); anonymous auth for controllers; owner-UID rules.
- Firmware OTA deferred to after v1.
