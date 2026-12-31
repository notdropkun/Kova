# Kova — source reference

**Your watch, in control.**

Kova turns a Wear OS watch into a local controller for a Windows PC, an Android phone
and an Android TV. Visible branding is **Kova**; internal identifiers and the Android
package ID `com.pieceofsheit.watchremote` are preserved.

Direction is one-way by default: watch → PC/phone/TV. Targets reply only with pairing,
status, battery, app lists, text-entry results and acknowledgements. The exception is the
fixed, watch-approved, revocable, rate-limited watch-action allowlist. The phone's local
Wi-Fi **PC Screen** is a separate phone→PC feature (mirror/control/file send) on the same
private network.

## Modules

| Module | Installed on | Purpose |
| --- | --- | --- |
| `wearApp` | Wear OS 3+ watch | Adaptive hub, PC/Phone/TV screens, Air Mouse, files/music, tiles, watch actions |
| `phoneApp` | Android 8+ phone | Kova Hub, Super Device, PC Screen mirror/control over Wi-Fi, watch commands, routines, beam, watch actions |
| `tvApp` | Android TV / Google TV | Pairing/remote UI, encrypted LAN server, accessibility cursor/keyboard input |
| `pcApp/OrbitPC` | Windows 10/11 | BLE GATT client, encrypted LAN server, PhoneDesktopServer, Control Center UI, tray, voice |
| `pcApp/KovaInstaller` | Windows 10/11 | `Kova-Setup-1.0.exe` installer |
| `shared` | — | Protocol, crypto, tokens, sound cues, watch-action rules |

All three Android apps use `applicationId com.pieceofsheit.watchremote` (the Wear OS
data layer requires the watch and phone to match). Do not change it.

## Build

Requires JDK 17+ (Android Studio's JBR works), Android SDK with compile/target SDK 37
(create `src/local.properties` with `sdk.dir=...` or set `ANDROID_HOME`), and the .NET 8
SDK on a Windows build machine.

```powershell
cd src

# Android unit tests
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :shared:testDebugUnitTest :phoneApp:testDebugUnitTest :wearApp:testDebugUnitTest --console=plain --no-daemon

# Release APKs (release build required for devices)
.\gradlew.bat :phoneApp:assembleRelease :wearApp:assembleRelease :tvApp:assembleRelease --console=plain --no-daemon

# Windows tests, Kova.exe and Kova-Setup-1.0.exe
& 'C:\Program Files\dotnet\dotnet.exe' test .\pcApp\OrbitPC.Tests\OrbitPC.Tests.csproj --nologo
powershell -ExecutionPolicy Bypass -File .\pcApp\build-pc.ps1
```

Release APKs are written to `phoneApp/build/outputs/apk/release/phoneApp-release.apk`,
`wearApp/.../wearApp-release.apk` and `tvApp/.../tvApp-release.apk`. Copy them into
`../binaries/{phone,tv,watch}/` under the Kova release names. Without
`ORBIT_KEYSTORE_PATH`, `ORBIT_KEYSTORE_PASSWORD`, `ORBIT_KEY_ALIAS` and
`ORBIT_KEY_PASSWORD`, release APKs are signed with the debug certificate for sideloading.
Never commit a keystore or its passwords.

`connect-watch.ps1`, `connect-phone.ps1`, `connect-tv.ps1` and `connect-both.ps1` are
optional wireless-ADB helpers for building and installing during development; pass
`-SkipBuild` to reuse existing APKs.

## Pairing

### Watch ↔ PC (Bluetooth LE)
1. Watch: **Kova → Windows → Pair PC** (6-digit code appears).
2. PC: tray **Pair watch** or the Control Center pairing card → select the watch → **Pair selected watch**.
3. Confirm the code matches and tap **Approve** on the watch.

Pairing requires MTU ≥ 40; keep the devices close and the watch screen awake. Once paired,
reconnects are automatic without a code. Three wrong tokens clear the pairing. Forget
from the watch or PC to reset both sides.

### Watch ↔ PC over Wi-Fi (optional)
Used for typing, files/music, watch actions and phone relay (`ORBITPC1`, encrypted LAN).
Ensure both are on the same private Wi-Fi network. Approve the PC on the watch under
**Settings → Controller access** for watch actions.

### Watch ↔ Phone (Wear OS Data Layer)
Pair the watch and phone in Galaxy Wearable / Wear OS first. Open Kova on the phone,
complete the permissions onboarding, turn on **Start with phone**, then on the watch
open **Phone → Pair Phone**. Nearby commands travel directly; when apart, the Wear Data
Layer may relay through Google unless the watch is set to **Settings → Internet commands
→ Local only**.

### Phone ↔ PC PC Screen (local Wi-Fi)
Keep Kova open on the PC and on the same private Wi-Fi network. On the phone open
**PC Screen** (or drag the discovered PC into **This Phone** on the Hub) and connect, or
enter the PC's Wi-Fi IP. Windows Firewall must allow Kova on private networks. The PC
server accepts only private/loopback addresses. The phone's `INTERNET` permission exists
for this local feature and local file beam only; Kova has no accounts, ads or telemetry.

### Watch ↔ TV (Wi-Fi LAN)
Install `Kova-1.0-tv.apk`, open Kova TV, enable **Accessibility → Kova**, keep watch and
TV on the same Wi-Fi subnet, tap **Pair New Device** on the TV, then approve the matching
6-digit code on the watch. TV pairing uses ECDH P-256 + 6-digit SAS + HMAC-SHA256 frames.

## Phone permissions
Open the Kova permissions onboarding and grant what you need:
1. **Notifications & Background Status** — foreground service status.
2. **Camera** — flashlight control.
3. **Media Notification Access** — now-playing and media controls.
4. **Accessibility Control** — routine recording/replay and swipe-only lock/unlock.
5. **Do Not Disturb Access** — silent ringer and DND routine steps.
6. **Unrestricted Battery** — reliable reachability after reboot.

Also allow `INTERNET`, Wi-Fi state and multicast permissions at install time for PC
Screen discovery and local file beam; Android grants these automatically for a normal
sideloaded APK.

## Watch features
- **Hub:** two wedges (PC upper-left, Phone lower-right) + centre Settings when no TV;
  four wedges (PC top, Android right, TV bottom, Settings left) when a TV is paired/found.
- **Windows:** media, close all (skips Shell/Explorer and Kova), minimize all, lock PC,
  app launch picker, sensitivity, reconnect/forget, files/music.
- **Air Mouse:** absolute/relative wrist pointing per device, 3-slot calibration per PC/TV,
  single-tap left click, two-finger tap right click, two-finger hold drag, bezel left/right
  clicks, Center snap, Slow/Normal/Fast range. Dwell and wrist-twist clicks are removed.
- **Android:** media, volume, ringer, flashlight, find phone, lock/unlock, minimize/close
  apps, app launcher, routines, refresh.
- **TV:** D-pad, OK, Back, Home, play/pause, mute, bezel scroll, keyboard, app shortcuts.
- **Tiles:** Kova Shortcuts and Kova Quick.
- **Watch actions:** ring, stop ring, text, timer, open screen, mute cues, full watch mute,
  media control, status with free RAM, install stored APK after consent, clean watch RAM.
- **Themes/sounds:** Pearl & Ice / Pearl & Gold, accent sync and synthesized sound cues.

## Recording routines & templates
Recording uses Android's AccessibilityService. Enable **Accessibility → Kova**, start a
recording from the phone or watch, perform taps/long-presses/typing/scrolls, then stop
and save. Recordings store semantic nodes (not raw coordinates) and replay by finding the
element again. Apps without accessibility nodes (games/canvas) cannot be recorded
reliably. A secure PIN/pattern/password/biometric lock is never bypassed; only a
swipe-only lock can be dismissed.

Templates: **SOS** (volume up, ringer normal, ring, flashlight), **Hide** (mute, DND, dim,
flashlight off, pause playback), **Can't Find My Phone** (volume up, ringer normal, ring).
Templates stop at the first failed step.

## Script format
One command per line; blank lines and `#` comments are ignored.

```
volume 40
dnd on
ringer vibrate
flashlight off
media play
delay 1500
vibrate 300
```

| Command | Values |
| --- | --- |
| `volume` | `0`–`100`, `up`, `down`, `mute`, `unmute`, `toggle` |
| `ringer` | `normal`, `vibrate`, `silent` |
| `dnd` | `on`, `off` |
| `flashlight` / `torch` | `on`, `off`, `toggle` |
| `media` | `play`, `pause`, `playpause`, `next`, `prev`, `stop`, `ff`, `rw` |
| `findphone` / `find` | `start`, `stop` |
| `vibrate` | duration in ms (default 500) |
| `delay` / `wait` | duration in ms (default 1000) |
| `brightness` | `0`–`100` |
| `openapp` / `app` | package name, e.g. `com.spotify.music` |
| `openurl` / `url` | `http://` or `https://` link |

## Troubleshooting
- **MTU too small:** move watch and PC closer, keep the watch awake, retry (requires MTU ≥ 40).
- **PC not found on Bluetooth:** ensure Bluetooth is on both sides, Kova is running in the
  PC tray, and the watch has Bluetooth permission with its Windows screen open.
- **"Phone not reachable":** confirm both apps are installed and paired in Wear OS, open
  the phone app, tap Refresh on the watch, allow notifications and set battery to Unrestricted.
- **PC Screen blank:** same private Wi-Fi, Kova open on PC, firewall allowed, try Rescan or
  enter the PC IP.
- **Media buttons do nothing:** grant notification access on the phone and start playback.
- **Flashlight fails:** grant camera permission and close the camera app.
- **Routines missing on watch:** save, keep the phone app open briefly, tap Refresh.
- **Secure lock:** unlock shows "Unlock on phone"; Kova never stores or bypasses a PIN,
  pattern, password or biometric.
- **Tray/logs:** PC logs live at `%LOCALAPPDATA%\Kova\kova.log`; config and pairing state
  live in `%LOCALAPPDATA%\Kova\`. Watch PC token stays in watch private storage.
