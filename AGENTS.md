# AGENTS.md — Kova (open source)

Kova turns a Wear OS watch into a local controller for a **Windows PC** (direct BLE GATT
and encrypted local Wi-Fi LAN), an **Android phone** (Wear OS data layer plus local Wi-Fi
PC Screen mirror/control), and an **Android TV / Google TV** (encrypted local Wi-Fi LAN).
The watch is the controller: **watch → PC/phone/TV** is the default direction. The only
exception is the fixed, watch-approved watch-action allowlist (ring, stop ring, text,
timer, open a Kova screen, mute cues, full watch mute, media control, read watch status,
clean watch RAM, install a stored APK after watch consent). Each controller must be
approved on the watch under **Settings → Controller access**; access is revocable and
rate-limited.

`GEMINI.md` points Gemini CLI here. If a tool cannot auto-load `.agents/skills/<id>/SKILL.md`,
read the file manually.

## Read first (in order)
1. `docs/PROJECT_CONTEXT.md` — architecture, current behavior, decisions, known gaps.
2. `docs/HANDOFF.md` — current state, recent changes, exact test results, unverified items.
3. `src/README.md` — install, pairing, permissions, troubleshooting (source-level reference).
4. `docs/ARCHITECTURE.md`, `docs/HOW_TO_USE.md`, `docs/PAIRING_AND_SETUP.md`,
   `docs/TROUBLESHOOTING.md` — architecture and user guides.
5. `docs/TEST_REPORT.md` — test evidence.

## Current state (2026-12-31, Kova v1.0)
- Visible product branding is **Kova**; internal identifiers, protocol strings, preference
  keys and module names (`OrbitPC`, `OrbitConfig`, `ORBITPC1`, `ORBITTV1`, `orbit_*` prefs,
  `BeaconTokens`, `BeaconGeneratedTokens`, `BeaconSurfaceMode`) are intentionally preserved.
- Theme is **Pearl & Ice** (dark) and **Pearl & Gold** (light), with shared accent tokens.
- **Phone app now declares `INTERNET`** for local Wi-Fi PC Screen discovery/mirror/control
  (UDP discovery port 41742, TCP stream port 41743, private/loopback addresses only) and
  local file beam. It has **no accounts, ads or telemetry**. Do not claim the phone has
  zero `INTERNET`. All docs/templates/skills must reflect this.
- **Watch hub is adaptive:** two wedges with a small centre Settings circle when no TV is
  paired/found (PC upper-left, Phone lower-right), and four wedges when a TV is paired or
  found (PC top, Android right, TV bottom, Settings left). TV discovery runs in `OrbitApp`
  while resumed; a found TV shows a hub prompt (Pair/Later, then Confirm code).
- **Phone app:** Hub / PC Screen / Watch / Settings tabs with Super Device cards
  (`AetherSuperDeviceView`), Wi-Fi desktop mirror/control (`WifiDesktopClient`), Beam to
  PC, permissions onboarding, watch actions, routines, theme/accent sync.
- **PC app:** Control Center WPF dashboard, BLE GATT client, encrypted LAN server,
  `PhoneDesktopServer` (desktop stream + pointer/text/window/file commands for the phone),
  tray, media bridge, voice transcription (optional, user key).
- **Dwell and wrist-twist clicks are removed permanently** from runtime, UI, prefs and
  detectors. `ClickDetector` remains as the legacy relative-path helper only.
- **Bezel on Air Mouse:** turn left = left click, turn right = right click. Bezel on the
  TV remote screen scrolls. PC and TV calibrations use separate stores
  (`orbit_calibration_pc`, `orbit_calibration_tv`, 3 slots each).
- **Round-screen layouts:** Air Mouse and its overlays scroll with top/bottom padding so
  corner buttons can be brought to the centre. Do not put edge buttons in a non-scrollable
  column without round safe padding.
- **Keyboard:** watch PC typing uses `WifiPcClient` when LAN is connected, else BLE.
  PC BLE callbacks dispatch to the WPF UI thread; TV `insertText` runs on the main thread
  with a callback. TV/typing overlays focus the field and show the keyboard.
- **Watch RAM clean:** `CLEAN_RAM` is in the approved watch-action allowlist and has buttons
  on the PC Watch Actions card, the phone Watch actions card and the watch Actions screen.
  The watch kills background processes of user-installed apps (not system apps), clears
  Kova's temp cache, runs GC and reports free RAM. `GET_STATUS` also includes `ramFreeMb`.

## Non-negotiable constraints
- Keep control one-way, with only the approved watch-action exception above. No PC/phone
  packet or UI may control the watch outside `WatchActionRules` / `LanWatchActions`.
  Phone↔PC commands/text may travel through the watch relay (`RELAY_PC` / `RELAY_PHONE`).
  Phone↔PC desktop mirror/file traffic is a separate local-Wi-Fi feature using
  `PhoneDesktopServer` and accepts only private/loopback LAN addresses.
- Preserve explicit pairing: watch-side **Approve** is the authorization; the 6-digit code is
  a visual check. One PC, one phone. Three bad tokens clear the pairing. TV pairing uses
  ECDH P-256 + 6-digit SAS + HMAC-SHA256 frames.
- Keep `applicationId com.pieceofsheit.watchremote` for `wearApp`, `phoneApp` and `tvApp`
  (all three currently share it; wear data layer depends on it). Do not rename the GitHub
  repository (`notdropkun/Orbit`) or package IDs.
- Phone `INTERNET` is allowed only for local Wi-Fi PC Screen discovery/mirror/control and
  local file beam. Never add cloud accounts, analytics or remote telemetry. Keep server-side
  LAN checks (private/loopback only).
- Never bypass or store a PIN/pattern/password/biometric. Phone unlock is swipe-only or
  already-unlocked only.
- Never print, log, paste into chat or commit API keys, pairing tokens or DPAPI blobs.
  Keys are entered only in the PC Voice card. The voice connection test uses a silent WAV.
- Wear UI stays **Wear Compose Material 2** (`compose-material` 1.7.2). Keep the release
  build for devices; debug Compose janks on the watch.
- Keep signing config (debug key for sideload release when no keystore env vars are set),
  minSdk (phone 26, wear 30), compile/target SDK 37, AGP 9.5.3, Gradle 9.6.0, Kotlin 2.3.20
  unless the task explicitly changes them.
- Wear network stays private RFC 1918 with `usesCleartextTraffic="false"`. Wear permissions
  stay minimal; `KILL_BACKGROUND_PROCESSES` exists only for `CLEAN_RAM`.
- Android TV Air Mouse uses absolute pointing (`MOUSE_ABS`), not the relative path as default.
- Do not store watch microphone audio; voice is streamed ADPCM in memory. Watch music stores
  only user-sent audio files.

## Modules
| Path | Stack | Notes |
| --- | --- | --- |
| `src/shared` | Kotlin / `org.json` | Protocol, TV crypto, theme tokens, sound cues, watch-action rules |
| `src/wearApp` | Kotlin, Wear Compose Material 2 1.7.2, Tiles | Hub, PC/Phone/TV screens, Air Mouse, tiles, watch actions |
| `src/phoneApp` | Kotlin, Compose + Views/Material | Hub/Super Device, PC Screen, commands, routines, recording, battery, watch actions, beam |
| `src/tvApp` | Kotlin, Compose TV Material | TV pairing/remote UI, LAN server, accessibility cursor/input |
| `src/pcApp/OrbitPC` | C# WPF, .NET 8, `net8.0-windows10.0.19041.0` | BLE GATT client, SendInput, LAN server, PhoneDesktopServer, tray, voice |
| `src/pcApp/OrbitPC.Tests` | xUnit | Protocol, mouse, window filter, config, autostart, LAN, voice, token sync |
| `src/pcApp/KovaInstaller` | C# WPF | `Kova-Setup-1.0.exe` installer source |
| `binaries/` | Prebuilt outputs | `phone/Kova-1.0-phone.apk`, `tv/Kova-1.0-tv.apk`, `watch/Kova-1.0-watch.apk` (Windows exes ignored, ship via Releases) |
| `docs/images/` | README visuals | Kova banner, lineup, icon strip, real device screenshots |

## Build and test (run inside `src/`)
Gradle (JAVA_HOME = JDK 17+ / Android Studio JBR; `src/local.properties` must point
`sdk.dir` at the SDK; pass `--no-daemon` on low-RAM machines):
```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :shared:testDebugUnitTest :phoneApp:testDebugUnitTest :wearApp:testDebugUnitTest --console=plain --no-daemon
.\gradlew.bat :phoneApp:assembleRelease :wearApp:assembleRelease :tvApp:assembleRelease --console=plain --no-daemon
```
PC:
```powershell
& 'C:\Program Files\dotnet\dotnet.exe' test .\pcApp\OrbitPC.Tests\OrbitPC.Tests.csproj --nologo
powershell -ExecutionPolicy Bypass -File .\pcApp\build-pc.ps1
```
`build-pc.ps1` publishes `dist\Kova.exe`, rebuilds `dist-installer\Kova-Setup-1.0.exe`, and
copies them into `..\binaries\windows\` and `..\installer\`. Copy new release APKs into
`..\binaries\watch\`, `..\binaries\phone\`, `..\binaries\tv\` under Kova release names after
`assembleRelease`. `tvApp` has no unit tests. Update test counts in `docs/TEST_REPORT.md`
when tests change. A passing compile is not hardware verification.

## Working rules
- Every source change needs a build or test gate. Record the command and result in
  `docs/TEST_REPORT.md`; update `docs/HANDOFF.md` and `docs/PROJECT_CONTEXT.md` when behavior
  changes.
- Prefer the smallest change that preserves the existing architecture and UI.
- Use PowerShell on Windows (or bash tools where the harness provides them). Do not assume
  Unix paths on the user's Windows host.
- Do not kill `Kova.exe` by name; ask before stopping or rebuilding it (the exe is locked
  while running).
- Keep docs concise and factual. Mark hardware, BLE, sensor, microphone, TV accessibility,
  tile and OEM behavior **unverified** until tested on real devices.
- Do not commit local paths, machine names, IP addresses, keystores, `.env` files, pairing
  tokens, API keys, build directories or large Windows binaries. `binaries/windows/` and
  `installer/*.exe` are git-ignored; attach Windows assets to GitHub Releases.
- If a skill conflicts with `docs/PROJECT_CONTEXT.md` or `docs/HANDOFF.md`, the docs win.

## Skills
Load the matching skill before working; inventory in `docs/SKILLS.md`.
- `orbit-project-engineer` — modules, invariants, protocol, gates.
- `orbit-wear-experience` — Wear Compose Material 2, hub, air mouse, round UI, tiles.
- `orbit-device-testing` — wireless ADB, manual checklist, unverified reporting.
- `orbit-ble-connectivity` — GATT lifecycle, heartbeat, reconnects, MTU, audio.
- `orbit-air-mouse` — absolute pointer, calibration, bezel/drag gestures.
Official Android skills also live under `.agents/skills/` (android-cli, permission/security,
compose performance, adaptive, edge-to-edge, anr audit, profiler, wear-compose-m3 for explicit
migrations only). Use only when the task matches.

## Definition of done
- Relevant unit tests pass; release APK/exe builds if app code changed; binaries refreshed.
- No new secret, log line, personal path, or app-ID change slipped in.
- `docs/TEST_REPORT.md`, `docs/HANDOFF.md` and `docs/PROJECT_CONTEXT.md` reflect the new state.
- Hardware, BLE, sensor, microphone, tile and OEM claims are marked unverified unless tested
  on real devices.
