# Space Black system bars overlay

A resource overlay for the Android framework that removes the status bar on the Echo Show 5 (DESIGN.md O-05) and, since version 2, sizes the navigation bar to match Space Black's row and names Space Black as the recents provider (O-06). Version 1, which removed the navigation bar too, left other apps with no way out. With Space Black as Home, everything on screen is Space Black: its Home clock stands in for the status bar, its notification center and Quick Controls stand in for the shade, and full pages have their own Back, Home and Recents row.

The launcher alone can't do this. An app can only ask SystemUI to hide the bars while it's in front, and Android always brings them back for a few seconds when a swipe starts at the top or bottom edge. On 0.1.0 that put Android's bars over Space Black's drawer, Quick Controls and notifications.

## What it changes

| Resource (framework-res) | Value | Effect |
|---|---|---|
| `config_showNavigationBar` | true | Android's navigation bar for other apps (O-06). Read at boot |
| `config_navBarCanMove` | false | Keeps it along the bottom in landscape |
| `navigation_bar_height`, `_landscape` | 59dp | Apps give up 72 px at the bottom and end at y 408, like Space Black's panels (version 4, owner 2026-11-29; 60 px in version 3) |
| `navigation_bar_frame_height`, `_landscape` | 67dp | The bar's window is 82 px (y 398 to 480), leaving room for the buttons' 56 px touch area around their centre at y 444 (version 3). Only the buttons take touches ([`../systemui-patch`](../systemui-patch/README.md)) |
| `config_recentsComponentName` | `dev.spaceblack.launcher/…MainActivity` | SystemUI sends the Multitask button to Space Black (needs Space Black as a system app). The activity task manager only reads static overlays, so [`../recents-overlay`](../recents-overlay/README.md) sets it again for task previews |

SystemUI keeps running underneath. It still handles the USB debugging prompt, system dialogs and the wallpaper. Disabling SystemUI itself would risk losing the adb authorization prompt and was ruled out.

Space Black hides the navigation bar on its own screens through the SystemUI patch ([`../systemui-patch`](../systemui-patch/README.md)), not through Android. The bar's look and button positions come from the SystemUI overlay in [`../navbar-overlay`](../navbar-overlay/README.md). The window manager's edge-swipe detector keeps Android's 24dp zones (this mutable overlay's `status_bar_height` doesn't reach it), so full-screen apps can bring the bar up with a swipe. [`../gesture-overlay`](../gesture-overlay/README.md) zeroed those zones until 2026-11-29.

## Build

```bash
spaceblack/system-overlay/build.sh   # writes build/SpaceBlackSystemBars.apk and prints its SHA-256
```

The APK is gitignored, like every APK in this repo. The overlay is mutable (`isStatic=false`), so after it's installed it is switched on and off with `cmd overlay` rather than by adding or deleting files.

## Install (from TWRP)

The device has no persistent root, so the file goes in from TWRP. This is a system partition write: verify a current backup first (`scripts/backup_partitions.sh` from TWRP, then `scripts/verify_backup.sh`).

```bash
adb reboot recovery
adb shell mount -o rw /dev/block/mmcblk0p12 /system_root
D=/system_root/system/product/overlay/SpaceBlackSystemBars
adb shell "mkdir -p $D && chmod 755 $D && chcon u:object_r:vendor_overlay_file:s0 $D"
adb push spaceblack/system-overlay/build/SpaceBlackSystemBars.apk $D/
adb shell "chmod 644 $D/SpaceBlackSystemBars.apk && chcon u:object_r:vendor_overlay_file:s0 $D/SpaceBlackSystemBars.apk && sha256sum $D/SpaceBlackSystemBars.apk && sync && umount /system_root"
adb reboot
```

`mmcblk0p12` is the system partition on Kiosk Satellite 2026.11.2. Check `/etc/fstab` in TWRP on other builds.

Back in Android:

```bash
adb shell cmd overlay list android | grep spaceblack           # [ ] = installed, off
adb shell cmd overlay enable --user 0 dev.spaceblack.overlay.systembars
adb reboot                                                      # the navigation bar setting is read at boot
```

## Verify

```bash
adb shell dumpsys window | grep -E "InsetsSource type=ITYPE_(NAVIGATION|STATUS)_BAR"
#   STATUS_BAR frame=[0,0][960,0] (zero height)   NAVIGATION_BAR frame=[0,408][960,480] (the 72 px apps give up)
adb shell dumpsys window windows | grep -A30 NavigationBar0 | grep mFrame   # mFrame=[0,398][960,480] (82 px window, version 3)
adb shell input swipe 480 478 480 150 250   # bottom edge: Space Black drawer
adb shell input swipe 480 1 480 300 250     # top edge: Quick Controls, no status bar or shade
adb shell dumpsys window | grep mCurrentFocus                   # still dev.spaceblack.launcher
```

Checked on the Echo on 2026-11-28 with version 1 (both bars gone) and again with version 2: the drawer and Quick Controls open from the edges, the shade never opens, and nothing crashed.

## Roll back

```bash
adb shell cmd overlay disable --user 0 dev.spaceblack.overlay.systembars
adb reboot
```

To remove it entirely, delete `/system/product/overlay/SpaceBlackSystemBars/` from TWRP (mount `/system_root` read-write as above). If the Echo ever fails to boot, the same TWRP deletion undoes it, and the verified Kiosk Satellite backup from 2026-11-28 is the full fallback.
