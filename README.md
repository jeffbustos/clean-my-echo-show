# Clean My Echo Show

I wanted to keep using my 2019 Amazon Echo Show 5 and choose what runs on its screen. This is my record of replacing the stock Fire OS and Alexa home experience, testing which extra Android services I could disable, and keeping backups along the way.

**Where it stands:** My first-generation Show 5 (H23K37, codename `checkers`) boots LineageOS Kiosk Satellite Edition 2026.11.2, based on Android 11. Space Black 0.1.29 handles Home and the keyboard. Trebuchet is available as a fallback. I left the optional Kiosk Satellite app off the device.

## How I cleaned it up

1. **Preserved Fire OS before replacing it.** The Echo was already unlocked with Roger Ortiz’s amonet and running TWRP when the full backup began. I kept the Fire OS images and accessible data on my Windows PC and verified all 20 backup items. The backup reflects the device after the unlock.
2. **Replaced the Amazon home experience.** I installed LineageOS 18.1 v0.9 through TWRP and booted it without the optional Google Apps bundle. That removed the stock Alexa interface along with Fire OS.
3. **Tested what I could turn off.** On v0.9, I disabled seven Android packages, including print services, system tracing and SMS push. I re-enabled the print spooler after disabling it caused stalls during boot. I also restored the secure-element service because disabling it had no useful effect. The comparison benchmark was incomplete, so I don’t claim a measured speedup.
4. **Moved to Kiosk Satellite Edition.** I backed up v0.9, verified all 18 items, then installed the Kiosk Satellite Edition ROM. I checked that Android booted and that I could still enter TWRP and return to Android. The package tests above describe the earlier v0.9 installation.

The dated history covers what the backups preserved, what had already changed before capture, how each migration was checked, and who built the tools and ROMs. [Device history and upstream credits](docs/device-history.md)

## Tools and records

The repository includes the Windows and Android scripts used for inventory, backup verification, diagnostics and performance comparisons. Device backups, firmware images, credentials and individual test records stay local. The Windows scripts expect Android Platform-Tools under `tools/platform-tools/`. Read each script header before running it, as some scripts change settings, reboot the device or restore partitions. [Project scripts](scripts/)

## Follow-on project · Space Black Custom Launcher

I’m building a custom Home screen for the cleaned-up Echo. Every approved screen has a preview at the display’s native 960 × 480, with sample data, next to its editable design source.

The first native launcher build (0.1.0) has the Home screen, an app drawer, Now Playing, Smart Home, Quick Controls, alarms, a timer, weather and market dashboards, notifications, an always-on clock and a custom keyboard. It compiles, passes automated screen tests, and has been the Echo's Home screen and keyboard since November 28. Trebuchet and the stock keyboard stay installed but disabled, and I can restore them over adb.

A small system overlay removes Android's status bar. A patched SystemUI gives the whole system one navigation bar in Space Black's style, which takes on each app's own colour inside apps. Edge swipes over Space Black only reach Space Black, and full-screen apps keep Android's swipe up to show the bar. Version 0.1.29 is installed on the Echo (its APK and earlier ones are on the GitHub Releases page), and the Echo has root through Magisk.

A framework patch and two small overlays fit some apps to the landscape screen: Spotify's player is drawn at a smaller scale with tighter controls, Bloomberg's main screen shows more stories, and MSN puts story thumbnails beside the headlines.

[System bars overlay](spaceblack/system-overlay/README.md) · [SystemUI patch](spaceblack/systemui-patch/README.md) · [Root and Magisk](docs/root-magisk.md) · [App layouts](spaceblack/app-layout/README.md) · [Screen previews](spaceblack/design/previews/screens/) · [Launcher build and install](spaceblack/launcher/README.md) · [Design decisions](DESIGN.md)

## How it was built

I set the goals, approved each design and system change, and checked the results on the Echo. Claude Code and ChatGPT did much of the research, scripting and launcher code under my direction. [DESIGN.md](DESIGN.md) records the design decisions.

## Credits and ownership

The tools and ROMs this project relies on, including amonet, TWRP and LineageOS, belong to their authors and are credited in [Device history and upstream credits](docs/device-history.md). The fonts bundled with Space Black keep their SIL Open Font License files beside them.

All other code in this repository is © Jefferson Bustos, all rights reserved. It is public for review and portfolio purposes. No open-source license is granted.
