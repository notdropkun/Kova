# Troubleshooting

## Windows PC & Bluetooth LE
- **"Bluetooth MTU is too small. Move the watch and PC closer and retry."**
  Windows BLE negotiated an MTU below `40` bytes during pairing. Move the watch within 1 meter of the PC Bluetooth antenna, keep the watch screen awake, and click **Pair watch** again.
- **Watch shows Connected, PC won't move cursor after PC sleep**
  `BleClient` automatically reconnects after missing heartbeats. If the Windows BLE driver hangs after hibernation, right-click the **Kova** tray icon → **Quit**, toggle Windows Bluetooth off/on, and reopen Kova.
- **Multiple "Kova is already running" dialogs on boot**
  Ensure you don't have both a shortcut inside `shell:Startup` and the `HKCU\...\Run\Kova` registry entry. `Kova-Setup-1.0.exe` removes duplicate `Startup\Kova.lnk` shortcuts automatically.
- **Phone can't discover the PC in PC Screen**
  Check both are on the same private Wi-Fi network, Kova is open on the PC (not blocked by sleep), and Windows Firewall allows the app on private networks. Try **Rescan Wi-Fi** or enter the PC's Wi-Fi IP manually. Guest Wi-Fi / AP isolation blocks UDP discovery.

## Watch (Wear OS)
- **Watch Air Mouse feels sluggish or laggy**
  Never deploy `wearApp` debug builds (`assembleDebug`) for daily use. Always install the minified **release** APK (`Kova-1.0-watch.apk` / `:wearApp:assembleRelease`).
- **Accidental clicks when putting wrist down**
  Kova pauses `AirMouse` sensors on `ON_PAUSE` / `ON_STOP` and uses a `450 ms` startup grace period. Dwell and wrist-twist clicks are removed permanently; bezel left/right clicks can be used instead.
- **Can't find the PC or Phone on the hub**
  Make sure the respective app is running and the watch screen is awake; check Bluetooth permission on the watch and that the PC is advertising with the Windows screen open.

## Android Phone
- **Watch says "Phone not reachable" after phone reboot**
  Open **Kova** on your phone → enable **Start with phone**, set Android **Battery usage = Unrestricted**, and allow foreground notifications.
- **Media controls don't affect Spotify/YouTube**
  Grant **Notification access** to Kova in Android Settings so it can bind directly to active `MediaSession` controllers.
- **PC Screen is blank or won't connect**
  Confirm the PC is running Kova on the same Wi-Fi, then try **Connect** with the PC IP shown in PC Settings or the Control Center LAN card. Only private/loopback LAN addresses are accepted.
- **Unlock says "Unlock on phone"**
  The phone has a secure PIN/pattern/password/biometric lock. Unlock it on the phone; Kova never bypasses or stores a secure lock.

## Android TV
- **Watch cannot find the TV on Wi-Fi**
  Ensure both watch and TV are on the **same subnet / SSID** (guest Wi-Fi with client/AP isolation blocks UDP beacons and mDNS). Open Kova on the TV once and ensure **Kova Accessibility** is enabled.
- **Air Mouse moves on TV, but taps don't click certain buttons**
  Verify **Accessibility → Kova** is enabled in TV Settings. For full-screen games or DRM overlays that ignore virtual input, use the **D-pad remote** buttons on the TV screen instead.
