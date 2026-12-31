# Kova Architecture & Security Design

Last updated: 2026-12-31 (Kova v1.0).

## Transport layers

| Link | Protocol | Security model |
| --- | --- | --- |
| **Watch ↔ PC** | Bluetooth LE GATT (Watch = GATT Peripheral/Server, PC = GATT Central/Client) | 6-digit visual code + explicit Watch **Approve**, shared random secret token persisted locally, `MTU >= 40` gate, 3-strike token rejection, strict `LinkState.Connected` gate on PC before accepting cursor/click packets |
| **Watch ↔ Phone** | Wear OS `MessageClient` & `DataClient` | Bound to Android apps sharing `com.pieceofsheit.watchremote` paired through the Wear OS companion app. Google's Data Layer may relay messages through Google's cloud when devices are apart; the watch can be set to **Internet commands → Local only** to refuse away sends. |
| **Watch ↔ TV** | Local Wi-Fi TCP + UDP (`ORBITTV1` beacon + NSD) | Private RFC 1918 LAN IPs only (`LanSecurity.isPrivateLanAddress`), `usesCleartextTraffic="false"`, ECDH P-256 ephemeral key agreement, 6-digit SAS confirmation, HMAC-SHA256 authenticated frames |
| **Watch ↔ PC (LAN, optional)** | Encrypted local TCP/UDP (`ORBITPC1`) | ECDH P-256 pairing and HMAC/AES frames; used for typing, files, music, watch actions and phone relay |
| **Phone ↔ PC (LAN)** | `PhoneDesktopServer` UDP discovery (41742) + TCP stream/control (41743) | Private/loopback LAN addresses only; local discovery, screen mirror stream, pointer/window/text/file commands. `phoneApp` declares `INTERNET` for this feature and local file beam only. |

`phoneApp` has **no accounts, ads or telemetry**. Its `INTERNET` permission exists for
local Wi-Fi PC discovery/mirror/control and local file beam, not cloud services.

---

## Module architecture (`src/`)

- **`shared` (Kotlin JVM)**
  - `Protocol.kt`: Wear OS Data Layer paths, `StepType`, `Routine` JSON serialization & validation.
  - `TvProtocol.kt`: binary & HMAC-SHA256 TV frame codecs, TV app chunk assembler, private LAN address validator.
  - `PcLanProtocol.kt`: PC LAN opcodes, ECDH pairing frames, file and watch-action contracts.
  - `EcosystemProtocol.kt`, `BeamProtocol.kt`: `NowPlaying`, `DeviceInfo`, `EcosystemSnapshot`, `WatchActionType` / `WatchActionRules` / rate limiter, relay allowlists, beam metadata.
  - `BeaconTokens.kt`, `OrbitThemeTokens.kt`, `OrbitSoundEngine.kt`: Pearl & Ice / Pearl & Gold palette tokens (generated from `design/beacon-tokens.json`), accents, synthesized cues.
- **`wearApp` (Wear OS / Compose Material 2)**
  - `HubScreen.kt` + `HubHitTest.kt`: adaptive hub. Two diagonal wedges with a centre settings circle when no TV is paired/found; four wedges (PC top, Android right, TV bottom, Settings left) when a TV is paired or found. TV discovery runs in `OrbitApp` while resumed; a found TV shows Pair/Later, then Confirm code overlays.
  - `AirMouse.kt` + `AbsolutePointer.kt` + `PointerCalibrationWizard.kt` + `WristPointer.kt` + `MotionMath.kt`: sensor pipeline, 1 Euro filter, relative wrist pointing for PC and absolute normalized pointing for TV; 3-slot calibration stores split per device (`orbit_calibration_pc`, `orbit_calibration_tv`). **Dwell and wrist-twist clicks are removed permanently.** `ClickDetector` remains only as a legacy relative-path helper.
  - `AirMouseScreen.kt`: round-safe scrollable layout with top/bottom padding; single-tap left click, two-finger tap right click, two-finger hold drag, bezel left turn = left click, right turn = right click; calibration overlays; PC/TV typing overlay. PC typing uses the LAN client when connected, else BLE.
  - `BleServer.kt`: single serialized BLE notification writer, latest-wins mouse coalescing, 2–4 s heartbeat with device name; PC BLE callbacks dispatch to the WPF UI thread.
  - `WifiTvClient.kt` / `WifiPcClient.kt`: private-LAN discovery/pairing/transport with reconnect backoff; TV text chunks and PC LAN text/file chunks.
  - `WatchActionController.kt` + `WatchMuteController.kt` + `WatchMemoryCleaner.kt`: approved watch action executor with explicit controller grants, rate limit, mute session restore, and `CLEAN_RAM` (kills background processes of user-installed apps, clears Kova temp cache, runs GC, reports free RAM).
  - `OrbitSettingsScreen.kt` / `ActionsScreen.kt` / `OrbitApp.kt`: settings, controller approvals, action list, navigation, lifecycle.
  - `OrbitTileService.kt`, `OrbitQuickTileService.kt`, `OrbitTiles.kt`: Kova Shortcuts and Kova Quick tiles.
- **`phoneApp` (Android / Kotlin)**
  - `KovaPhoneApp.kt`, `MainActivity.kt`, `PhoneUi.kt`: Compose/Views hybrid Kova UI with **Hub**, **PC Screen**, **Watch** and **Settings** tabs; Super Device cards (`AetherSuperDeviceView`), permissions onboarding, sound/accent sync.
  - `WifiDesktopClient.kt`: Wi-Fi-only LAN client for discovery, PC screen mirror frames, pointer/click/drag/scroll, text, window actions and file send.
  - `PhoneWearListenerService.kt` + `PhoneCommandExecutor.kt`: executes watch commands via media session, ringer/DND, flashlight, find phone, battery, app list and routines.
  - `RemoteAccessibilityService.kt`: routine recording/replay and swipe-only lock/unlock.
  - `WatchActionSender.kt`: sends approved watch actions (ring, stop ring, mute, status, open music, clean RAM) over the Data Layer.
  - `BeamReceiver.kt` / send helpers: phone↔watch file beam and music on watch.
- **`tvApp` (Android TV / Kotlin + Compose TV)**
  - `TvServer.kt` + `TvAccessibilityService.kt`: persistent LAN receiver, floating spatial cursor overlay with absolute moves, clicks, drag, scroll, D-pad and main-thread text injection.
  - `TvHomeScreen.kt`: pairing code card, remote card, installed apps, TV name and accent sync.
- **`pcApp` (.NET 8 / C# WPF + WinForms Tray)**
  - `OrbitPC`: WinRT BLE GATT client (`BleClient`), Win32 `SendInput` cursor/click/Unicode keyboard controller (`InputController`), window management (`WindowController`), DPI-aware Kova Control Center WPF UI (`MainWindow`), tray controller (`TrayIcon`), encrypted LAN server (`LanServer`), `PhoneDesktopServer` (desktop mirror stream + phone input), relay, media bridge and optional voice transcription.
  - `Watch Actions` card uses `LanWatchActions` including `CLEAN_RAM`; watch status shows free RAM.
  - `KovaInstaller`: self-contained `Kova-Setup-1.0.exe` with compressed `Kova.exe` + optional ADB APK installer.

---

## Round-screen UI rules (Wear OS)

- Material 2 only; release build on device.
- Air Mouse and its overlays (calibration chooser, calibration/test, Fix step, typing) scroll vertically with 44–48 dp top and bottom padding so corner buttons can move to the centre of the circle.
- Other scrolling screens use `ScalingLazyColumn` with `contentPadding` top 34 dp and bottom 32–34 dp.
- File detail chips use 42 dp top/bottom padding with 16 dp side padding.
- Do not place full-width rows near the top/bottom edge in a non-scrollable column.
