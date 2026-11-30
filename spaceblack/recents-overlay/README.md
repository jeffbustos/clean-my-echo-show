# Space Black Recents overlay

A static resource overlay for the Android framework that names Space Black as Android's Recents component (DESIGN.md O-06). It's what lets Space Black 0.1.8 and later show real task previews in Recent Apps.

## Why it's needed

[`../system-overlay`](../system-overlay/README.md) already sets `config_recentsComponentName`, and SystemUI reads that, so the Multitask button reaches Space Black (`RecentsProxyService`). The activity task manager reads the same value once, from the system context's resources, which only contain static overlays loaded at boot. It never saw the mutable overlay's value, so it didn't treat Space Black as the Recents component. Only that component may read other apps' recent tasks and their snapshots (`getRecentTasks`, `IActivityTaskManager.getTaskSnapshot`). This overlay sets the value again where the task manager sees it. It's the same issue [`../gesture-overlay`](../gesture-overlay/README.md) solved for edge swipes.

Without it, Space Black still works: the Multitask button still opens Recent Apps, and the cards show app icons instead of previews.

## What it changes

| Resource (framework-res) | Value | Effect |
|---|---|---|
| `config_recentsComponentName` | `dev.spaceblack.launcher/dev.spaceblack.launcher.MainActivity` | The activity task manager treats Space Black as the Recents component, so it can list recent tasks and read their snapshots |

Static (`isStatic="true"`, priority 10), code-free, signed with the local debug key, like the other overlays.

## Build

```bash
spaceblack/recents-overlay/build.sh   # writes build/SpaceBlackRecents.apk and prints its SHA-256
```

The build is reproducible: the copy installed on 2026-11-30 has SHA-256 `e48b8900…d737b5e6`, the same as a fresh build.

## Install (systemless, as a Magisk module)

It's installed as a Magisk module rather than written into `/product`, so the system partition stays unchanged and Magisk mounts the overlay at boot. As adb root:

```bash
adb root
M=/data/adb/modules/spaceblack_recents
D=$M/system/product/overlay/SpaceBlackRecents
adb shell "mkdir -p $D"
adb push spaceblack/recents-overlay/module.prop $M/module.prop
adb push spaceblack/recents-overlay/build/SpaceBlackRecents.apk $D/SpaceBlackRecents.apk
adb shell "chmod 644 $M/module.prop $D/SpaceBlackRecents.apk && sync"
adb reboot
```

Magisk lists it under Modules as "Space Black native Recents provider".

## Verify

```bash
adb shell ls /product/overlay/SpaceBlackRecents             # SpaceBlackRecents.apk, mounted by Magisk
adb shell dumpsys overlay | grep -A1 dev.spaceblack.overlay.recents   # state: enabled (static)
adb logcat -d | grep SbRecents                              # no "Snapshot unavailable" for apps that have a task
```

Checked on the Echo on 2026-11-30: Recent Apps showed the Settings task's live snapshot, the card updated from Display to Sound after Settings changed page, and tapping the card returned to the same Sound task.

## Roll back

Remove the module in Magisk → Modules, or as adb root:

```bash
adb shell touch /data/adb/modules/spaceblack_recents/remove
adb reboot
```

Recent Apps then falls back to app icons. Nothing on the system partition needs restoring.
