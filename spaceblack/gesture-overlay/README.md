# Space Black gesture overlay

**Removed from the Echo on 2026-11-29 (owner).** Space Black now hides the bar through the SystemUI patch instead of through Android, so edge swipes over Space Black bring nothing up without this overlay, and full-screen apps get Android's swipe up to show the bar back. It stays here as a fallback: the copy that was installed is backed up at `~/SpaceBlack/systemui-backup/SpaceBlackGestures.apk` and, on the Echo, `/data/local/tmp/SpaceBlackGestures.bak/`. To put it back, copy it to `/system/product/overlay/SpaceBlackGestures/` (as below, or with `adb root` and `mount -o rw,remount /`) and reboot.

A static resource overlay for the Android framework that stops edge swipes from bringing Android's navigation bar up over Space Black (DESIGN.md O-06). Other apps keep the bar and its Back, Home and Multitask buttons.

## Why it's needed

On Android 11 the window manager's `SystemGesturesPointerEventListener` shows the system bars when a touch starts within `status_bar_height` of the top or bottom edge and moves inward. It reads that value once, from the system context's resources. Those only contain static overlays, which the zygote loads at boot. The mutable [`../system-overlay`](../system-overlay/README.md) sets `status_bar_height` to 0dp, but only per-user resources get it, so the swipe detector kept Android's 24dp (29 px on this 195 dpi screen). Measured on the Echo before this overlay: swipes starting at y 460 to 479 brought the bar up for about 0.7 s, and swipes from y 450 didn't.

Space Black can't block this. With `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`, SystemUI shows the bar itself. With `BEHAVIOR_SHOW_BARS_BY_SWIPE`, Android asks Space Black to show it and Space Black hides it again, but the bar slides in before the hide lands.

## What it changes

| Resource (framework-res) | Value | Effect |
|---|---|---|
| `status_bar_height`, `_portrait`, `_landscape` | 0dp | Zero-height top and bottom swipe zones, so no swipe can start in them. The status bar is already 0dp |

Trade-off: an app that hides the bars for full-screen viewing can't bring them back with an edge swipe. None of the apps on the Echo do that.

## Build

```bash
spaceblack/gesture-overlay/build.sh   # writes build/SpaceBlackGestures.apk and prints its SHA-256
```

## Install (from TWRP)

Static overlays can't be switched with `cmd overlay`, so it goes in, and comes out, as a file. Verify a current backup first (`scripts/verify_backup.sh`).

```bash
adb reboot recovery
adb shell mount -o rw /dev/block/mmcblk0p12 /system_root
D=/system_root/system/product/overlay/SpaceBlackGestures
adb shell "mkdir -p $D && chmod 755 $D && chcon u:object_r:vendor_overlay_file:s0 $D"
adb push spaceblack/gesture-overlay/build/SpaceBlackGestures.apk $D/
adb shell "chmod 644 $D/SpaceBlackGestures.apk && chcon u:object_r:vendor_overlay_file:s0 $D/SpaceBlackGestures.apk && sha256sum $D/SpaceBlackGestures.apk && sync && umount /system_root"
adb reboot
```

## Verify

Static overlays don't appear in `cmd overlay list`. Check that its idmap exists (`adb root`, then `adb shell ls /data/resource-cache | grep SpaceBlackGestures`). Then record a bottom swipe on the clock (`adb exec-out screenrecord --output-format=raw-frames`) and check no frame shows Android's bar, and open Settings to check its bar is still there.

Checked on the Echo on 2026-11-28: no Android bar in any frame for swipes starting at y 455 to 479, the drawer opened with a single row, the top swipe opened Quick Controls, and Settings kept its bar with working Home and Multitask buttons.

## Roll back

From TWRP, mount `/system_root` read-write as above, delete `/system_root/system/product/overlay/SpaceBlackGestures/`, and reboot. The verified Kiosk Satellite backup from 2026-11-28 is the full fallback.
