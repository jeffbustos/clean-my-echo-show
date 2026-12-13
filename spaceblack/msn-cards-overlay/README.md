# MSN landscape story cards

A mutable resource overlay for the Microsoft Start (MSN) news app, `com.microsoft.amp.apps.bingnews`. In landscape, each story card puts its thumbnail (200 × 112 dp) beside the headline and summary instead of above them, so more stories fit on the Echo's 480-pixel-tall display.

## Why the layout isn't in this repository

The overlay replaces the app's `sapphire_native_feed_card_content` layout for landscape, and that layout is Microsoft's. The repository holds only [`make.py`](make.py), which reads the layout from your own copy of the app and changes the thumbnail, headline, summary and source-line positions. The generated layout stays in `build/`, which is never committed.

## Build

You need the app's APK, the Echo's `framework-res.apk`, JDK 17, Python 3, the Android SDK (build-tools 34.0.0, platform android-34) and [apktool](https://apktool.org) 3.0.3. Set `APKTOOL` if apktool isn't at `~/SpaceBlack/tools/apktool/apktool_3.0.3.jar`.

```bash
adb pull "$(adb shell pm path com.microsoft.amp.apps.bingnews | head -1 | cut -d: -f2)" msn.apk
adb pull /system/framework/framework-res.apk
spaceblack/msn-cards-overlay/build.sh msn.apk framework-res.apk   # writes build/MSNCards.apk
```

The overlay was made for MSN 34.5.441119005. The build is reproducible: from that version it produces SHA-256 `0ba607a8…dec1be711`, the same as the build made on 2026-12-07. An app update can change the layout. If the parts `make.py` moves are gone, it stops with an error instead of producing a broken overlay; rebuild after each MSN update either way.

## Install (systemless, as a Magisk module)

As adb root:

```bash
adb root
M=/data/adb/modules/echo_msn_cards
D=$M/system/product/overlay/MSNCards
adb shell "mkdir -p $D"
adb push spaceblack/msn-cards-overlay/module.prop $M/module.prop
adb push spaceblack/msn-cards-overlay/build/MSNCards.apk $D/MSNCards.apk
adb shell "chmod 644 $M/module.prop $D/MSNCards.apk && sync"
adb reboot
```

After the reboot, enable it once, then open MSN and check that the thumbnails sit beside the headlines:

```bash
adb shell cmd overlay enable --user 0 dev.spaceblack.msn.landscapecards
```

## Roll back

```bash
adb shell cmd overlay disable --user 0 dev.spaceblack.msn.landscapecards
```

To remove it completely, remove the module in Magisk → Modules, or `adb shell touch /data/adb/modules/echo_msn_cards/remove` and reboot.
