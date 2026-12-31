---
name: orbit-project-engineer
description: Engineering guide for the Kova project (formerly Orbit; watch controls Windows PC, Android phone and Android TV). Use when changing Kova code, protocol, build files, pairing/security, watch actions, phone PC Screen/beam or Windows companion behavior; covers module layout, invariants, build and test gates, and where the authoritative docs live.
---

# Kova project engineer

Kova is a Wear OS app that controls a Windows PC over BLE/LAN, an Android phone over
the Wear OS data layer, and an Android TV over encrypted local Wi-Fi. The phone also has
a local-Wi-Fi **PC Screen** mirror/control feature (and local file beam). One direction
only: the watch sends control. PC/phone/TV reply only with status/pairing/heartbeat/
text-insertion acknowledgements, plus the approved watch-action allowlist with explicit
watch-side approval.

## Read first
- `docs/PROJECT_CONTEXT.md` — current behavior, decisions, constraints.
- `docs/HANDOFF.md` — current state, recent changes, exact gates, unverified items.
- `src/README.md` — install, pairing, permission and troubleshooting reference.
- `docs/ARCHITECTURE.md` — protocol, security, UI and testing notes.
- `docs/TEST_REPORT.md`, `docs/SKILLS.md` — test evidence and skill inventory.

## Modules
| Path | Stack | Notes |
| --- | --- | --- |
| `src/wearApp` | Kotlin, Wear Compose **Material 2** (`compose-material` 1.7.2), Tiles | Hub, PC/Phone/TV screens, air mouse, tiles, watch actions |
| `src/phoneApp` | Kotlin, Compose + Views/Material | Hub/Super Device, PC Screen Wi-Fi desktop, commands, routines, battery, watch actions, beam |
| `src/tvApp` | Kotlin, Compose TV Material | TV pairing/remote UI, LAN server, accessibility cursor/input |
| `src/pcApp/OrbitPC` | C# WPF, .NET 8, `net8.0-windows10.0.19041.0` | BLE GATT client, LAN server, PhoneDesktopServer, `SendInput`, window control, tray, voice |
| `src/pcApp/OrbitPC.Tests` | xUnit | Protocol, mouse, window filter, config, autostart, LAN, voice, token sync |
| `src/pcApp/KovaInstaller` | C# WPF | `Kova-Setup-1.0.exe` installer source |
| `src/shared` | Kotlin/`org.json` | Protocol, watch-action rules, theme tokens, sound |

All three Android apps use `applicationId com.pieceofsheit.watchremote` (the Wear data
layer requires the watch and phone to match). Never change app IDs without explicit
approval. Visible branding is **Kova**; internal identifiers (`OrbitPC`, `OrbitConfig`,
`ORBITPC1`, `ORBITTV1`, `orbit_*` prefs, `BeaconTokens`, `BeaconGeneratedTokens`) stay.

## Hard invariants
- Keep control one-way: only the fixed watch-action allowlist (`WatchActionRules` /
  `LanWatchActions`: RING, SEND_TEXT, SET_TIMER, OPEN_SCREEN, MUTE_CUES, MEDIA_CONTROL,
  GET_STATUS, WATCH_MUTE, INSTALL_APK, CLEAN_RAM) after explicit watch-side approval
  under Settings → Controller access; revocable, rate-limited.
- Preserve explicit pairing: watch-side Approve is the authorization; the 6-digit code
  is a visual check. Three bad tokens clear pairing. TV pairing uses ECDH P-256 + SAS
  + HMAC-SHA256.
- Never store or bypass a PIN/pattern/password/biometric; unlock only works when the
  lock is swipe-only or already unlocked.
- Phone `INTERNET` is allowed **only** for local Wi-Fi PC Screen discovery/mirror/control
  (UDP 41742, TCP 41743, private/loopback addresses only) and local file beam. Never add
  cloud accounts, ads, analytics or telemetry; keep the private-LAN checks.
- Keep signing config, minSdk (phone/TV 26, wear 30), compile/target SDK 37, AGP 9.5.3,
  Gradle 9.6.0, Kotlin 2.3.20 unless the task explicitly upgrades them.
- Wear UI stays Material 2 and release builds on device. Do not migrate to Wear M3
  without approval.
- No dwell click or wrist-twist click. Bezel left turn = left click, right turn =
  right click on Air Mouse; bezel scrolls on the TV remote.
- Hub is two wedges (PC upper-left, Phone lower-right, centre settings circle) with no
  TV; four wedges (PC top, Android right, TV bottom, Settings left) when TV is
  paired/found. TV discovery runs in `OrbitApp` while resumed.
- Air Mouse and overlays scroll with vertical top/bottom padding (44–48 dp); other
  watch lists keep round safe content padding. Never put full-width rows at the circle
  edge in a non-scrollable column.
- TV Air Mouse uses absolute `MOUSE_ABS` over authenticated UDP/TCP as its default.
- Never print, log, paste or commit API keys, pairing tokens or DPAPI blobs.
- Watch `CLEAN_RAM` may kill background processes of user-installed apps only; wear
  manifest keeps `KILL_BACKGROUND_PROCESSES` for that action only.
- The repository is `notdropkun/Kova` (renamed from `Orbit` on 31 Dec 2026). Windows exes (`binaries/windows/`,
  `installer/*.exe`) are git-ignored and ship via GitHub Releases.

## Build and test gates
Gradle (from `src/`, JAVA_HOME = Android Studio JBR; pass `--no-daemon` on low RAM):
```powershell
.\gradlew.bat :shared:testDebugUnitTest :phoneApp:testDebugUnitTest :wearApp:testDebugUnitTest --console=plain --no-daemon
.\gradlew.bat :phoneApp:assembleRelease :wearApp:assembleRelease :tvApp:assembleRelease --console=plain --no-daemon
```
PC (from `src/`):
```powershell
& 'C:\Program Files\dotnet\dotnet.exe' test .\pcApp\OrbitPC.Tests\OrbitPC.Tests.csproj --nologo
powershell -ExecutionPolicy Bypass -File .\pcApp\build-pc.ps1
```
Copy new release APKs into `binaries/phone/Kova-1.0-phone.apk`,
`binaries/tv/Kova-1.0-tv.apk`, `binaries/watch/Kova-1.0-watch.apk`. `build-pc.ps1` builds
`dist/Kova.exe` + `dist-installer/Kova-Setup-1.0.exe` and copies them into
`binaries/windows/` and `installer/`. `src/local.properties` must point `sdk.dir` at the SDK.

## Working rules
- Every source change needs a build/test gate; record results in
  `docs/TEST_REPORT.md` and update `docs/HANDOFF.md`/`docs/PROJECT_CONTEXT.md`.
- Protocol changes touch `shared/` and the PC parser together; add tests on both sides.
- A passing compile is not hardware verification. BLE, sensors, accessibility, TV
  overlay, keyboard insertion, tiles, PC Screen mirroring and OEM behavior require a
  device run — record as unverified.
- Prefer the smallest change that preserves architecture and UI.
- Do not kill `Kova.exe` by name; ask before stopping or rebuilding it.
- Never commit local paths, machine names, IP addresses, secrets, keystores or large
  Windows binaries.
