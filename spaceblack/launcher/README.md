# Space Black launcher

Native Android Home app for the cleaned-up Echo Show 5 (LineageOS Kiosk Satellite, Android 11, 960 × 480). It follows the approved designs in [DESIGN.md](../../DESIGN.md) and the previews in [`../design/previews/screens`](../design/previews/screens).

Version 0.1.29 is installed on the Echo (2026-12-05). Each version's changes are listed below, newest first. Built APKs go on the repository's GitHub Releases and are never committed; the latest release there is 0.1.15. Trebuchet stays installed as the fallback launcher (DESIGN.md O-04). A separate framework overlay removes Android's status bar and sizes its navigation bar; see [`../system-overlay`](../system-overlay/README.md) (O-05, O-06).

## Changes in 0.1.16 to 0.1.29

Installed on the Echo one version at a time between December 2 and 5, 2026.

Apps can pin shortcuts to the app drawer. `PinShortcutActivity` answers `CONFIRM_PIN_SHORTCUT` with an "Add … to the app drawer?" dialog. Pinned shortcuts sort with the apps, open through `LauncherApps.startShortcut`, have no Uninstall option and stay out of Recent Apps. YouTube is pinned from Cromite, opens without an address bar or tabs, and has a white tile with its red play icon. Chrome (Cromite) and Weather use Space Black tiles too.

Opening Spotify from the drawer goes to its Home screen (`spotify:home`), with the normal launch as a fallback.

The keyboard is four compact rows, 244 px tall instead of 320, which leaves room for the text field. A key with a keyboard-down icon hides it.

Volume maps to the Echo's real speaker steps and is written only when the step changes. A cancelled drag puts the volume or brightness back where it started, and brightness writes are batched per frame. Both were checked on the Echo.

The Always-On check is scheduled for the moment it's due instead of polling every 15 seconds. It uses `elapsedRealtime` and follows setting changes and the light sensor while idle. The Home timer ticks only while it's visible and running, the market ticker runs only on the active Home page, and the Timer page follows timer changes made anywhere and redraws only when the second changes. Now Playing follows media callbacks, stops ticking on pause and keeps the artwork.

Recent Apps loads task previews one at a time, starting with the visible card, and cards share icon bitmaps with their labels. App discovery and icon rendering run on a worker thread, and the drawer and Recent Apps wait for the app list without blocking the UI. In paired runs on the Echo, the slowest first drawer frame fell from 311.9 and 309.2 ms to 115.8 and 105.8 ms. Some stalls on first open remain.

All 32 Robolectric tests pass (`./gradlew testDebugUnitTest`), including new tests for clock scheduling, the volume round trip, media progress on pause and a cancelled volume drag.

## Changes in 0.1.15

The regression suite now covers overlapping alarms, two-finger Recents dismissal, slider pointer ownership and repeated entry into Smart Home. Device checks confirmed that navigation buttons capture touches in the drawer and Recents and release those touch regions on Home.

## Changes in 0.1.14

Recent Apps opens the card under the finger and releases rejected snapshot buffers. The alarm and timer wheels ignore additional fingers during a drag. Now Playing releases hidden artwork and schedules progress updates only for advancing playback. Weather caches include the forecast location, units and fetch time. Smart Home loads the first six tiles and captures the server and credentials together. SystemUI reuses the navigation row and buttons during animations.

## Changes in 0.1.13

Fixes cover unreadable alarm sounds, timer delivery and polling, wheel and slider gestures, keyboard cleanup, forecast updates and Recent Apps loading. The accompanying SystemUI update preserves native navigation listeners and releases the previous bar hook on reattachment. All 18 Android regression tests passed.

## Changes in 0.1.12

Fixes from a code audit. Checked on the Echo: a drawer swipe that starts on an icon turns the page, and the drawer's slowest opening frame after returning from an app fell from 105–117 ms to 23–28 ms, level with a repeat open. Unit tests cover the setup prompts, the icon cache, sliders, edited settings and the volume popup:
- **Taps:** setup prompts no longer block Now Playing, Smart Home, Notifications or Recent Apps after you grant access. The notification list scrolls, and a vertical drag no longer opens the app. Drawer page swipes work over icons. The keyboard keeps both keys in fast two-thumb typing, and the Home swipes follow one finger.
- **Speed and memory:** returning from an app no longer reloads the app list on the drawer's first frame. Changing the icon look replaces the cached icons instead of adding a set. Sliders write volume and brightness only when the value changes. The keyboard reuses its key shapes, the ticker drops a second offscreen pass and half its bitmap, and a running timer updates only its own text.
- **State:** the alarm screen cleans up if Android destroys it, and isn't rebuilt by configuration changes. Now Playing listens only while shown and follows players that start later. Wi-Fi and Bluetooth tiles follow the radios' real state. A market refresh no longer holds up weather or Home Assistant. Launcher Settings shows edited values at once, and a toast no longer clears the volume popup.
- **Navigation bar:** Space Black declares `dev.spaceblack.permission.NAV_STATE` for the patched SystemUI, which then accepts bar state only from Space Black (see [`../systemui-patch`](../systemui-patch/README.md)).
- **Cleanup:** removed twelve unused icons, `LoadingRing` and four unused helpers.

## Changes in 0.1.11

Saving another alarm preserves a pending one-time snooze. Weather, Markets and Notifications release their listeners when hidden, and Home releases its listeners when its activity is destroyed. The drawer uses one fewer view per icon and the clock refreshes once per minute tick.

## Changes in 0.1.10

No 0.1.9 build was kept (version code 10).

Opening Recent Apps from the drawer stays in the visible launcher window. Its background covers the clock immediately as the cards appear. Only the foreground launcher instance controls the SystemUI button row, including when returning Home from a separate Recents task.

## Changes in 0.1.8

Recent Apps displays Android 11 task snapshots and reopens the previewed task when available. Android supplies the snapshots through its framework Recents role. The static [recents overlay](../recents-overlay/README.md), installed as a Magisk module, assigns that role at boot. The app keeps the icon when a task lacks a real snapshot.

## Changes in 0.1.7

Returning Home from the drawer now uses the clock already underneath it and defers its data refresh until the transition settles. The launcher keeps visible-window subscriptions across a brief Home-intent pause and only tells SystemUI about a change in navigation state. The drawer reuses the installed-app list until a package change or a new visible session.

## Changes in 0.1.6

The Home ticker still scrolls at 28 design pixels per second. On the Show it updates at roughly 29 frames per second and keeps its rendered strip when the quotes are unchanged. Full-screen pages reuse the brushed wallpaper at the current display size. The system image still contains its earlier launcher fallback.

## Changes in 0.1.5

Installed on the Echo on 2026-11-29.

- **Side pages no longer cover the clock after a restart.** On a cold start `HomePager.goTo` placed the pages before the pager had a width, so Now Playing and Smart Home were animated onto the clock (and, with solid panels, hid it). It now falls back to the screen width, as the first layout does.
- **Controls stay visible on the full-screen pages.** Switch and slider tracks, the alarm editor's unselected day chips and the timer's progress track were the same colour as the new solid background; they're lighter now. The alarm editor's delete icon moved left of the header time instead of sitting on it.

## Changes in 0.1.4

Installed on the Echo on 2026-11-29.

- **Set any timer duration.** With no timer running, the Timer page shows hour, minute and second wheels, the same wheel as the alarm editor, with Start bottom right, up to 23 h 59 min 59 s. The six presets stay below the wheels and still start at once. Start with 0:00 shows a hint instead of starting.

## Changes in 0.1.3

Installed on the Echo on 2026-11-29.

- **Alarms, Timer and Launcher fill the screen.** These pages (`Page.fullScreen`) are one surface in the panel colour, like a regular app, with no brushed background or cards; a thin divider separates the two halves of Alarm Edit and Launcher Settings (`panel(flat = true)`).

- **Quick Controls sliders sit closer to the tiles.** The brightness and volume rows moved up 24 px; nothing else changed size.

- **Closed apps stay closed in Recent Apps.** Recent Apps lists apps used in the last two days, and a card swiped away or cleared used to come back the next time the page opened, because the page forgot it. Closed apps are now saved with the time they were closed and stay hidden until they are opened again. Android keeps system apps such as Settings running in the background either way; Space Black can't end their tasks without platform-signed permissions.

- **Quick Controls fills its sheet.** The controls panel used to end well above the handle, with more empty space under the handle. The panel is now taller, with the tiles and sliders spaced out, and the handle sits just under it near the bottom edge.

- **Swiping up to the drawer moves as one.** The clock now lifts with your finger and slides up out of view as the drawer rises 160 px into place, and Back runs it in reverse. Android's own bar animation took 275 ms and started slowly, so the bar trailed the drawer; the bar now fades and rises in with the drawer's 220 ms and drops over the 180 ms close (driven by the SystemUI patch since the swipe-to-show change below).

- **Solid panels.** Every panel (drawer, Quick Controls, Alarms, Timer, Markets, Weather, Launcher Settings, Hidden Apps, Music and Smart Home cards, notifications) is opaque `#2E2F34` (`Sb.PANEL_SOLID`) instead of `#303136` at 78%, so the brushed background no longer shows through.

- **Swipe up to show the bar in full-screen apps.** Space Black no longer hides Android's navigation bar through Android. It tells the SystemUI patch to fade the bar out on the clock and overlays (`NAV_STATE` extra `bar`), so Android always counts the bar as shown over Space Black and an edge swipe there brings nothing up. That let the gesture overlay come out, so full-screen apps get Android's swipe up from the bottom back. The bar fades in once the page's first frame is drawn, so it stays in step with the drawer.

- **Every page spaced like the drawer.** Every page's panel runs to y 408, as in the drawer, with contents spread to fit. Android apps end at y 408 too, through the system overlay (version 4), so the bar sits centred below everything.

- **No AM/PM under the clock.** The line under the Home clock shows only the next alarm and a running timer, and is empty when there are neither.

- **Brighter ticker colours.** Gains and losses on the Home ticker and the Markets page are bright green and red (`Sb.UP` #34C759, `Sb.DOWN` #FF453A) instead of the muted sage and pink.

- **App icons match.** Every icon in the drawer, Recent Apps and Hidden Apps is drawn in Space Black's rounded square in its own muted colours (`data/AppIcons.kt`, DESIGN.md D-15). Other apps keep their own artwork, so new apps match without any work; older icons have their margin trimmed and their edge colour carried to the tile's edge. Alarms, Timer and Launcher have new full app icons (`sb_app_*.xml`). Launcher Settings → Appearance has a Graphite slider next to Brightness and Saturation that turns the icons into Space Black's greys; it's off by default.

- **The bar sits lower, with bigger icons.** The bar's icons are 30 px (26 before) and centred at y 444 everywhere, so it no longer jumps between Space Black (y 426) and apps (y 450). The drawer's panel runs to y 408, with its rows spread out, so the bar sits centred below it, and side buttons such as Clear All, Cancel and Pause moved down to stay level with it (`Page.leftButton` / `rightButton`, y 416).

- **Back, Home and Multitask sound like every other button.** They play Android's standard click plus Space Black's tick ([`../systemui-patch`](../systemui-patch/README.md)).

## Changes in 0.1.2

- **One native navigation bar.** Space Black's pages no longer draw their own Back, Home and Multitask row. A page that had it calls `nav()`, which now only sets `Page.hasNav`, and `MainActivity` shows Android's navigation bar on those pages and hides it on the clock and on overlays such as Quick Controls. The bar is SystemUI's own, styled like Space Black by [`../systemui-patch`](../systemui-patch/README.md): over Space Black it sits with its icons centred at y 444, the same as in apps with no background of its own, highlights the page's `navActive` button, and plays Space Black's tick. Space Black tells SystemUI its state with the `dev.spaceblack.NAV_STATE` broadcast (in front or not, highlighted button, tap sound setting) and answers `NAV_STATE_REQUEST` when SystemUI recreates its bar.

## Changes in 0.1.1

- **Tap feedback on every control.** Back, Home and Multitask, every button, tile, list row, switch, slider, app icon, the ticker, the Home weather, alarm and timer text, notification banners, timer wheels and the keyboard now give feedback through one helper (`ui/Tap.kt`). The Echo Show 5 has no vibration motor (no vibrator HAL), so the haptic call does nothing on this device. What you notice is a soft 18 ms tick (`res/raw/sb_tap.wav`, generated for this project, no third-party audio). It stays quiet in Silent or Vibrate mode and can be turned off in Launcher Settings → Appearance → Tap sound.
- **Back, Home and Multitask in other apps.** Apps such as Settings, Files and Magisk use Android's navigation bar again, restyled with Space Black's icons at Space Black's positions ([`../navbar-overlay`](../navbar-overlay/README.md), DESIGN.md O-06), so apps end above it instead of under it. Space Black is now Android's recents provider: `system/RecentsProxyService.kt` answers SystemUI's Multitask button by opening Space Black's Recent Apps. SystemUI only accepts a system app for that role, so Space Black is also installed in `/system/product/app/SpaceBlack/` (see [System app](#system-app)). Android's bar never appears over Space Black, even on a swipe up from the bottom edge: [`../gesture-overlay`](../gesture-overlay/README.md) removes the window manager's edge-swipe zones, and Space Black hides the bar again if Android ever asks it to show it (`keepSystemBarsHidden`).
- **Ticker after a restart.** After a reboot the first price fetch ran before Wi-Fi was up, came back empty, and the next try was 15 minutes away, so the ticker stayed hidden. A failed or empty fetch now retries on the next refresh, and Space Black refetches prices and weather as soon as the network comes up.
- **Animations.** Apps open out of the icon or card you tapped. In Recent Apps, a card swiped away slides up and fades, Clear All sends the cards up one after another, and moving between cards slides them across. Quick Controls slides back up when it closes, the way it came down.
- **Home always returns to the clock.** A system Home press while a Space Black page was open did nothing, because Android pauses the launcher before it delivers the Home intent and 0.1.0 only reacted while resumed.
- **Quick Controls labels.** The percent column was too narrow, so 100% showed as "100...". It is wider now here, on Now Playing and in both volume overlays. Brightness is rounded up, so the lowest setting reads 1% rather than 0%.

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
| Recent apps carousel | Built | Android task previews with an icon fallback |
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

On macOS, point the build at JDK 17 and the SDK if they aren't on your path: `JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home ANDROID_HOME=~/Library/Android/sdk ./gradlew assembleDebug` (Android Studio's bundled JDK 25 is too new for this Gradle). On Windows use `gradlew.bat assembleDebug`. The APK lands in `app/build/outputs/apk/debug/`. Per the backup rules, copy installable APKs to `backups/SpaceBlack/` and never commit them.

`targetSdk` is 28 on purpose. On Android 11 it keeps `WifiManager.setWifiEnabled` and `BluetoothAdapter.enable` working, so Quick Controls can toggle Wi-Fi and Bluetooth directly. The app is sideloaded onto one known device.

## Screen test

```bash
./gradlew testDebugUnitTest
```

This opens every screen on a 960 × 480 mdpi display in Robolectric with native graphics and writes PNGs to `app/build/screens/`. Compare them with `spaceblack/design/previews/screens/`. It fails on any crash.

Known issue: the run currently never finishes. It writes 13 screens and then the main looper never goes idle at the destructive-dialog screenshot, so stop it once `power.png` appears. The 0.1.0 code does the same, so 0.1.1 didn't cause it.

## Install on the Echo

Check the target and backup coverage first (AGENTS.md).

Debug builds are signed with the debug key of the computer that built them. If the installed copy came from another computer, `adb install -r` fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. To switch keys, save the settings file, reinstall, restore it, then run the permission commands below again (uninstalling clears them):

```bash
adb exec-out run-as dev.spaceblack.launcher cat shared_prefs/spaceblack.xml > spaceblack.xml   # keep local
adb shell pm enable com.android.launcher3            # a Home app while Space Black is gone
adb uninstall dev.spaceblack.launcher && adb install app/build/outputs/apk/debug/app-debug.apk
adb push spaceblack.xml /data/local/tmp/sb.xml
adb shell "run-as dev.spaceblack.launcher mkdir -p shared_prefs && run-as dev.spaceblack.launcher cp /data/local/tmp/sb.xml shared_prefs/spaceblack.xml && run-as dev.spaceblack.launcher chmod 660 shared_prefs/spaceblack.xml; rm /data/local/tmp/sb.xml"
```

Then set Home and grant the permissions as in the next section, and disable Trebuchet again if you'd disabled it (O-04).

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

## System app

Since 0.1.1 a copy of the APK lives in `/system/product/app/SpaceBlack/SpaceBlack.apk` (written from TWRP, `system_file` context), because SystemUI only binds a recents provider that is a system app. `adb install -r` still works: the newer copy in /data becomes an update of the system app. After a version change, copy the new APK into the system folder too, so a factory reset or a removed update doesn't fall back to an old build:

```bash
adb reboot recovery
adb shell mount -o rw /dev/block/mmcblk0p12 /system_root
adb push app/build/outputs/apk/debug/app-debug.apk /system_root/system/product/app/SpaceBlack/SpaceBlack.apk
adb shell "chmod 644 /system_root/system/product/app/SpaceBlack/SpaceBlack.apk && chcon u:object_r:system_file:s0 /system_root/system/product/app/SpaceBlack/SpaceBlack.apk && sync && umount /system_root"
adb reboot
adb shell dumpsys activity service com.android.systemui | grep isConnected   # isConnected=true
```

To undo it, delete `/system/product/app/SpaceBlack/` from TWRP and switch the framework overlay back to version 1 (it names Space Black as the recents provider).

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
