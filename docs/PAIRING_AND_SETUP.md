# Pairing & Setup Guide (PC, Watch, Phone, and TV)

Follow these steps after installing the Android apps from `binaries/` and installing the
Windows app with `Kova-Setup-1.0.exe` (from the GitHub Release or built with
`src/pcApp/build-pc.ps1`).

---

## 1. Windows PC setup & watch pairing (Bluetooth LE)

1. Run **`Kova-Setup-1.0.exe`** on Windows 10/11 (or launch `Kova.exe`).
2. Make sure Windows **Bluetooth** is turned on.
3. On your Wear OS watch, open **Kova**, grant Bluetooth permissions when prompted, and tap **Windows**.
4. Tap **Pair PC** on the watch — a **6-digit pairing code** appears.
5. On Windows, open the **Kova** window (Start Menu, Desktop or tray icon) and click **Pair watch** (or right-click the tray icon → **Pair watch**).
6. Select your watch from the scan list and click **Pair selected watch**.
7. Confirm that both screens show the same 6-digit code, then tap **Approve** on the watch.

> **Tip:** keep the watch close to the PC during initial pairing (`MTU >= 40` required).
> Once paired, future launches reconnect automatically while the watch app is open.

### Optional: PC over Wi-Fi (files, typing, watch actions, phone relay)
1. Put the PC, watch and phone on the same private Wi-Fi network.
2. Keep Kova running on the PC. For approval-based phone watch actions, approve the PC on the watch under **Settings → Controller access**.
3. The watch connects to the PC LAN service (`ORBITPC1`, encrypted) for typing when available, files/music and watch actions.

---

## 2. Android phone setup & watch pairing (Wear OS Data Layer)

1. Install **`binaries\phone\Kova-1.0-phone.apk`** on your Android phone (already paired with your watch in the Wear OS / Galaxy Wearable app).
2. Open **Kova** on the phone and finish the permissions onboarding:
   - **Notifications & Background Status** — keeps the link active and shows service status.
   - **Camera** — flashlight toggle.
   - **Media Notification Access** — now-playing and media controls.
   - **Accessibility Control** — routine recording/replay and swipe-only lock/unlock.
   - **Do Not Disturb Access** — silent ringer and DND routine steps.
   - **Unrestricted Battery** — lets the watch reach the phone reliably after reboot.
3. Turn on **Start with phone** in the phone Settings.
4. On the watch, open **Kova → Phone** and tap **Pair Phone** (or let it auto-detect the connected Wear OS node).
5. **PC Screen over Wi-Fi (optional):** open **PC Screen** on the phone (or drag the discovered PC into **This Phone** on the Hub). Both devices must be on the same private Wi-Fi network and Kova must be running on the PC. You can also type the PC's Wi-Fi IP manually.

> The phone app declares `INTERNET` for local Wi-Fi PC Screen mirroring/control and local file beam only. It has no accounts, ads or telemetry. The Wear Data Layer may relay messages through Google's cloud when the watch and phone are apart; set the watch to **Settings → Internet commands → Local only** to refuse away sends.

---

## 3. Android TV / Google TV setup & watch pairing (Wi-Fi LAN)

1. Install **`binaries\tv\Kova-1.0-tv.apk`** on the TV using `adb` (or a file manager).
2. Open **Kova TV** on the TV.
3. Enable **Accessibility → Kova** in TV Settings so Kova can draw the spatial cursor and perform clicks/scrolls/key events. Allow "Display over other apps" if prompted.
4. Make sure the **watch** and **TV** are on the **same local Wi-Fi network** (router AP isolation disabled).
5. On the TV app, select **Pair New Device** — a 6-digit code appears and the TV broadcasts an encrypted LAN beacon.
6. On the watch **Hub**, tap the **Discovered TV** prompt (or go to **Settings → Android TV**), confirm the 6-digit code matches the TV, and tap **Approve**.

---

## 4. Installing APKs manually with ADB

```powershell
# List connected USB or Wi-Fi ADB devices
adb devices -l

# Connect wirelessly (if USB isn't attached)
adb connect <DEVICE_IP>:<PORT>

# Install matching release APKs
adb -s <WATCH_SERIAL> install -r .\binaries\watch\Kova-1.0-watch.apk
adb -s <PHONE_SERIAL> install -r .\binaries\phone\Kova-1.0-phone.apk
adb -s <TV_SERIAL>    install -r .\binaries\tv\Kova-1.0-tv.apk
```

The helper scripts in `src/` (`connect-watch.ps1`, `connect-phone.ps1`, `connect-tv.ps1`, `connect-both.ps1`, `install-watch-phone.ps1`) can also build and install over wireless ADB; pass `-SkipBuild` to reuse built APKs.
