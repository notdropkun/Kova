# Test report — Kova v1.0

Date: 2026-12-31. Automated gates for the Kova v1.0 release build. Hardware behavior
remains unverified (see below).

## Automated checks — passed

| Check | Command (from `src/`) | Result |
| --- | --- | --- |
| Shared + phone + wear unit tests | `.\gradlew.bat :shared:testDebugUnitTest :phoneApp:testDebugUnitTest :wearApp:testDebugUnitTest --console=plain --no-daemon` | **BUILD SUCCESSFUL** — shared **55/55**, phone **47/47**, wear **107/107** = **209**, 0 failures/errors/skipped |
| PC unit tests | `& 'C:\Program Files\dotnet\dotnet.exe' test .\pcApp\OrbitPC.Tests\OrbitPC.Tests.csproj --nologo` | **Passed 63, Failed 0, Skipped 0** |
| Android release APKs | `.\gradlew.bat :phoneApp:assembleRelease :wearApp:assembleRelease :tvApp:assembleRelease --console=plain --no-daemon` | **BUILD SUCCESSFUL in 11m37s** |
| Windows PC + installer build | `powershell -ExecutionPolicy Bypass -File .\pcApp\build-pc.ps1` | **Succeeded** (`Kova.exe`, `Kova-Setup-1.0.exe`) |
| APK signature verification | `apksigner verify` on all three release APKs | Valid; signed with the debug certificate (sideload build; no keystore env vars set) |
| APK manifest checks | `aapt2 dump badging` / `aapt2 dump permissions` | All three: `com.pieceofsheit.watchremote`, versionCode `1`, versionName `1.0`; phone declares `INTERNET` + local Wi-Fi permissions; TV/Wear have `INTERNET` |

## Release artifacts

| Artifact | Bytes | SHA-256 |
| --- | --- | --- |
| `Kova-1.0-phone.apk` | 2,616,849 | `A5B1F88DE4FD03220B06D858BD2ADA893552822F57DCDB0640C5C6C043524FE9` |
| `Kova-1.0-tv.apk` | 950,212 | `83A78CE4E8C8A93B553D6622E1F437DD94048AF719592A69C30FE7609C6B1149` |
| `Kova-1.0-watch.apk` | 3,451,485 | `79883B37BDADD01BB6AE0457689537434F49025C0409514611B3CA30065E7C71` |
| `Kova-Setup-1.0.exe` | 234,524,145 | `50755B0361B1CF177536019C5A612A9D29A3A27DECA35F2F5C61D71CBCCF6A58` |

Windows `Kova.exe` (built, not attached as a release asset): 187,880,845 B, SHA-256
`416C258165D61CD2850A1CC09BD3ADFC708592047923F14A8798DFB61EA7CA56`; version metadata
FileVersion `1.0.0.0`, ProductName `Kova`, CompanyName `notdropkun`.

Android package confirmation: all three APKs have package `com.pieceofsheit.watchremote`,
`versionCode 1`, `versionName 1.0`; labels `Kova` (phone, watch) and `Kova TV` (TV).

## Visual verification
- Real screenshots captured for README: phone emulator (Kova Hub, Super Device), Wear
  emulator (Kova four-wedge hub, 454×454), Android TV emulator (sanitized status line, no
  local IP), and the real `Kova.exe` WPF window (machine name replaced with `Kova PC`).
- Generated banner, icon strip and device lineup were inspected for layout and personal
  information; no local paths, usernames, machine names or IP addresses remain.
- Emulator captures prove rendering, not sensor/BLE/accessibility behavior on hardware.

## Not verified (requires real hardware)
- BLE pairing, reconnects, heartbeats, MTU and voice streaming on a watch + Windows PC.
- Air-mouse pointing, calibration, bezel clicks, two-finger drag and battery drain.
- Phone PC Screen discovery/mirror/control, pointer/keyboard/window actions and file beam
  on real Windows + phone Wi-Fi networks.
- Wear Data Layer pairing/relays, tiles, accessibility routines and notification access.
- TV accessibility overlay, absolute cursor, app shortcuts and encrypted pairing.
- OEM autostart/battery behavior.

A passing compile or unit test is not hardware verification.
