# Space Black SystemUI patch

Styles SystemUI's own navigation bar like Space Black (DESIGN.md O-06), so the Echo has one native navigation bar everywhere, Space Black's screens included. The buttons are still SystemUI's: Back and Home send their keys, and Multitask goes through SystemUI's recents link to Space Black's `RecentsProxyService`.

Written for LineageOS 18.1 Kiosk Satellite 2026.11.2 (checkers). `build.sh` checks the input SystemUI's SHA-256 and `patch.py` fails if the code it hooks isn't there, so a different build is never patched blindly.

## What it changes

Two calls are added to `com.android.systemui.statusbar.phone.NavigationBarView`. Everything else lives in [`src/dev/spaceblack/sysui/SbNav.java`](src/dev/spaceblack/sysui/SbNav.java), added as `classes2.dex`:

| Hook | Where |
|---|---|
| `SbNav.attach(this)` | End of `onAttachedToWindow`, after SystemUI registers its own touch-area listener |
| `SbNav.detach(this)` | Start of `onDetachedFromWindow` |

| Feature | How |
|---|---|
| Brushed texture in apps | Replaces the bar's background with Space Black's texture (BackgroundView's gradient, `sb_grain` from Space Black, vignette), drawn in the bottom 60 px. Nothing over Space Black, so Space Black's own background shows through |
| Position by context | Moves SystemUI's button row so the icons are centred at y 426 over Space Black (the approved row) and y 450 in apps. The bar's window is 82 px tall, but apps give up only 60 px ([`../system-overlay`](../system-overlay/README.md) version 3) |
| Touch area | Only the three buttons take touches (56 px tall around the icons). Apps keep the top 22 px of the window, and Space Black's side buttons such as Clear All work beside the bar |
| Press effect | Space Black's: the button fades to 72% for 80 ms. Replaces SystemUI's ripple |
| Tap sound | Space Black's tick (`sb_tap` from Space Black), quiet in Silent and Vibrate and when Space Black's Tap sound setting is off. SystemUI's own click is switched off |
| Highlight | Space Black's 56 px rounded highlight behind the button for the current Space Black page (Multitask on Recent Apps) |

Icon color, flat icons, icon shapes and button positions come from [`../navbar-overlay`](../navbar-overlay/README.md).

Space Black sends `dev.spaceblack.NAV_STATE` (extras `front`, `active`, `sound`) to SystemUI whenever its page or resumed state changes, and answers `dev.spaceblack.NAV_STATE_REQUEST`, which `SbNav` sends when SystemUI creates its bar. Every `SbNav` entry point catches errors, so a failure leaves the stock bar working rather than crashing SystemUI.

## Build

```bash
spaceblack/systemui-patch/build.sh   # writes build/SystemUI.apk and prints its signer and SHA-256
```

It needs three things that stay outside the repo:
- the device's original `SystemUI.apk`, at `~/SpaceBlack/systemui-backup/SystemUI.apk`;
- apktool 3.0.3, at `~/SpaceBlack/tools/apktool/` (from the iBotPeaches/Apktool GitHub release; its SHA-256 matches the release's published digest);
- the AOSP platform test key, `platform.pk8` and `platform.x509.pem`, at `~/SpaceBlack/tools/aosp-testkey/` (android11-release `build/target/product/security`).

The build is signed with that public key (`ro.build.tags=test-keys`; SystemUI's certificate SHA-256 is `c8a2e9bc…1192ab8`), so the patched SystemUI keeps its platform signature and shared user. The build keeps SystemUI's resources byte for byte and leaves the dex and `resources.arsc` uncompressed and aligned.

## Install (adb root)

Rooted debugging lets adb write the system partition. Save the original first (done on 2026-11-28: `~/SpaceBlack/systemui-backup/` on the Mac with its `oat/` files, and `/data/local/tmp/sysui-orig/` on the Echo).

```bash
adb root
adb push spaceblack/systemui-patch/build/SystemUI.apk /data/local/tmp/SystemUI.new.apk
adb shell 'mount -o rw,remount / && cp /data/local/tmp/SystemUI.new.apk /system_ext/priv-app/SystemUI/SystemUI.apk && rm -rf /system_ext/priv-app/SystemUI/oat && chmod 644 /system_ext/priv-app/SystemUI/SystemUI.apk && chcon u:object_r:system_file:s0 /system_ext/priv-app/SystemUI/SystemUI.apk && sync'
adb reboot
```

The old `oat/` files are compiled for the original code, so they are removed and Android compiles the new APK itself. If the remount reports "busy", reboot and try again, or use TWRP (`/system_root/system/system_ext/priv-app/SystemUI/`).

## Verify

```bash
adb shell dumpsys window windows | grep -A30 NavigationBar0 | grep mFrame     # mFrame=[0,398][960,480]
adb shell dumpsys window | grep -m1 "InsetsSource type=ITYPE_NAVIGATION_BAR"   # frame=[0,420][960,480]
adb shell dumpsys input | grep -o "NavigationBar0.*touchableRegion=[^ ]*"   # three button rectangles only
adb logcat -d | grep SbNav                                                     # no errors
```

Checked on the Echo on 2026-11-28 after a reboot:
- **Space Black pages:** the bar shows at y 426 with Multitask highlighted on Recent Apps, and the touch area is the three buttons at y 398–454.
- **Settings:** the bar shows at y 450 on the brushed texture, the content still ends at y 420, and the touch area is the three buttons at y 422–478.
- **Buttons:** Back, Home and Multitask work in both places, and Multitask opens Space Black's Recent Apps.
- **Hidden:** there's no bar on the clock or Quick Controls.
- **Restart:** after SystemUI was restarted, the bar came back styled and the recents link stayed connected.
- **Not checked by ear:** the tap tick.

## Roll back

```bash
adb root
adb shell 'mount -o rw,remount / && cp -a /data/local/tmp/sysui-orig/. /system_ext/priv-app/SystemUI/ && chcon -R u:object_r:system_file:s0 /system_ext/priv-app/SystemUI && sync'
adb reboot
```

From the Mac instead: push `~/SpaceBlack/systemui-backup/SystemUI.apk` and its `oat/arm/` files to the same place. If SystemUI ever fails to start, Android still boots and adb stays authorized, so the same commands work. TWRP and the verified backup from 2026-11-28 cover anything worse. Space Black 0.1.2 still works with the stock SystemUI: its pages show Android's plain bar.
