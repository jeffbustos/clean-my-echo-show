# Space Black launcher

Native Android Home app for the cleaned-up Echo Show 5 (LineageOS Kiosk Satellite, Android 11, 960 × 480). It follows the approved designs in [DESIGN.md](../../DESIGN.md) and the previews in [`../design/previews/screens`](../design/previews/screens).

Version 0.1.0 is the first build. It has been compiled, screen-tested on the JVM (Robolectric, see below), and installed on the Echo (2026-11-28), where it starts without crashes. Trebuchet stays installed as the fallback launcher (DESIGN.md O-04). Android's status and navigation bars are removed by a separate framework overlay; see [`../system-overlay`](../system-overlay/README.md) (O-05).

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

Confirm exactly one device is attached and that it is the Echo:

```bash
adb devices -l                        # one device, state "device" (tap Allow on the Echo if it says "unauthorized")
adb shell getprop ro.product.device   # must print: checkers
```

Install:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then press Home on the Echo and choose Space Black, or open Launcher → Setup and work through the checklist below. Everything in it can also be done over adb, as on 2026-11-28 (see [Set up over adb](#set-up-over-adb)).

| Permission | Used for |
|---|---|
| Notification access | Notification center, banner, Now Playing |
| Usage access | Recent apps |
| Modify system settings | Brightness and Auto Bright |
| Do Not Disturb access | Silent Mode (alarms still ring) |
| Accessibility service "Space Black controls" | Volume overlay and Sleep. It reads key events only, never screen content |
| Space Black Keyboard | Enable and select it under Languages & input |
| Default Home app | Choose Space Black |

### Set up over adb

Each command is followed by a read-back that should show the change.

```bash
P=dev.spaceblack.launcher

# Default Home app
adb shell cmd package set-home-activity $P/.MainActivity
adb shell cmd shortcut get-default-launcher            # dev.spaceblack.launcher/...MainActivity

# Notification access
adb shell cmd notification allow_listener $P/.system.NotificationService
adb shell settings get secure enabled_notification_listeners

# Do Not Disturb access
adb shell cmd notification allow_dnd $P
adb shell settings get secure enabled_notification_policy_access_packages

# Usage access and Modify system settings
adb shell appops set $P GET_USAGE_STATS allow
adb shell appops set $P WRITE_SETTINGS allow
adb shell appops get $P GET_USAGE_STATS                # GET_USAGE_STATS: allow
adb shell appops get $P WRITE_SETTINGS                 # WRITE_SETTINGS: allow

# Accessibility service. `put` replaces the whole list: if the `get` isn't "null",
# keep the existing entries and join them with ":"
adb shell settings get secure enabled_accessibility_services
adb shell settings put secure enabled_accessibility_services $P/.system.SbAccessibilityService
adb shell settings put secure accessibility_enabled 1
adb shell dumpsys accessibility | grep -E "Bound services|Enabled services"   # lists "Space Black controls"

# Keyboard
adb shell ime enable $P/.ime.SbIme
adb shell ime set $P/.ime.SbIme
adb shell settings get secure default_input_method     # dev.spaceblack.launcher/.ime.SbIme
```

Check the first run:

```bash
adb logcat -c
adb shell input keyevent KEYCODE_HOME
adb exec-out screencap -p > first-run.png              # keep local, review before sharing
adb shell dumpsys activity activities | grep mResumedActivity   # dev.spaceblack.launcher/.MainActivity
adb logcat -d -s AndroidRuntime:E                      # empty means no crashes
```

### Optional: make Space Black the only launcher and keyboard

This disables the stock launcher (Trebuchet) and keyboard (LatinIME) without uninstalling them (DESIGN.md O-04). After this the device has no on-screen fallback: if Space Black fails, the Echo drops to a blank FallbackHome screen with no keyboard, and only adb can recover it.

```bash
adb shell pm disable-user --user 0 com.android.launcher3
adb shell ime disable com.android.inputmethod.latin/.LatinIME
adb shell pm disable-user --user 0 com.android.inputmethod.latin
adb shell pm list packages -d                          # both are listed
```

The launcher's settings live in the drawer under **Launcher**: weather location, ticker symbols, Home Assistant, icon brightness, the 24-hour clock and Always-On timing.

## Roll back

Trebuchet stays installed. If it's enabled, you can switch back on the device: Settings → Apps → Default apps → Home app → Trebuchet. Over adb (this also works when Trebuchet was disabled):

```bash
adb shell pm enable com.android.launcher3
adb shell cmd package set-home-activity com.android.launcher3/.uioverrides.QuickstepLauncher
```

That is Trebuchet's Home activity on Kiosk Satellite 2026.11.2. On another build, list the Home activities with `adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME`.

Restore the stock keyboard:

```bash
adb shell pm enable com.android.inputmethod.latin
adb shell ime enable com.android.inputmethod.latin/.LatinIME
adb shell ime set com.android.inputmethod.latin/.LatinIME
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
