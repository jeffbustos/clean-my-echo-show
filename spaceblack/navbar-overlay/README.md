# Space Black navigation bar overlay

A resource overlay for SystemUI that makes Android's navigation bar look like Space Black's own row (DESIGN.md O-06). Android's bar is used in other apps because only Android's bar makes apps end above it. A row drawn by Space Black on top of apps covered their bottom tabs.

| Resource (SystemUI) | Value | Effect |
|---|---|---|
| `ic_sysbar_back`, `ic_sysbar_home`, `ic_sysbar_recent` | Space Black's icons, 24.6dp (30 px), stroke 2.1 (version 3, owner 2026-11-29; 26 px before) | Same outline icons as Space Black pages |
| `light_mode_icon_color_single_tone` | `#BDBDC3` | Space Black's secondary grey for light icons, over Space Black and dark app colours. On light app colours SystemUI switches to its stock dark icons (version 4, owner 2026-11-29; both were grey before) |
| `nav_key_button_shadow_color`, `_radius`, `_offset_x`, `_offset_y` | transparent, 0dp | Flat icons without SystemUI's drop shadow |
| `config_navBarLayout` (default and `sw372dp`) | `left[2.26W],back[.5WC];home;recent[.5WC],right[2.26W]` | Back, Home and Multitask at x 372 / 480 / 583, matching Space Black (372 / 480 / 580) |

The Echo's short side is 394dp, so SystemUI reads its `sw372dp` layout entry, not the default. The overlay carries both, and `build.sh` links with `--no-resource-deduping` so the identical `sw372dp` copy isn't dropped.

The bar's window height (82 px) and the space apps give up (72 px) come from the framework overlay ([`../system-overlay`](../system-overlay/README.md)). The texture, vertical position, press effect, tick, highlight and touch area come from the SystemUI patch ([`../systemui-patch`](../systemui-patch/README.md)). The Multitask button works because Space Black is Android's recents provider (framework `config_recentsComponentName` plus `RecentsProxyService` in the launcher, which has to be a system app).

Space Black shows the bar on its full pages and hides it on the clock and overlays, through the SystemUI patch, so edge swipes over Space Black bring nothing up. Full-screen apps keep Android's swipe up to show the bar.

Custom keys (`key(keycode:icon)`) crash SystemUI on this build (its icons must be SystemUI's own drawable type), so the layout uses only the standard keys.

## Build

```bash
spaceblack/navbar-overlay/build.sh   # writes build/SpaceBlackNavBar.apk and prints its SHA-256
```

## Install (from TWRP)

```bash
adb reboot recovery
adb shell mount -o rw /dev/block/mmcblk0p12 /system_root
D=/system_root/system/product/overlay/SpaceBlackNavBar
adb shell "mkdir -p $D && chmod 755 $D && chcon u:object_r:vendor_overlay_file:s0 $D"
adb push spaceblack/navbar-overlay/build/SpaceBlackNavBar.apk $D/
adb shell "chmod 644 $D/SpaceBlackNavBar.apk && chcon u:object_r:vendor_overlay_file:s0 $D/SpaceBlackNavBar.apk && sync && umount /system_root"
adb reboot
adb shell cmd overlay enable --user 0 dev.spaceblack.overlay.navbar
```

## Verify

```bash
adb shell dumpsys activity service com.android.systemui | grep -E "mCurrentLayout|isConnected"
#   mCurrentLayout: left[2.26W],back[.5WC];home;recent[.5WC],right[2.26W]    isConnected=true
adb shell dumpsys window | grep "InsetsSource type=ITYPE_NAVIGATION_BAR"   # frame=[0,408][960,480]
```

Checked on the Echo on 2026-11-28 after a cold boot: Back, Home and Multitask work from Settings, Magisk's bottom tabs sit above the bar, and nothing crashed.

## Roll back

```bash
adb shell cmd overlay disable --user 0 dev.spaceblack.overlay.navbar   # Android's stock icons and spacing, live
```

Delete `/system/product/overlay/SpaceBlackNavBar/` from TWRP to remove it.
