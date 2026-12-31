# Kova — project context

Last updated: 2026-12-31 (Kova v1.0). Records behavior, decisions and constraints;
`src/README.md` covers source-level install, pairing and troubleshooting.

## What Kova is
One Wear OS watch controls a **Windows PC**, an **Android phone** and an **Android TV**.
Visible product branding is **Kova**; internal identifiers (`OrbitPC`, `OrbitConfig`,
`ORBITPC1`, `ORBITTV1`, `orbit_*` prefs, `BeaconTokens`, `BeaconGeneratedTokens`,
`BeaconSurfaceMode`, module names) are preserved. Package ID stays
`com.pieceofsheit.watchremote` on all three Android apps; the GitHub repository is
`notdropkun/Kova` (renamed from `Orbit`).

Direction is one-way by default: watch → PC/phone/TV. Targets reply only with pairing,
status, battery, app lists, text-entry results and acknowledgements. The fixed,
watch-approved, revocable, rate-limited watch-action allowlist is the only exception.
The phone↔PC local-Wi-Fi PC Screen mirror/control and file beam is a separate feature
originated by the phone for its own local session; it does not control the watch.

## Repository layout
```
.
├── README.md, AGENTS.md, AI_GUIDE.md, GEMINI.md, CONTRIBUTING.md, SECURITY.md, LICENSE
├── .github/                              # issue/PR templates, social preview
├── .agents/skills/                       # project + Android + UI skills
├── binaries/{phone,tv,watch}/            # Kova-1.0-*.apk release APKs
├── docs/                                 # guides, architecture, test evidence
│   └── images/                           # Kova banner, lineup, icon strip, screenshots
└── src/                                  # Gradle root + .NET solution
    ├── README.md                         # install/pairing/permission reference
    ├── shared/                           # protocol, crypto, tokens, sound, watch-action rules
    ├── phoneApp/                         # Android phone app (Kova Hub, PC Screen, watch control)
    ├── tvApp/                            # Android TV companion (Compose TV Material)
    ├── wearApp/                          # Wear OS app (Compose Material 2 + Tiles)
    ├── pcApp/OrbitPC/                    # C# WPF .NET 8 Windows app
    ├── pcApp/OrbitPC.Tests/              # xUnit tests
    ├── pcApp/KovaInstaller/              # Kova-Setup-1.0.exe source
    └── connect-*.ps1                     # wireless ADB build/install helpers
```

`binaries/windows/` and `installer/*.exe` are git-ignored; Windows executables ship via
GitHub Releases.

## Stack and pins
| Item | Value |
| --- | --- |
| AGP / Gradle / Kotlin | 9.5.3 / 9.6.0 / 2.3.20 |
| compileSdk / targetSdk | 37 / 37 |
| minSdk | phone 26, TV 26, wear 30 |
| Compose BOM | 2026.03.01 |
| Wear Compose | 1.7.2 (`compose-material`, Material 2) |
| Tiles / ProtoLayout | 1.6.2 / 1.4.2 |
| Play Services Wearable | 20.0.1 |
| Phone UI | Jetpack Compose + Android Views/Material (hybrid) |
| TV UI | Compose TV Material |
| PC app | C# WPF, `net8.0-windows10.0.19041.0`, self-contained `win-x64` |
| Signing | Local builds without `ORBIT_KEYSTORE_*` env vars sign release APKs with the debug key (sideload). No workflow is shipped in-repo for signing; supply your own keystore env vars to sign with your key. |
| Android package ID | `com.pieceofsheit.watchremote` (wear, phone, TV) |

## Current UX and architecture (Kova v1.0)
- **Theme:** **Pearl & Ice** (dark) and **Pearl & Gold** (light) across watch, phone, TV
  and PC, with shared accent palette (`Blue`, `Pink`, `Purple`, `Teal`) and synthesized
  sound cues.
- **Watch hub:** adaptive. With no TV paired/found: two diagonal wedges — PC (upper-left),
  Phone (lower-right), small centre Settings circle. With a TV paired or found: four
  wedges — PC top, Android right, TV bottom, Settings left. TV discovery runs in
  `OrbitApp` while resumed; a found TV shows Pair/Later, then Confirm code.
- **Watch screens:** Windows/Android/TV controls, Air Mouse (`AirMouseScreen`), files &
  music, Actions, Settings. Dwell and wrist-twist clicks are removed permanently; bezel
  left = left click, right = right click on Air Mouse, and scrolls on the TV remote.
  PC and TV calibrations use separate 3-slot stores (`orbit_calibration_pc`,
  `orbit_calibration_tv`). Air Mouse and overlays scroll with 44–48 dp top/bottom padding;
  other watch lists use round-safe content padding.
- **Tiles:** `OrbitTileService` (Kova Shortcuts) and `OrbitQuickTileService` (Kova Quick).
- **Typing:** watch PC typing uses `WifiPcClient` when LAN is connected, else BLE. PC BLE
  callbacks dispatch to the WPF UI thread; TV `insertText` runs on the main thread with a
  callback. Voice is streamed ADPCM in memory (never written to a file) and needs MTU ≥ 517.
- **Watch actions:** fixed allowlist (`WatchActionRules` / `LanWatchActions`): RING,
  SEND_TEXT, SET_TIMER, OPEN_SCREEN, MUTE_CUES, MEDIA_CONTROL, GET_STATUS, WATCH_MUTE,
  INSTALL_APK (watch PackageInstaller consent only), CLEAN_RAM. Controller approval is
  explicit on the watch under **Settings → Controller access**, revocable, rate-limited.
  `CLEAN_RAM` kills background processes of user-installed apps only, clears Kova temp
  cache, runs GC and reports free RAM; `GET_STATUS` includes `ramFreeMb`.
- **Phone app:** Kova Hub with **Super Device** cards (`AetherSuperDeviceView`), **PC
  Screen** mirror/control over local Wi-Fi, **Beam to PC**, **Watch** status/pairing,
  **Send** tab, **Settings**, and permissions onboarding. It executes watch commands
  (media, volume, ringer, flashlight, find phone, lock/unlock swipe-only, app list,
  routines) through `PhoneCommandExecutor` / `RemoteAccessibilityService` and sends
  approved watch actions via `WatchActionSender`.
- **Phone ↔ PC local Wi-Fi:** `WifiDesktopClient` (phone) discovers/connects to
  `PhoneDesktopServer` (PC): UDP discovery 41742, TCP stream/control 41743; accepts only
  private/loopback LAN addresses. Supports desktop frame streaming, pointer click,
  right-click, drag, scroll, text, window actions (minimize/maximize/close/lock/minimize
  all/fullscreen/alt-tab/play-pause/mute/volume) and file transfer to Downloads. This is
  why the phone declares `INTERNET`, `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE` and
  `CHANGE_WIFI_MULTICAST_STATE`. No accounts, ads or telemetry.
- **Wear Data Layer:** watch↔phone messages may relay through Google's cloud when apart.
  Watch Settings has **Internet commands on / Local only** (away sends refused in Local
  only). No public cloud switch exists on Wear OS.
- **TV app:** `TvActivity`/`TvHomeScreen` pairing/remote/apps/accent; `TvAccessibilityService`
  floating absolute cursor overlay; `TvServer` LAN-only NSD/TCP/UDP server. TV Air Mouse
  uses absolute `MOUSE_ABS` normalized `(u,v)` over authenticated UDP/TCP and a 5-pose
  calibration. TV pairing: ECDH P-256 + 6-digit SAS + HMAC-SHA256 frames.
- **PC app:** Kova Control Center WPF dashboard (telemetry, pairing, trackpad, media,
  system, keyboard, Wi-Fi LAN, watch actions, files/phone relay), BLE GATT client
  (`BleClient`/`GattLink`/`PairingService`), encrypted LAN server (`LanServer`),
  `PhoneDesktopServer`, tray (`TrayIcon`), autostart, optional voice transcription
  (OpenAI, Gemini, DeepSeek, OpenRouter, custom; keys DPAPI-protected, entered only on the
  PC Voice card). Log at `%LOCALAPPDATA%\Kova\kova.log`; config in `%LOCALAPPDATA%\Kova`.
- **Files & relay:** watch↔PC LAN files (100 MB cap, sanitized names, private Downloads
  folder); watch↔phone beam (100 MB cap); phone↔PC commands/text relay through the watch
  (`RELAY_PC` / `RELAY_PHONE`). Watch music plays user-sent audio only.

## Security and state
- Watch stores `pc_paired/address/name/token` and `phone_paired/name`; one PC, one phone.
- Pairing: watch generates the token; PC writes token+name; watch shows "Pair with
  <name>?" and stores only after Approve. 60 s timeout, one central. Three wrong tokens
  clear pairing. `0x34` clears both sides when delivered. BLE link is not bonded/encrypted
  at the link layer in v1; do not claim otherwise.
- Android unlock never bypasses a secure lock; only swipe-only keyguard dismissal or
  already-unlocked actions.
- TV/Wi-Fi traffic stays on RFC 1918 addresses with `usesCleartextTraffic="false"`;
  phone desktop server accepts only private/loopback addresses.
- Keys/tokens/DPAPI blobs are never logged or committed. The PC voice connection test uses
  a silent WAV, never microphone audio.

## Known gaps / unverified
- Hardware, BLE, sensors, microphone, TV accessibility overlay, tiles and OEM battery
  behavior are **unverified** on real devices for Kova v1.0; emulator/Windows captures and
  unit tests are not hardware proof.
- No successful cloud transcription run has been recorded recently; provider availability
  varies.
- Air-mouse tuning constants remain hardware-unvalidated; tune only from measured results.
- Phone↔PC PC Screen streams are unencrypted on the local private network beyond LAN
  scoping in v1; treat it as a same-LAN feature. Do not claim end-to-end encryption for
  the desktop stream unless implemented.
- Automatic phone↔PC file forwarding and retry-on-reconnect file history are not
  implemented.
