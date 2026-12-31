---
name: orbit-device-testing
description: Hardware and device test procedures for Kova (Galaxy Watch / Wear OS, Android phone, Windows PC BLE/LAN, Android TV). Use when installing APKs, pairing over wireless ADB, validating BLE/data-layer/LAN links, running the manual checklist, or reporting which features remain unverified.
---

# Kova device testing

Compilation and JVM/xUnit tests never prove BLE, sensor, accessibility, tile, LAN or
OEM behavior. Treat every item below as unverified until it is run on real hardware,
and record the result honestly.

## Environment
- SDK: point `ANDROID_HOME` at your Android SDK or create `src/local.properties` with
  `sdk.dir=...` (for example `%LOCALAPPDATA%\Android\Sdk`).
- ADB: `.../platform-tools/adb.exe`; Android CLI `android` 1.1.x.
- Devices pair over **wireless/USB ADB** for install; watch↔PC pairs over **BLE** and
  encrypted LAN in-app; phone↔PC PC Screen uses local Wi-Fi.
- Requires: Wear OS 3+ watch, Android 8+ phone, Windows 10 19041+ with a BLE adapter,
  and the .NET 8 SDK only on the build machine.

## Install
From `src/`:
```powershell
powershell -ExecutionPolicy Bypass -File .\connect-both.ps1
# reruns reuse connected devices; for scripted/non-interactive runs:
#   .\connect-both.ps1 -Phone <ip:port> -Watch <ip:port>
#   .\connect-both.ps1 -SkipBuild            (reinstall existing APKs)
# or one device at a time
powershell -ExecutionPolicy Bypass -File .\connect-phone.ps1
powershell -ExecutionPolicy Bypass -File .\connect-watch.ps1
```
Use the **release** APKs (`binaries/watch/Kova-1.0-watch.apk`,
`binaries/phone/Kova-1.0-phone.apk`, `binaries/tv/Kova-1.0-tv.apk`). Debug Compose is
too janky on the watch. PC: `.\pcApp\build-pc.ps1` then run `.\pcApp\dist\Kova.exe`
(or `--tray`).

Before trusting a clean run, check:
```powershell
adb devices -l
adb mdns services
```

## BLE spike (do this before deep BLE work)
Prove GATT discovery → connect → notify between the watch and this PC; measure
notification rate and cursor feel; confirm the watch advertises with the Windows
screen open. Pairing needs MTU ≥ 40. If the mouse is unusable, stop and revisit the
design instead of layering fixes.

## Manual checklist
- Adaptive hub: two wedges + centre Settings with no TV; four wedges with TV; pair/later
  and confirm code; tap near wedge edges and the round safe area.
- Pair with watch Approve and with Cancel; code matches both screens.
- Reconnect without code; Forget from watch and from PC; wrong-token rejection after
  three attempts; 60 s pairing timeout.
- Phone-only and PC-only operation; disconnect states on hub and device screens;
  lifecycle stop does not falsely show device loss.
- Every Windows command (media, close all, minimize all, lock) and phone command
  (media, close/minimize apps, lock/unlock, volume, ringer, flashlight, find, record,
  routines, refresh, watch actions).
- Phone **PC Screen**: discover PC on the same Wi-Fi, mirror frames, click/right-click/
  drag/scroll, text input, window controls (minimize/maximize/close/lock/minimize all/
  fullscreen/alt-tab/play-pause/mute/volume), file send to Downloads; reject non-private
  networks. Also verify discovery fails cleanly on AP-isolated/guest Wi-Fi.
- USB-less reboot: phone app answers after reboot with battery optimization unrestricted
  and Start with phone enabled.
- Autostart, tray-only boot, single-instance guard, log location (`%LOCALAPPDATA%\Kova\kova.log`).
- Air mouse: bezel left/right clicks (`RotaryClicks.clickRightForSteps`), two-finger hold
  drag and release, full setup + quick tune + recenter, sensitivity range, stationary
  drift, cursor clamp; watch battery drain over 10 minutes of use.
- Voice: consent, provider/model/key, Test connection (silent WAV), English/Hindi/mixed
  speech, no-field clipboard copy, password refusal, 60 s cap, restart persistence,
  unsupported Claude/Anthropic entry. Confirm no audio file is written.
- Tiles: Kova Shortcuts and Kova Quick add/remove, phone immediate actions, Windows quick
  command + air-mouse deep links, not-connected fallback.
- Permissions: camera, notification access, DND access, modify system settings,
  accessibility, notifications, battery unrestricted. Confirm secure lock is never
  bypassed (Unlock says "Unlock on phone").
- Wear data layer: Internet on vs Local only behavior when phone is away; no cloud
  account is created by Kova.

## Reporting
For each run record: date, device models/OS, build hashes or APK timestamps, command
used, observed result, and pass/fail. Keep gaps explicit in `TEST_REPORT.md`. Never
mark a hardware item verified because the build passed.
