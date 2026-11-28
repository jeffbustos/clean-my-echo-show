# Space Black launcher

Native Android Home app for the cleaned-up Echo Show 5 (LineageOS Kiosk Satellite, Android 11, 960 × 480). It follows the approved designs in [DESIGN.md](../../DESIGN.md) and the previews in [`../design/previews/screens`](../design/previews/screens).

Version 0.1.0 is the first build. It has been compiled and screen-tested on the JVM (Robolectric, see below) but **not yet run on the Echo**. Install it next to Trebuchet and keep Trebuchet as the fallback.

## What's in the APK

| Area | Status | How |
|---|---|---|
| Home: date, weather, clock, alarm and timer line, continuous market ticker | Built | Clock redraws once a minute. Ticker is one pre-rendered strip scrolled on the GPU and stops in Always-On, Night, overlays and other pages |
| Gestures: right Music, left Smart Home, up drawer, down Quick Controls | Built | Wallpaper stays still while pages slide (250 ms) |
| Always-On and Night Mode | Built | After 2 min idle (setting). Night uses the light sensor. Texture, weather and ticker hidden. First tap only wakes |
| Screensaver | Built | Android Dream service showing the Always-On view |
| App drawer, muted icons, context menu, Edit Home Screen, Hidden Apps | Built | Icon brightness and saturation adjustable in Launcher Settings |
| Now Playing | Built | Android MediaSession (needs notification access) |
| Smart Home | Built | Home Assistant REST API with a long-lived token. Tiles show real state only |
| Quick Controls | Built | Wi-Fi, Bluetooth, Auto Bright, Silent Mode, brightness, volume |
| Alarms, alarm editor, wake-up screen | Built | `AlarmManager.setAlarmClock` and the alarm audio stream: works offline, survives restarts, rings in Silent and Night Mode |
| Timer | Built | Exact alarm at completion; keeps running off-screen |
| Weather and markets dashboards | Built | See data sources |
| Notifications: banner, center, swipe to dismiss, Clear All | Built | Notification listener |
| Recent apps carousel | Built, limited | App icons from usage stats. Live task snapshots need system privileges |
| Power menu | Partial | Sleep works through the accessibility service. Restart and Shut Down need root or system privileges and show an honest error otherwise |
| Volume overlay | Built | System-wide through the accessibility service, in-app otherwise |
| Dialogs, toasts, loading, empty states, inputs, switches, sliders | Built | Shared components |
| Space Black keyboard | Built | System-wide input method: QWERTY, two symbol pages, numeric, accents on long press, contextual action key, no suggestion bar |
| Voice assistant overlay | Visual only | Light bar and five states are implemented. No backend is connected yet, so it never shows on its own |
| Android Settings theme, permission and installer dialogs | Not started | Need a resource overlay or system integration (DESIGN.md D-22) |

## Data sources

- **Weather:** [Open-Meteo](https://open-meteo.com). No account or key, small JSON responses, forecasts from national weather models. It refreshes every 30 minutes while the screen is on, and the last response is cached so Home shows something after a restart. The attribution "Weather data by Open-Meteo.com" appears on the Weather page (CC BY 4.0).
- **Markets:** Yahoo Finance's public chart endpoint. No key, but it's unofficial and can change. It refreshes every 15 minutes while the screen is on. Symbols are editable in Launcher Settings.
- **Smart Home:** your Home Assistant server, address and token entered on the device.

Nothing personal is built into the APK or stored in this repository. Your weather location, Home Assistant address and token, alarms and hidden apps live only in the app's private storage on the Echo (`allowBackup=false`).

## Build

Requires JDK 17+ and the Android SDK (platform 34, build tools 34.0.0).

```bash
cd spaceblack/launcher
./gradlew assembleDebug
```

On Windows use `gradlew.bat assembleDebug`. The APK lands in `app/build/outputs/apk/debug/`. Per the backup rules, copy installable APKs to `backups/SpaceBlack/` and never commit them.

`targetSdk` is 28 on purpose. On Android 11 it keeps `WifiManager.setWifiEnabled` and `BluetoothAdapter.enable` working, so Quick Controls can toggle Wi-Fi and Bluetooth directly. The app is sideloaded onto one known device.

## Screen test

```bash
./gradlew testDebugUnitTest
```

This opens every screen on a 960 × 480 mdpi display in Robolectric with native graphics and writes PNGs to `app/build/screens/`. Compare them with `spaceblack/design/previews/screens/`. It fails on any crash.

## Install on the Echo

Check the target and backup coverage first (AGENTS.md).

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then press Home on the Echo and choose Space Black, or open Launcher → Setup and work through the checklist:

| Permission | Used for |
|---|---|
| Notification access | Notification center, banner, Now Playing |
| Usage access | Recent apps |
| Modify system settings | Brightness and Auto Bright |
| Do Not Disturb access | Silent Mode (alarms still ring) |
| Accessibility service "Space Black controls" | Volume overlay and Sleep. It reads key events only, never screen content |
| Space Black Keyboard | Enable and select it under Languages & input |
| Default Home app | Choose Space Black |

The launcher's settings live in the drawer under **Launcher**: weather location, ticker symbols, Home Assistant, icon brightness, the 24-hour clock and Always-On timing.

## Roll back

Trebuchet stays installed. To switch back, open Settings → Apps → Default apps → Home app → Trebuchet. Over adb, first list the installed Home activities:

```bash
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

Then set Trebuchet's entry from that list (package/activity) as Home:

```bash
adb shell cmd package set-home-activity <trebuchet-package>/<activity>
```

To remove Space Black completely:

```bash
adb uninstall dev.spaceblack.launcher
```

## Source layout

| Path | Contents |
|---|---|
| `ui/` | Design tokens (`Sb.kt`, mirrors `design/src/tokens.css` and `components.css`), widgets, page chrome, dialogs, toasts |
| `home/` | Home view and pager, Now Playing and Smart Home pages |
| `pages/` | Drawer, Quick Controls, power menu, alarms, timer, dashboards, notifications, recents, Launcher Settings |
| `alarm/` | Alarm and timer storage, scheduling, wake-up screen, boot receiver |
| `data/` | Apps, weather, markets, Home Assistant |
| `system/` | Notification listener, accessibility service, screensaver, device controls |
| `ime/` | Space Black keyboard |
| `res/drawable/sb_ic_*.xml` | Generated from `design/src/icons.js` by `design/tools/export_icons.mjs`. Don't edit by hand |

Fonts: Inter (SIL OFL 1.1). The licence ships next to the font in `assets/fonts/`.
