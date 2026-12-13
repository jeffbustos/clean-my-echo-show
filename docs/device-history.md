# Cleaning up the Echo Show 5

This first-generation Echo Show 5 (H23K37, codename `checkers`) began on Amazon Fire OS 6575.1, build NS65751/8851. Its last recorded operating system is LineageOS Kiosk Satellite Edition 2026.11.2. The migration replaced the stock Alexa home experience. This record follows the backups, software changes and checks along the way.

## November 25, 2026 · Unlock, recovery and preservation

The device used Roger Ortiz's amonet work for its bootloader unlock. When the first full backup session began, the Echo was already unlocked and running Team Win Recovery Project (TWRP), so the backup shows the device after the unlock, not as it left the factory.

Before replacing Fire OS, the project used TWRP to read the storage layout, boot and system images, device-specific partitions, and a file-level copy of accessible data. The captures went to the Windows host. The backup record reports matching device-side and host-side SHA-256 hashes, followed by an independent host recheck of **20 out of 20 items**. The recorded total was **16.99 GB**.

The archive preserves the Fire OS installation as it existed **after the unlock**. It includes the stock OS boot and system images and the then-current state of the recovery and boot-chain partitions. The original on-device preloader, TEE1, crash-data partition and stock recovery had already been replaced. The protected replay-resistant storage (RPMB) contents were unavailable. There is no verified snapshot of the complete factory-locked device.

## November 25–26 · First LineageOS installation

With the Fire OS backup verified, the `checkers` build of LineageOS 18.1 v0.9 went on through TWRP. The installation package's SHA-256 was checked, the installed boot image matched the package, and the monitored protected partitions kept their pre-install hashes. Android booted successfully without the optional Google Apps package.

On v0.9 I collected a performance baseline and tested reversible changes. Seven packages were disabled and the animation scales were set to 0.5×. Two other package changes were reverted after testing. The matched post-change benchmark was never finished, so there's no whole-system speedup figure. These observations describe the v0.9 installation.

## November 26 · Migration to Kiosk Satellite Edition

Before the second OS change, I captured a separate **7.29 GiB** backup of LineageOS v0.9 and verified **18 out of 18 items** at creation. That gave a way back to v0.9, alongside the earlier Fire OS archive.

I checked the Kiosk Satellite package on the device, installed the first-generation Echo Show 5 release through TWRP, and confirmed it booted into Android 11. The installed boot image matched the release and the monitored protected partitions retained their hashes. Rebooting into TWRP and back to Android confirmed that recovery was still reachable.

The **Kiosk Satellite Edition ROM** is installed. The optional **Kiosk Satellite app** was left out, and Trebuchet remained the Home launcher. A short baseline was collected on the new ROM. Full physical hardware validation remained pending.

## November 27 · Space Black Custom Launcher

Launcher design is a follow-on project for the cleaned-up device. The Home and component sheets explore four typefaces at native resolution. The timer, alarm and settings examples use sample data. The next design milestone is to collect the owner's reference images, select a type direction and approve a polished Home screen. Native Android implementation and on-device comparison follow design approval. [Design decisions and preview inventory](../DESIGN.md)

## November 28 · Space Black on the device

Space Black 0.1.0 was installed over adb after the target was checked (one attached device reporting `checkers`). It was set as the Home app, and its notification, Do Not Disturb, usage, system-settings, accessibility and keyboard permissions were granted and read back over adb. Pressing Home opened Space Black, and the Android runtime log showed no crashes. With the owner's approval, Trebuchet and the stock keyboard were then disabled but left installed, so Space Black is the only Home app and keyboard. Both can be restored over adb. [Install, permissions and rollback](../spaceblack/launcher/README.md#install-on-the-echo)

Edge swipes still brought Android's status and navigation bars back over Space Black for a few seconds. Before changing the system partition, I took the first backup of the Kiosk Satellite installation from TWRP: **7.29 GiB**, with device-side and host-side SHA-256 hashes matching for **18 out of 18** partition images, plus a file-level copy of /data, all rechecked on the host (**19 out of 19 items**). A small framework overlay was then added to the product overlays and switched on. It removes the navigation bar and gives the status bar zero height. After a reboot, swipes from the top and bottom edges showed only Space Black, the notification shade no longer opened, and nothing crashed. SystemUI still runs underneath, and the overlay can be switched off over adb. [System bars overlay](../spaceblack/system-overlay/README.md)

Later that day Space Black 0.1.1 replaced 0.1.0. Every control now gives tap feedback. The Echo has no vibration motor, so the feedback is a soft tick that can be turned off. Other apps, which had lost Android's navigation bar, got it back, restyled with Space Black's icons at Space Black's positions, so apps such as Settings and Magisk end above it. Space Black was installed as a system app and became Android's recents provider, so the bar's Multitask button opens Space Black's Recent Apps; this held after a cold boot. A system Home press now always returns to the clock, and the Quick Controls percent labels fit. Settings were carried over and every permission was granted again. Twelve on-device screens were then compared with the approved previews. [Changes in 0.1.1](../spaceblack/launcher/README.md#changes-in-011) · [Device comparison](../spaceblack/design/device-comparison.md)

The owner then turned on Developer options and Rooted debugging on the Echo. `adb root` now gives a root shell (uid 0), so system changes no longer need a trip to TWRP. Magisk 31.1 was then installed for app root. The download matched the SHA-256 published on GitHub and was signed by its developer. Before the boot partition was changed, it was checked against the morning's verified backup and matched. Magisk patched the boot image on the device, the patched image was written and read back, and the Echo booted normally with Space Black, the bar overlay and every other setting intact. Apps now ask for root and the owner approves each one in Magisk. [Root and Magisk](root-magisk.md)

A swipe from the bottom edge still brought Android's navigation bar over Space Black for under a second, which showed two rows over the app drawer. The window manager's swipe detector turned out to read the status bar height from resources that only contain static overlays, so it never saw the 0dp value and kept a 29 px edge zone. A small static framework overlay now sets that value too. After a verified backup it was installed from TWRP, and frame-by-frame recordings showed no Android bar for swipes from any point in the old zone, while apps kept their bar. [Gesture overlay](../spaceblack/gesture-overlay/README.md)

The owner then chose one native navigation bar for the whole system, Space Black's screens included. SystemUI was patched, not replaced. A small helper attached to its navigation bar view gives the bar Space Black's brushed texture in apps, its press effect, its tap tick and a highlight for the current screen. The helper also places the buttons at Space Black's row height over Space Black and lower in apps, and lets only the buttons take touches. The patched SystemUI is signed with the public AOSP platform test key this build already uses. Space Black 0.1.2 dropped its own row and shows the native bar on its pages. Before the change, the original SystemUI was saved on the Mac and on the Echo. On the Echo the bar worked in Space Black and in Settings, Multitask opened Space Black's Recent Apps from both, the bar stayed off the clock and Quick Controls, and it came back styled after SystemUI was restarted. [SystemUI patch](../spaceblack/systemui-patch/README.md)

On 2026-11-29 Space Black 0.1.3 and updated SystemUI, bar-icon and framework overlays went on, one system file at a time, each with the file it replaced saved on the Mac first and the Echo rebooting cleanly every time. Back, Home and Multitask now play Android's click with Space Black's tick, like every other button. The bar's icons are larger and sit at the same height everywhere, and apps now give up 72 px instead of 60 so their content ends where Space Black's panels do, with the bar centred below. In apps the bar shows each app's own colour, as stock Android does. Space Black now hides the bar on its clock and overlays through the SystemUI patch instead of through Android, so the gesture overlay was removed. Edge swipes still bring nothing up over Space Black, and full-screen apps get back Android's swipe up to show the bar, which I confirmed with a throwaway full-screen test app.

On the launcher side:

- The swipe up to the app drawer moves the clock, drawer and bar together.
- Recent Apps remembers closed apps.
- Every app icon sits in Space Black's rounded square, with new Alarms, Timer and Launcher icons.
- The ticker uses brighter colours for gains and losses.
- AM/PM is gone from the Home clock.
- Every page and panel shares the drawer's spacing and solid panels.
- Alarms, Timer and Launcher fill the screen like regular apps.

Space Black 0.1.4 then added wheels to set any timer duration, and 0.1.5 fixed the side pages covering the clock after a restart and controls that blended into the new solid backgrounds. [Changes in 0.1.3](../spaceblack/launcher/README.md#changes-in-013) · [SystemUI patch](../spaceblack/systemui-patch/README.md) · [Gesture overlay](../spaceblack/gesture-overlay/README.md)

## November 30 · Launcher efficiency

Space Black 0.1.6 was installed over the existing launcher and verified as Home and keyboard. In matched 30-second clock samples, CPU use across all cores fell from 13.8% to 7.2% with the ticker enabled. Quick Controls showed shorter frame times in the matched run; the drawer still had an occasional hitch returning Home. The previous APK is preserved locally.

Space Black 0.1.7 reduced the long frames seen when tapping the native Home button in the drawer. Across two ten-cycle runs on the Echo, the 99th-percentile return frame fell from 48 ms on 0.1.6 to 27 and 24 ms. Occasional longer frames remained. Opening the drawer had more variable timings after installation. Returning from Android Settings also restored the clock and ticker.

Space Black 0.1.8 displays the latest Android task snapshot in Recent Apps. A systemless static overlay assigns Space Black the framework Recents role. The Settings card updated from Display to Sound, and tapping it returned to the same Sound task.

Space Black 0.1.10 fixed the navigation buttons sometimes staying on the clock after Recent Apps and the clock flashing through the drawer-to-Recents transition. Both paths were checked on the Echo, including a frame comparison of the transition.

Space Black 0.1.11 fixed a pending one-time snooze being canceled when saving a different alarm. Android 11 regression tests cover saving, rescheduling and deletion. On the Echo, twelve Weather visits added zero launcher views, down from 504 on 0.1.10. Separate tests verified that Markets and Notifications also release their page listeners.

Space Black 0.1.12 fixed 20 issues from a code audit, and the patched SystemUI now accepts bar state only from Space Black. On the Echo, the drawer's slowest opening frame after returning from an app fell from 105–117 ms to 23–28 ms, and drawer page swipes work when they start on an icon. A bar-state broadcast from another sender was rejected and left the bar unchanged.

The display is now fixed in landscape. Portrait-only screens open as a narrow centred column, except one music app's full-screen player, which an Xposed module (App Settings Reborn on the Vector framework, through Magisk's Zygisk) keeps full screen in landscape.

## December · App layouts and Space Black 0.1.29

On December 1, Space Black 0.1.13 and its SystemUI update were installed. After reboot the system mount was read-only and the native square and circle buttons opened Recent Apps from the drawer and returned to Home, where the navigation hit region was empty.

On December 2, the native app layout policy was enabled. The portrait-only test activity went from 240 to 960 pixels wide and selected its tablet resources. Per-app stock and landscape-only modes were verified. Home, keyboard, navigation insets and physical display density retained their existing configuration. [App layout policy](../spaceblack/app-layout/README.md)

Space Black 0.1.15 and its matching SystemUI patch passed post-reboot checks. The USB idle module sets a two-second root-hub autosuspend delay to avoid repeated wakeups. The 32-bit ARM build of Cromite 153.0.8010.37 opened on this Android 11 installation. [USB idle module](../spaceblack/usb-idle/README.md) · [Cromite](https://github.com/uazo/cromite)

Between December 2 and 5, Space Black went from 0.1.16 to 0.1.29, and I installed and checked each version on the Echo. Apps can now pin shortcuts to the drawer, and YouTube is pinned from Cromite, where it opens without an address bar or tabs. Spotify opens to its Home screen from the drawer. The keyboard shrank from 320 to 244 px tall and got a key that hides it. Volume follows the speaker's real steps, and the clock, timers and ticker only update while they're visible or due. Moving app discovery and icon rendering off the UI thread cut the slowest first drawer frame from about 310 ms to about 110 ms. [Changes in 0.1.16 to 0.1.29](../spaceblack/launcher/README.md#changes-in-0116-to-0129)

On December 3, a small Magisk module started lowering the Wi-Fi Direct driver's log level from `0x0f` to `0x0d` after each boot. Errors, state changes and events are still logged; warnings aren't. [Wi-Fi Direct logging module](../spaceblack/wifi-p2p-logging/)

On December 5, the app layout patch gave Spotify's full-screen Now Playing screen 160 dpi, while Spotify Home and the display stayed at 195 dpi. The Spotify compact controls overlay then tightened the player: the distance from the seek bar to the centre of the play button fell from 69 to 57 px. [Spotify compact controls](../spaceblack/spotify-controls-overlay/README.md)

On December 7, Bloomberg's main screen got the `news-compact` mode (160 dpi with tablet resources) so it shows more stories, and MSN got an overlay that puts each story's thumbnail beside its headline. Both went on with one reboot. Their post-boot check was saved on the Echo and still needs reviewing. [App-specific modes](../spaceblack/app-layout/README.md#app-specific-modes) · [MSN story cards](../spaceblack/msn-cards-overlay/README.md)

## Credits

- Roger Ortiz (R0rt1z2) and the amonet contributors provided the unlock work used on this device. [Roger Ortiz](https://github.com/R0rt1z2)
- Team Win develops TWRP, the recovery used for preservation, OS installation and the recovery check. [Team Win](https://twrp.me/about/)
- The LineageOS project provides the Android distribution. Roger Ortiz and the amazon-oss contributors published the Echo Show 5 port used for the first installation. [LineageOS](https://lineageos.org/) · [checkers v0.9 release](https://github.com/amazon-oss/releases/releases/tag/lineage-18.1-checkers-v0.9)
- jxlarrea and the Kiosk Satellite contributors maintain the edition installed in the second migration. [Echo Show 5 Kiosk Satellite Edition 2026.11.2](https://github.com/jxlarrea/lineageos-echo-kiosk-satellite/releases/tag/checkers-2026.11.2)
