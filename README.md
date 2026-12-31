<p align="center">
  <img src="docs/images/kova-banner.png" alt="Kova — your watch, in control" width="100%">
</p>

<p align="center">
  <b>One Wear OS watch. Four surfaces. A quieter way to control your Windows PC, Android phone and Android TV.</b><br>
  No accounts, no ads, no telemetry — and no cloud dependency for local control.
</p>

<p align="center">
  <a href="https://github.com/notdropkun/Kova/releases/tag/v1.0"><img src="https://img.shields.io/badge/Download-Kova%201.0-3DDC97?style=for-the-badge&labelColor=0A1224" alt="Download Kova 1.0"></a>
  <img src="https://img.shields.io/badge/Wear%20OS-3%2B-64D2FF?style=for-the-badge&labelColor=0A1224" alt="Wear OS 3+">
  <img src="https://img.shields.io/badge/Windows-10%20%7C%2011-3DDC97?style=for-the-badge&labelColor=0A1224" alt="Windows 10 / 11">
  <img src="https://img.shields.io/badge/Android-TV-B388FF?style=for-the-badge&labelColor=0A1224" alt="Android TV">
  <img src="https://img.shields.io/badge/License-MIT-8FA8FF?style=for-the-badge&labelColor=0A1224" alt="MIT License">
  <img src="https://img.shields.io/badge/Tests-272%20passing-3DDC97?style=for-the-badge&labelColor=0A1224" alt="272 unit tests passing">
</p>

<p align="center">
  <a href="#what-is-kova">What is Kova</a> ·
  <a href="#why-kova">Why Kova</a> ·
  <a href="#four-surfaces">Four surfaces</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#download--install">Download &amp; install</a> ·
  <a href="#features">Features</a> ·
  <a href="#tech-stack">Tech stack</a> ·
  <a href="#security--privacy">Security</a> ·
  <a href="#build-from-source">Build</a>
</p>

---

## What is Kova

Kova turns a **Wear OS 3+ watch** into a fast, local controller for the screens around you:

- **Windows PC** — Bluetooth LE GATT for cursor, clicks, typing, media and window control, plus an encrypted local Wi-Fi link for files, text and watch actions.
- **Android phone** — Wear OS Data Layer for media, volume, ringer, flashlight, routines, file beam and watch actions, plus a local Wi-Fi **PC Screen** that mirrors and controls your Windows desktop from the phone.
- **Android TV / Google TV** — encrypted local Wi-Fi remote with an absolute air-mouse overlay, D-pad, keyboard and app launcher.

The watch is the controller. Targets reply only with pairing, status, battery, app lists, text-entry results and acknowledgements. The single exception is the fixed, revocable **watch-action allowlist** that you approve on the watch under **Settings → Controller access**.

Kova uses the **Pearl & Ice** dark palette and **Pearl & Gold** light palette, with the same identity across watch, phone, TV and Windows.

---

## Why Kova

- **One controller, four surfaces.** Your wrist replaces juggling a remote, a mouse and a phone.
- **Local by default.** No Kova account, no ads, no telemetry. PC links use direct Bluetooth LE or your private LAN; TV links stay on private RFC 1918 addresses with ECDH P-256 + HMAC-SHA256.
- **Phone `INTERNET` is for local Wi-Fi only.** The Android app declares `INTERNET` so **PC Screen** can discover, mirror and control a Windows PC on the same Wi-Fi network, and so file beam can use the local link. Kova does not send usage data anywhere.
- **Built for the wrist.** Adaptive round-screen hub, absolute air mouse with calibration slots, bezel clicks, keyboards and two watch tiles. No accidental dwell or wrist-twist clicks.
- **Super Device flow.** The phone's Hub shows a Super Device area where discovered PCs and the watch are dragged together to connect, mirror or beam.
- **Open and hackable.** Full source, build scripts and project skills live in the repo — hand them to an AI coding assistant and ask for the tweak you want.

---

## Four surfaces

<p align="center">
  <img src="docs/images/kova-device-lineup.png" alt="Kova on Windows, Android phone, Wear OS watch and Android TV" width="100%">
</p>

| Surface | Module | What it gives you |
| --- | --- | --- |
| **Wear OS watch** | `src/wearApp` | Adaptive PC/Phone/TV/Settings hub, absolute Air Mouse with calibration, D-pad, keyboard, files &amp; music, watch actions, two Tiles |
| **Windows PC** | `src/pcApp/OrbitPC` | BLE GATT server, encrypted Wi-Fi LAN server, phone desktop mirroring (`PhoneDesktopServer`), media bridge, window controls, files, tray |
| **Android phone** | `src/phoneApp` | Hub with Super Device, **PC Screen** mirror/control over Wi-Fi, Watch actions, routines, media/ringer/flashlight, beam, permissions onboarding |
| **Android TV** | `src/tvApp` | Accessibility pointer overlay, absolute Air Mouse, D-pad, bezel scrolling, keyboard, installed-app shortcuts, encrypted LAN pairing |

Shared protocol codecs, crypto, theme tokens and synthesized sound cues live in `src/shared`.

---

## Screenshots

<p align="center">
  <img src="docs/images/kova-icon-strip.png" alt="Kova icon strip and palette" width="100%">
</p>

| Windows PC | Android phone |
| :---: | :---: |
| ![Kova on Windows](docs/images/kova-windows.png) | ![Kova on Android phone](docs/images/kova-phone.png) |
| **Control Center**<br>Live telemetry · Pairing · Trackpad · Media · System · Keyboard · Wi-Fi LAN · Watch actions · Files | **Kova Hub**<br>Super Device · PC Screen · Beam to PC · Watch · Send · Settings |

| Wear OS watch | Android TV |
| :---: | :---: |
| ![Kova on Wear OS](docs/images/kova-watch.png) | ![Kova on Android TV](docs/images/kova-tv.png) |
| **Adaptive hub**<br>PC · Phone · TV · Settings wedges and tile shortcuts | **TV companion**<br>Pairing code · LAN remote server · Accessibility pointer |

> Screenshots were captured on real builds of the Kova apps in emulators / Windows and sanitized to remove local network addresses and host names.

---

## Download & install

All release files are on the **[Kova v1.0 release](https://github.com/notdropkun/Kova/releases/tag/v1.0)**.

| Device | Release asset | Size | SHA-256 |
| --- | --- | --- | --- |
| Android phone (Android 8+) | [`Kova-1.0-phone.apk`](https://github.com/notdropkun/Kova/releases/download/v1.0/Kova-1.0-phone.apk) | 2,616,849 B | `A5B1F88DE4FD03220B06D858BD2ADA893552822F57DCDB0640C5C6C043524FE9` |
| Android TV / Google TV | [`Kova-1.0-tv.apk`](https://github.com/notdropkun/Kova/releases/download/v1.0/Kova-1.0-tv.apk) | 950,212 B | `83A78CE4E8C8A93B553D6622E1F437DD94048AF719592A69C30FE7609C6B1149` |
| Wear OS 3+ watch | [`Kova-1.0-watch.apk`](https://github.com/notdropkun/Kova/releases/download/v1.0/Kova-1.0-watch.apk) | 3,451,485 B | `79883B37BDADD01BB6AE0457689537434F49025C0409514611B3CA30065E7C71` |
| Windows 10 / 11 PC | [`Kova-Setup-1.0.exe`](https://github.com/notdropkun/Kova/releases/download/v1.0/Kova-Setup-1.0.exe) | 234,524,145 B | `50755B0361B1CF177536019C5A612A9D29A3A27DECA35F2F5C61D71CBCCF6A58` |

Every Android package ID is **`com.pieceofsheit.watchremote`** with `versionCode 1` / `versionName 1.0`. The APKs are release builds signed with the Android debug certificate for sideloading. The Windows app version is **1.0** (`Kova.exe`, built and installed by `Kova-Setup-1.0.exe`).

### 1. Install the Windows PC app

1. Download and run `Kova-Setup-1.0.exe`. It installs **Kova** with Start Menu and Desktop shortcuts, an uninstall entry, and optional start-with-Windows.
2. Silent install: `Kova-Setup-1.0.exe --silent`. Uninstall: `Kova-Setup-1.0.exe --uninstall`.
3. Turn on Windows **Bluetooth** for the watch link. Keep the PC and watch on the same Wi-Fi network when you want files, typing, watch actions or phone mirroring.
4. Prefer a portable build? Run `powershell -ExecutionPolicy Bypass -File .\pcApp\build-pc.ps1` from `src/` to produce `src/pcApp/dist/Kova.exe` and the installer.

### 2. Install the Android apps

Enable **Developer options → USB debugging** (or wireless debugging) on the phone, TV and watch, then install with ADB:

```powershell
adb devices -l

# USB serials, or use `adb connect <IP>:<PORT>` for wireless debugging
adb -s <WATCH_SERIAL> install -r .\binaries\watch\Kova-1.0-watch.apk
adb -s <PHONE_SERIAL> install -r .\binaries\phone\Kova-1.0-phone.apk
adb -s <TV_SERIAL>    install -r .\binaries\tv\Kova-1.0-tv.apk
```

On Android TV, you can also install the APK with `adb install -r` or a file manager. On the phone, open **Kova** once and step through the permissions onboarding (notifications, media access, accessibility for routines/lock, DND, unrestricted battery) before entering the Hub.

> Use the **release** watch APK, not a debug build — debug Compose builds drop frames on real watch hardware.

### 3. Pair your devices

1. **Windows PC (Bluetooth LE):** Open Kova on the watch → **Windows → Pair PC** (or **Pair Windows**). On the PC click **Pair watch**, select the watch, then confirm the same 6-digit code and tap **Approve** on the watch.
2. **Windows PC over Wi-Fi (optional, for files/typing/watch actions/phone mirror):** Open **Settings → Controller access** on the watch to approve the PC. On the phone, open **PC Screen** on the same Wi-Fi network and select the discovered PC (or enter its IP) to connect.
3. **Android phone (Wear OS Data Layer):** Pair the watch and phone in the Wear OS companion app first. On the phone open **Kova** and grant permissions; on the watch open **Phone → Pair Phone**. Nearby commands go directly through the data layer. If the watch is away, the Wear Data Layer may relay through Google's cloud unless you set the watch to **Settings → Internet commands → Local only**.
4. **Android TV (Wi-Fi):** Put the watch and TV on the same Wi-Fi network → open Kova on the TV and enable the **accessibility service** → tap **Pair New Device** → approve the matching 6-digit code on the watch.

Full steps and permissions: [`docs/PAIRING_AND_SETUP.md`](docs/PAIRING_AND_SETUP.md) and [`docs/HOW_TO_USE.md`](docs/HOW_TO_USE.md). If a device misbehaves, see [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md).

---

## Features

<details open>
<summary><b>⌚ Wear OS watch — controller hub</b></summary>

- **Adaptive hub:** two diagonal wedges (PC upper-left, Phone lower-right) with a centre Settings circle when no TV is present; four wedges (PC top, Android right, TV bottom, Settings left) when a TV is paired or discovered. A found TV shows a Pair/Later prompt and 6-digit confirm card.
- **Air Mouse (PC and TV):** absolute wrist pointing with 3 calibration slots each, Slow/Normal/Fast range, **Center** snap, left/right click via tap or bezel, two-finger drag, and round-screen scrolling with safe padding.
- **No accidental clicks:** dwell and wrist-twist clicks are removed. The pointer pauses when the screen dims or your wrist drops.
- **Typing and voice:** watch keyboard or voice dictation sends text to the PC (Wi-Fi when connected, else Bluetooth LE) or TV. Voice is streamed as ADPCM and never written to a file.
- **Files and music:** send files to the PC over LAN, beam files to the phone, and play audio stored on the watch. Received watch actions include ring, mute, timer, status with free RAM, and clean watch RAM.
- **Tiles:** **Kova Shortcuts** shows up to three quick-launch buttons for connected devices; **Kova Quick** gives one-tap actions.
- **Settings:** Pearl & Ice / Pearl & Gold theme, accent colour, sound cues, controller access, Internet commands / Local only, and device names.
</details>

<details>
<summary><b>🖥️ Windows PC</b></summary>

- **Control Center UI:** live telemetry (battery, connection state, MTU, LAN port), pairing card with 6-digit code, trackpad/sensitivity, media keys, system controls (minimize/close all, lock), keyboard status, Wi-Fi LAN card, watch actions and files/phone relay.
- **Phone Desktop Server:** discovers and streams the desktop to the Kova phone app on private/loopback LAN addresses (UDP discovery port 41742, TCP stream port 41743) with pointer, relative move, scroll, text, window actions and file drop.
- **Media bridge:** publishes now-playing from Windows media sessions to the watch and exposes watch-action controls.
- **Files and relay:** receives watch files into Downloads, sends files/music to the watch, and relays approved phone⇄PC commands/text through the watch.
- **Optional voice transcription:** brings your own provider key (OpenAI, Gemini, DeepSeek, OpenRouter or a custom OpenAI-compatible endpoint), stored locally with Windows DPAPI. Keys are entered only on the PC Voice card.
- **Tray and autostart:** closing the window hides to the tray; right-click for Open, Pair watch, Start with Windows, Open log, Quit. The installer removes duplicate startup shortcuts.
</details>

<details>
<summary><b>📱 Android phone</b></summary>

- **Kova Hub:** Super Device cards, **PC Screen** (mirror + click, right-click, drag, scroll, fullscreen, window controls, type, send file), **Beam to PC**, **Watch** status and pairing, **Send** tab, **Settings**.
- **Local Wi-Fi desktop:** scans for Kova PCs on the same network (or accepts a PC IP), streams the PC screen and sends mouse/keyboard/window commands and files. This is the only reason the app declares `INTERNET`.
- **Watch control:** media transport, volume, ringer mode (Normal / Vibrate / Silent), flashlight, find phone, lock/unlock, routines with recorder/editor, file beam to/from the watch, battery and status.
- **Watch actions:** ring, stop ring, status (with free RAM), mute, open music, clean watch RAM.
- **Permissions onboarding:** notifications/background status, media notification access, accessibility, DND access, unrestricted battery — each with a direct status and fix button.
- **Theme and sound:** Pearl & Ice / Pearl & Gold palette and accent sync, tactile sound cues, rename phone.
</details>

<details>
<summary><b>📺 Android TV / Google TV</b></summary>

- **Absolute Air Mouse** cursor overlay (`MOUSE_ABS` over encrypted local Wi-Fi) with click, drag, scroll and bezel support.
- **D-pad remote**, OK, Back, Home, play/pause, mute, keyboard text input and installed TV app shortcuts.
- **Encrypted pairing:** ECDH P-256 key agreement, 6-digit SAS check and HMAC-SHA256 authenticated frames; only private RFC 1918 addresses are accepted.
- **Always reachable:** foreground keep-alive service and boot receiver; accessibility service injects cursor/nav/text on the TV main thread.
</details>

<details>
<summary><b>🔐 Watch actions from PC and phone</b></summary>

Approve a controller once on the watch under **Settings → Controller access**. Approved controllers can send only the fixed allowlist: ring watch, stop ring, mute/unmute cues, full watch mute, watch status, open a Kova screen, timer, media play/pause/next/previous, send text, clean watch RAM, and install a stored APK after watch consent. Each controller is revocable and rate-limited; unapproved requests wait for your approval.

**Clean watch RAM** kills background processes of user-installed apps (not system apps), clears Kova's temporary cache, runs garbage collection and reports free RAM.
</details>

---

## Tech stack

| Surface | Stack |
| --- | --- |
| **Shared** (`src/shared`) | Kotlin, `org.json`, JUnit, design tokens synced from `src/shared/design/beacon-tokens.json` |
| **Watch** (`src/wearApp`) | Kotlin, Wear Compose Material 2 (`compose-material` 1.7.2), Tiles / ProtoLayout, Play Services Wearable |
| **Phone** (`src/phoneApp`) | Kotlin, Jetpack Compose + Android Views/Material, Gradle |
| **Android TV** (`src/tvApp`) | Kotlin, Compose TV Material, AccessibilityService overlay |
| **Windows PC** (`src/pcApp/OrbitPC`) | C# WPF, .NET 8 (`net8.0-windows10.0.19041.0`), self-contained `win-x64` |
| **Installer** (`src/pcApp/KovaInstaller`) | C# WPF, produces `Kova-Setup-1.0.exe` |
| **Tests** | JUnit (shared 55, phone 47, wear 107 = 209 Android) + xUnit (63 PC) = **272 passing** |
| **Toolchain** | AGP 9.5.3 · Gradle 9.6.0 · Kotlin 2.3.20 · compileSdk/targetSdk 37 · minSdk phone/TV 26, wear 30 |

### Source map

```text
.
├── README.md                  # This file
├── AI_GUIDE.md                # Guide for AI coding assistants
├── AGENTS.md                  # Engineering rules and build/test gates
├── GEMINI.md                  # Pointer to AGENTS.md for Gemini CLI
├── CONTRIBUTING.md            # How to contribute
├── SECURITY.md                # How to report a vulnerability
├── LICENSE                    # MIT
├── .agents/skills/            # Project and Android skill guides
├── .github/                   # Issue/PR templates and social preview
├── binaries/                  # Release APKs (watch, phone, tv); Windows exes are release assets
├── docs/                      # Architecture, usage, pairing, tests, troubleshooting
│   └── images/                # README visuals and real device screenshots
└── src/                       # Gradle root + PC .NET solution
    ├── shared/                # Protocol, crypto, theme tokens, sound, watch-action rules
    ├── wearApp/               # Wear OS app
    ├── phoneApp/              # Android phone app
    ├── tvApp/                 # Android TV app
    ├── pcApp/                 # Windows PC app, KovaInstaller, OrbitPC.Tests
    └── connect-*.ps1          # Optional wireless ADB helpers
```

### Build from source

Prerequisites: JDK 17+ (Android Studio's `jbr` works), Android SDK with `compileSdk 37` (set `ANDROID_HOME` or create `src/local.properties` with `sdk.dir=...`), and the [.NET 8 SDK](https://dotnet.microsoft.com/download/dotnet/8.0).

```powershell
cd src

# Android unit tests
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :shared:testDebugUnitTest :phoneApp:testDebugUnitTest :wearApp:testDebugUnitTest --console=plain --no-daemon

# Android release APKs
.\gradlew.bat :phoneApp:assembleRelease :wearApp:assembleRelease :tvApp:assembleRelease --console=plain --no-daemon

# Windows tests and build
& 'C:\Program Files\dotnet\dotnet.exe' test .\pcApp\OrbitPC.Tests\OrbitPC.Tests.csproj --nologo
powershell -ExecutionPolicy Bypass -File .\pcApp\build-pc.ps1
```

Release builds are written to `src/phoneApp/build/outputs/apk/release/phoneApp-release.apk`, `src/wearApp/...`, `src/tvApp/...`, `src/pcApp/dist/Kova.exe` and `src/pcApp/dist-installer/Kova-Setup-1.0.exe`. Set `ORBIT_KEYSTORE_PATH`, `ORBIT_KEYSTORE_PASSWORD`, `ORBIT_KEY_ALIAS` and `ORBIT_KEY_PASSWORD` to sign Android release builds with your own keystore; without them Gradle uses the debug certificate for sideloading. Never commit a keystore or its passwords.

Unit tests passing is not hardware proof. See [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md) for what is verified and what still needs a real-device run.

---

## Security & privacy

- **No Kova accounts, ads or telemetry.** Kova does not send usage analytics anywhere. The optional PC voice card contacts only the provider you configure with your own key.
- **Phone `INTERNET` is scoped to local Wi-Fi.** The Android phone app declares `INTERNET`, `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE` and `CHANGE_WIFI_MULTICAST_STATE` so **PC Screen** can discover and control a Kova PC on the same private network and beam files over Wi-Fi. It is not used for cloud accounts or tracking. The PC desktop server accepts only private or loopback addresses.
- **Wear Data Layer note:** the watch–phone link uses Google's Wear OS Data Layer, which may relay through Google's cloud when devices are apart. Set the watch to **Settings → Internet commands → Local only** to refuse away-from-phone sends.
- **Explicit pairing.** Watch-side **Approve** is the authorisation; the 6-digit code is a visual check. One PC and one phone; three bad tokens clear pairing. TV pairing uses ECDH P-256, a 6-digit SAS and HMAC-SHA256 frames.
- **Private network only.** TV/Wi-Fi traffic uses RFC 1918 address checks and `usesCleartextTraffic="false"`; LAN traffic is encrypted with the paired key.
- **One-way control.** No PC or phone message can act on the watch outside the fixed, approved watch-action allowlist.
- **Unlock rules.** The phone app never bypasses a secure PIN, pattern, password or biometric lock; unlock/dismiss only works on swipe-only keyguards or when already unlocked.
- **Secrets stay local.** API keys are entered only on the PC Voice card and protected with Windows DPAPI. Never commit keys, pairing tokens or logs.

Found a security problem? Report it privately — see [`SECURITY.md`](SECURITY.md).

---

## Documentation

| Document | What is inside |
| --- | --- |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | System design, transports, protocols and modules |
| [`docs/HOW_TO_USE.md`](docs/HOW_TO_USE.md) | Day-to-day control guide |
| [`docs/PAIRING_AND_SETUP.md`](docs/PAIRING_AND_SETUP.md) | Pairing, permissions and setup |
| [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md) | Common fixes |
| [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md) | Automated evidence and unverified items |
| [`docs/PROJECT_CONTEXT.md`](docs/PROJECT_CONTEXT.md) | Engineering context and constraints |
| [`docs/SKILLS.md`](docs/SKILLS.md) | Skill inventory |
| [`docs/CHANGELOG.md`](docs/CHANGELOG.md) | Release history |
| [`docs/HANDOFF.md`](docs/HANDOFF.md) | Latest state and changes |

### Quick troubleshooting

| Problem | Try this |
| --- | --- |
| "Bluetooth MTU is too small" | Move the watch within 1 m of the PC, keep the watch screen awake, pair again (MTU ≥ 40 required). |
| Watch connected but PC cursor stops | Wait up to 20 s for heartbeat recovery, or Tray → Quit, toggle Bluetooth, then reopen Kova. |
| Air Mouse feels slow | Install the release watch APK (`binaries/watch/Kova-1.0-watch.apk`), not a debug build. |
| Phone can't see the PC in PC Screen | Check both are on the same Wi-Fi, Kova is open on the PC, Windows Firewall allows it on private networks, and try **Rescan Wi-Fi** or enter the PC IP. |
| Phone not reachable after reboot | Turn on **Start with phone**, allow notifications, and set battery usage to **Unrestricted**. |
| Watch can't find the TV | Check both are on the same Wi-Fi subnet, AP isolation is off, and TV Accessibility is enabled. |
| Duplicate Kova at Windows login | Run `Kova-Setup-1.0.exe` again; it removes duplicate startup shortcuts. |

More in [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md).

---

## Contributing

Ideas, bug reports and pull requests are welcome. Read [`CONTRIBUTING.md`](CONTRIBUTING.md) first. The short version: keep the invariants, add or update unit tests, run the build gates, and mark hardware claims as unverified until tested on a real device.

## License

[MIT](LICENSE) © 2026 notdropkun

<p align="center">
  <sub>Kova — your watch, in control.</sub>
</p>
