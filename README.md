<p align="center">
  <img src="docs/images/kova-hero.png" alt="Kova - one watch, every screen" width="100%">
</p>

Kova turns a Wear OS 3+ watch into a remote for a Windows PC, an Android phone and an Android TV, over Bluetooth LE or your own Wi-Fi. No account, no cloud, no telemetry.

## What it does

- **Watch to PC.** Air mouse, clicks, typing, media keys, window controls. Over Wi-Fi it also sends files and text.
- **Watch to phone.** Media, volume, ringer, flashlight, routines, file transfer.
- **Watch to TV.** Absolute air mouse, D-pad, keyboard, installed app shortcuts.
- **Phone to PC.** Mirrors the Windows desktop and sends clicks, typing and files back.

The watch sends; the other devices only answer. The exception is a fixed action list you approve on the watch under **Settings > Controller access**.

The phone app declares `INTERNET` only to find and mirror a PC on your own network. Watch-to-phone commands use Google's Wear Data Layer, which can relay through Google when the two are apart; **Settings > Internet commands > Local only** turns that off.

## Install

Windows 10 build 19041+ or Windows 11, Android 8+ on the phone and TV, Wear OS 3+ on the watch.

1. Run `Kova-Setup-1.0.exe` from the [v1.0 release](https://github.com/notdropkun/Kova/releases/tag/v1.0). It adds Start Menu and Desktop shortcuts. `--silent` installs without prompts, `--uninstall` removes it.
2. Sideload the three APKs from the same release, or from `binaries/`:

```powershell
adb -s <WATCH_SERIAL> install -r .\binaries\watch\Kova-1.0-watch.apk
adb -s <PHONE_SERIAL> install -r .\binaries\phone\Kova-1.0-phone.apk
adb -s <TV_SERIAL>    install -r .\binaries\tv\Kova-1.0-tv.apk
```

3. Open the device you want on the watch, start pairing, confirm the same 6-digit code on both sides. The phone pairs through the Wear OS companion app first. The TV needs its accessibility service on.

The APKs are debug-signed, so Android will warn about an unknown source. They are not on the Play Store.

## Screenshots

| Windows PC | Android phone |
| :---: | :---: |
| ![Kova on Windows](docs/images/kova-windows.png) | ![Kova on Android phone](docs/images/kova-phone.png) |
| Control Center | Kova Hub |

| Wear OS watch | Android TV |
| :---: | :---: |
| ![Kova on Wear OS](docs/images/kova-watch.png) | ![Kova on Android TV](docs/images/kova-tv.png) |
| Round hub | Pairing and remote server |

Captured on real builds, with local addresses and machine names edited out.

## Build

JDK 17 and Android SDK 37 for the apps, .NET 8 for the PC side.

```powershell
cd src
.\gradlew.bat :phoneApp:assembleRelease :wearApp:assembleRelease :tvApp:assembleRelease
powershell -ExecutionPolicy Bypass -File .\pcApp\build-pc.ps1
```

Tests: `.\gradlew.bat :shared:testDebugUnitTest :phoneApp:testDebugUnitTest :wearApp:testDebugUnitTest` and `dotnet test .\pcApp\OrbitPC.Tests\OrbitPC.Tests.csproj` (209 Android, 63 PC). Without the `ORBIT_KEYSTORE_*` variables set, the release APKs come out debug-signed.

The Windows project folder is still `OrbitPC` and the package ID is still `com.pieceofsheit.watchremote`. Both predate the rename; the package ID stays so existing installs keep working.

## Docs

[Pairing and setup](docs/PAIRING_AND_SETUP.md) · [How to use](docs/HOW_TO_USE.md) · [Troubleshooting](docs/TROUBLESHOOTING.md) · [Architecture](docs/ARCHITECTURE.md) · [Test report](docs/TEST_REPORT.md)

## Status

v1.0, first public release. Unit tests pass. Pairing, air mouse, screen mirroring and the TV overlay have not been verified on real devices yet; [the test report](docs/TEST_REPORT.md) lists what is checked and what is not.

## License

MIT. See [LICENSE](LICENSE).
