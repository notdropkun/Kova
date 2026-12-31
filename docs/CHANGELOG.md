# Changelog — Kova

All notable changes to Kova. Test evidence lives in [`TEST_REPORT.md`](TEST_REPORT.md).

## 2026-12-31 — Kova v1.0
- **Kova rebrand:** visible app names, launcher icons, TV banner, PC title/tray/installer
  branding (`Kova.exe`, `Kova-Setup-1.0.exe`), docs and README visuals now use **Kova**
  with the Pearl & Ice (dark) / Pearl & Gold (light) palette. Internal identifiers,
  protocol strings, preference keys and the package ID `com.pieceofsheit.watchremote`
  are unchanged. The GitHub repository is `notdropkun/Kova` (renamed from `Orbit`).
- **Phone Hub + Super Device:** new Kova phone UI with Hub / PC Screen / Watch / Settings
  tabs, Super Device cards, permissions onboarding, theme/accent sync and sound cues.
- **Local Wi-Fi PC Screen:** phone discovers and mirrors a Kova Windows PC on the same
  private Wi-Fi network and sends click, right-click, drag, scroll, fullscreen, window,
  text and file commands. Phone `INTERNET` permission is now declared for this local
  Wi-Fi feature and local file beam (`PhoneDesktopServer` on UDP 41742 / TCP 41743,
  private/loopback addresses only); no accounts, ads or telemetry.
- **Windows Control Center:** new Kova WPF dashboard with live telemetry, pairing card,
  trackpad/sensitivity, media/system cards, keyboard status, Wi-Fi LAN, watch actions,
  files/phone relay, and the phone desktop server.
- **Release assets:** `Kova-1.0-phone.apk`, `Kova-1.0-tv.apk`, `Kova-1.0-watch.apk`,
  `Kova-Setup-1.0.exe`. All three Android packages are `com.pieceofsheit.watchremote`
  with `versionCode 1`, `versionName 1.0`.
- **Docs:** README rewritten with Kova visuals, device lineup, screenshots, install
  steps, features, tech stack and SHA-256 table; stale "phone has 0 INTERNET" claims
  removed across docs, templates and skills; personal paths removed.

## 2026-12-22 — Round-screen fix, watch RAM clean, open-source package
- **Round-screen layouts:** Air Mouse main screen and its overlays scroll vertically with
  44–48 dp top/bottom padding so corner buttons can move into the centre of the circle.
  `QuickActionScreen` also scrolls with safe padding; `BeamFilesScreen` details use 42 dp
  top/bottom padding; `ScalingLazyColumn` screens use larger top/bottom content padding.
- **Clean watch RAM (`CLEAN_RAM`):** new approved watch action with buttons on the PC
  Watch Actions card, phone Watch actions card and watch Actions screen. Watch side
  (`WatchMemoryCleaner`) kills background processes of user-installed apps, clears Kova
  temp cache, runs garbage collection and reports free RAM. Wear manifest adds
  `KILL_BACKGROUND_PROCESSES` for this action only. `GET_STATUS` returns `ramFreeMb`;
  PC and phone gain **Stop ring**.
- **Open-source package:** source, docs, skills and build scripts are collected in this
  repository.

## 2026-12-22 — Hub, keyboard and Air Mouse cleanup
- **Adaptive hub:** two wedges with a small centre settings circle when no TV is
  paired/found; four wedges (PC top, Android right, TV bottom, Settings left) when a TV
  is paired or discovered. TV discovery runs in `OrbitApp` while resumed; a found TV
  shows a Pair/Later prompt and Confirm code card.
- **Dwell and wrist-twist clicks removed permanently** from runtime, UI, prefs and
  detectors.
- **Bezel on Air Mouse:** left turn = left click, right turn = right click. TV remote
  still scrolls with the bezel.
- **Keyboard fixes:** PC typing uses the LAN client when connected, else BLE. PC BLE
  mouse/text callbacks dispatch to the WPF UI thread; TV `insertText` runs on the main
  thread with a callback; typing overlays focus the field and open the keyboard.

## 2026-12-22 — UX / architecture pass
- Removed touchpad screens; PC Air Mouse lives under Windows, TV Air Mouse under TV.
- Separate PC/TV calibration stores (`orbit_calibration_pc`, `orbit_calibration_tv`,
  3 slots each) with one-time migration from legacy keys.
- Full watch mute (`WATCH_MUTE`), `INSTALL_APK` consent flow, MediaStore audio, phone
  tab layout, rename controls on PC, phone and TV, power-policy reconnect/heartbeat/poll
  tuning.

## 2026-12-21 — Android TV absolute Air Mouse and ecosystem
- TV Air Mouse uses absolute pointing (`MOUSE_ABS` over authenticated UDP/TCP) with a
  5-pose corner calibration.
- Shared ecosystem protocol: now-playing, device cards, watch music player, watch→phone
  file beam, watch↔PC LAN files, approved watch-action allowlist with explicit
  watch-side approval, phone↔PC command/text relay through the watch.

## 2026-12-17 to 2026-12-20 — Earlier deliveries
- Android TV companion app + Wi-Fi pairing (`ECDH P-256`, HMAC frames).
- Phone→watch file beam, watch files viewer (image/audio/text/APK), PC app launcher,
  voice transcription on PC, unified icons/theme palette, Watch tile, routines/editor
  and battery/status features.
