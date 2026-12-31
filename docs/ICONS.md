# Kova Icons & Visual Assets

Kova's visible identity is the Pearl & Ice (dark) / Pearl & Gold (light) palette, the
Kova wordmark and launcher icon, and a consistent set of device screens.

## README visuals (`docs/images/`)

| Asset | Used for |
| --- | --- |
| [`kova-banner.png`](images/kova-banner.png) | README hero banner (1600×600) |
| [`kova-device-lineup.png`](images/kova-device-lineup.png) | Windows, phone, watch and TV real screens (3000×1560) |
| [`kova-icon-strip.png`](images/kova-icon-strip.png) | Icon tiles, wordmark and palette chips (2000×440) |
| [`kova-phone.png`](images/kova-phone.png) | Real phone app screenshot (Kova Hub with Super Device) |
| [`kova-watch.png`](images/kova-watch.png) | Real Wear OS emulator screenshot (Kova hub) |
| [`kova-tv.png`](images/kova-tv.png) | Real Android TV emulator screenshot (sanitized) |
| [`kova-windows.png`](images/kova-windows.png) | Real `Kova.exe` WPF Control Center window |

The repository root `banner.png` mirrors `docs/images/kova-banner.png`, and
`.github/social-preview.png` is a 1280×640 social preview derived from the device lineup.

## App icons and banners (source)

| Asset | Source |
| --- | --- |
| Wear OS launcher icon | `src/wearApp/src/main/res/drawable/ic_launcher.xml` + `ic_launcher_background.xml` / `ic_launcher_foreground.xml` |
| Phone launcher icon | `src/phoneApp/src/main/res/drawable/ic_launcher.xml` + background/foreground XML |
| Android TV icon & banner | `src/tvApp/src/main/res/drawable/tv_icon.xml`, `src/tvApp/src/main/res/drawable-xhdpi/tv_banner.png` |
| Windows icon | `src/pcApp/OrbitPC/Assets/kova.ico`, `src/pcApp/KovaInstaller/Assets/kova.ico` |
| Palette & wordmark tokens | `src/shared/design/beacon-tokens.json` (generates `BeaconTokens.kt` and `BeaconTokens.g.cs`) |

Watch in-app glyphs are drawn procedurally on Compose `Canvas` inside
`src/wearApp/src/main/java/com/pieceofsheit/watchremote/wear/OrbitTheme.kt` (`OrbitGlyph`).

## Replacing icons

1. Update the vector/bitmap files in the module `res/drawable` folders and/or `kova.ico`.
2. Keep `APP_NAME` / `AppName` in the generated tokens set to `Kova`.
3. Rebuild all releases:
   `.\gradlew.bat :wearApp:assembleRelease :phoneApp:assembleRelease :tvApp:assembleRelease --console=plain --no-daemon`
   and `powershell -ExecutionPolicy Bypass -File .\pcApp\build-pc.ps1`.
4. Regenerate README visuals if the identity changes, and re-capture screenshots.
