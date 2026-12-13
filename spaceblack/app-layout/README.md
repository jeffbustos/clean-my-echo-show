# Echo Show application layout policy

This module targets the first-generation Echo Show 5 running Kiosk Satellite 2026.11.2. Android WindowManager applies the policy during activity creation and configuration. The Magisk module mounts the patched services.jar and a properties file over their system paths. The policy adds no resident process, polling loop or application hook.

Third-party activities default to landscape. In fullscreen, WindowManager bypasses fixed-aspect and fixed-orientation compatibility bounds for those activities. On a landscape parent at least 600 dp wide, the default mode advertises the sw600dp resource qualifier. The actual width, height, density, font scale and system insets remain the display's values. Apps supply their own alternate resources and may lay themselves out independently of Android resource qualifiers.

## Per-app settings

Use a rooted shell on the target. For example, to keep TradingView full-width in landscape with its usual resource qualifiers:

```sh
setprop persist.sys.echo.layout.com.tradingview.tradingviewapp landscape
am force-stop com.tradingview.tradingviewapp
```

Reopen the app. Use `stock` to honor its manifest and runtime orientation requests under the existing display lock, `tablet` to explicitly prefer its tablet resources, or `news-compact` (below). Clearing the property restores the package's configured default. Defaults live in echo-app-layout.properties and are read once when system_server initializes the policy. System apps, updated system apps, and Space Black are exempt. Magisk and App Settings Reborn use stock mode by default.

## App-specific modes

**Spotify's player.** With Spotify in `landscape` mode, the fullscreen `NowPlayingActivity` alone receives 160 dpi with rescaled dp qualifiers, while the physical window and system insets keep their native bounds. Other Spotify activities use the normal landscape policy. [`../spotify-controls-overlay`](../spotify-controls-overlay/README.md) then tightens the player's spacing at that size.

**News apps (`news-compact`).** Bloomberg's `MainActivity` receives 160 dpi with rescaled dp qualifiers and the sw600dp tablet resources, so its home screen shows more stories; the physical window and system insets keep their native bounds. The package's other activities, and any other package set to `news-compact`, use `tablet` mode. Made for Bloomberg 6.72.0. To turn it on:

```sh
setprop persist.sys.echo.layout.com.bloomberg.android.plus news-compact
am force-stop com.bloomberg.android.plus
```

## Rebuilding and rollback

Build with `bash build.sh /absolute/path/to/stock/services.jar /absolute/path/to/output.jar`. The builder checks the stock JAR's SHA-256 before making any change. Use the matching ROM and source for any subsequent OS upgrade.

To undo the framework change, disable the echo_app_layout module in Magisk and reboot. A rooted recovery can also create /data/adb/modules/echo_app_layout/disable before booting Android. The pre-install rotation settings were user rotation free at rotation 0 and fixed-to-user-rotation enabled. To restore that rotation behavior, run `wm set-user-rotation free` and `wm set-fix-to-user-rotation enabled`.
