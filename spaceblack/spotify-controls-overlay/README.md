# Spotify compact playback controls

A mutable, code-free resource overlay for Spotify. It tightens the spacing on Spotify's Now Playing screen so the artwork, title, seek bar and playback controls fit together on the Echo's 480-pixel-tall landscape display.

## What it changes

The values sit in `res/values-w950dp-land`. On the Echo, only Spotify's Now Playing screen is that wide: [`../app-layout`](../app-layout/README.md) gives it 160 dpi, which makes the 960-pixel display 960 dp wide. At the Echo's normal density the display is about 790 dp wide, so the overlay leaves Spotify's other screens alone.

| Resource (Spotify) | Value |
|---|---|
| `seekbar_padding_top` | 20dp |
| `seekbar_padding_bottom` | 2dp |
| `player_controls_bottom_margin` | 16dp |
| `footer_top_padding` | 2dp |
| `footer_bottom_padding` | 2dp |
| `peek_height` | 8dp |

The names are Spotify's own resource names; a Spotify update that renames them makes the overlay do nothing rather than break the app.

## Build

```bash
spaceblack/spotify-controls-overlay/build.sh   # writes build/CompactControls.apk and prints its SHA-256
```

The build is reproducible: version 1.2, built on 2026-12-05, has SHA-256 `0101f82d…26ca686c`, the same as a fresh build.

## Install (systemless, as a Magisk module)

As adb root:

```bash
adb root
M=/data/adb/modules/spotify_compact_controls
D=$M/system/product/overlay/SpotifyCompactControls
adb shell "mkdir -p $D"
adb push spaceblack/spotify-controls-overlay/module.prop $M/module.prop
adb push spaceblack/spotify-controls-overlay/build/CompactControls.apk $D/CompactControls.apk
adb shell "chmod 644 $M/module.prop $D/CompactControls.apk && sync"
adb reboot
```

After the reboot, enable it once:

```bash
adb shell cmd overlay enable --user 0 dev.spaceblack.spotify.compactcontrols
adb shell cmd overlay dump dev.spaceblack.spotify.compactcontrols   # mState: STATE_ENABLED
```

## Roll back

```bash
adb shell cmd overlay disable --user 0 dev.spaceblack.spotify.compactcontrols
```

To remove it completely, remove the module in Magisk → Modules, or `adb shell touch /data/adb/modules/spotify_compact_controls/remove` and reboot.
