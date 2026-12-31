# HANDOFF — Kova

Last updated: 2026-12-31 (Kova v1.0 release).

## Current state
- **Branding:** visible product is **Kova** (Pearl & Ice dark / Pearl & Gold light);
  package ID `com.pieceofsheit.watchremote` and internal identifiers preserved. GitHub
  repository is `notdropkun/Kova` (renamed from `Orbit`).
- **Android unit tests:** `:shared:testDebugUnitTest :phoneApp:testDebugUnitTest :wearApp:testDebugUnitTest --console=plain --no-daemon` → **BUILD SUCCESSFUL**; shared **55/55**, phone **47/47**, wear **107/107** = **209** tests, 0 failures/skipped.
- **PC unit tests:** `dotnet test .\pcApp\OrbitPC.Tests\OrbitPC.Tests.csproj --nologo` → **63 passed**, 0 failed, 0 skipped.
- **Release APK build:** `:phoneApp:assembleRelease :wearApp:assembleRelease :tvApp:assembleRelease --console=plain --no-daemon` → **BUILD SUCCESSFUL in 11m37s**.
- **PC build:** `powershell -ExecutionPolicy Bypass -File .\pcApp\build-pc.ps1` succeeded → `src/pcApp/dist/Kova.exe` (187,880,845 B, SHA-256 `416C258165D61CD2850A1CC09BD3ADFC708592047923F14A8798DFB61EA7CA56`) and `src/pcApp/dist-installer/Kova-Setup-1.0.exe` (234,524,145 B, SHA-256 `50755B0361B1CF177536019C5A612A9D29A3A27DECA35F2F5C61D71CBCCF6A58`). Windows app FileVersion `1.0.0.0`, ProductName `Kova`, CompanyName `notdropkun`.
- **Release APK artifacts (copied to `binaries/` under Kova names):**
  - `binaries/phone/Kova-1.0-phone.apk` — 2,616,849 B, SHA-256 `A5B1F88DE4FD03220B06D858BD2ADA893552822F57DCDB0640C5C6C043524FE9`
  - `binaries/tv/Kova-1.0-tv.apk` — 950,212 B, SHA-256 `83A78CE4E8C8A93B553D6622E1F437DD94048AF719592A69C30FE7609C6B1149`
  - `binaries/watch/Kova-1.0-watch.apk` — 3,451,485 B, SHA-256 `79883B37BDADD01BB6AE0457689537434F49025C0409514611B3CA30065E7C71`
  - All three: package `com.pieceofsheit.watchremote`, versionCode `1`, versionName `1.0`; labels `Kova` (phone/watch) and `Kova TV` (TV); release builds signed with the debug certificate for sideloading (no `ORBIT_KEYSTORE_*` variables set).
- **Phone permissions verified from APK:** includes `INTERNET`, `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, camera, vibrate, wake lock, notification policy, boot, foreground service, notifications, battery optimization, `WRITE_SETTINGS`. `INTERNET` is for local Wi-Fi PC Screen mirror/control and local file beam only.
- **README visuals:** `docs/images/kova-banner.png`, `kova-device-lineup.png` (real Windows/phone/watch/TV screens), `kova-icon-strip.png`, plus real screenshots `kova-phone.png`, `kova-watch.png`, `kova-tv.png` (local IP sanitized), `kova-windows.png` (real `Kova.exe`, machine name replaced with `Kova PC`). Root `banner.png` mirrors the banner; `.github/social-preview.png` is a 1280×640 crop of the lineup.
- **Removed:** obsolete Orbit/Beacon binaries (`Orbit-*`, `Beacon-*`), old Orbit icons/mockups, `OrbitInstaller`, `Install-All.ps1`, old release workflow with missing Orbit signing secrets, personal paths and author names from public docs.

## Release
- Tag: `v1.0` (existing `v1.0.0` is untouched).
- GitHub release: `Kova v1.0` on `notdropkun/Kova` with assets:
  `Kova-1.0-phone.apk`, `Kova-1.0-tv.apk`, `Kova-1.0-watch.apk`, `Kova-Setup-1.0.exe`.
- Release notes include byte size and SHA-256 for every asset. README download table links
  to the four assets.

## Still unverified (real hardware needed)
- BLE pairing/reconnects/heartbeat/MTU and voice on real watch + PC.
- Air-mouse sensor feel, calibration, bezel clicks, two-finger drag, battery drain.
- Phone PC Screen discovery/mirror/control across real Windows + phone networks, file beam.
- Wear Data Layer pairing/relays on real watch + phone, tiles, accessibility routines.
- TV accessibility overlay, absolute cursor, app shortcuts, encrypted pairing.
- OEM battery/autostart behavior. Unit tests and emulator captures do not prove hardware.
