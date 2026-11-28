# Root and Magisk

The Echo has two kinds of root (DESIGN.md O-07):

- **adb root.** Developer options → Rooted debugging is on, so `adb root` restarts adb as root (uid 0). Run it again after every reboot.
- **App root.** Magisk 31.1 is patched into the boot partition. When an app asks for root, Magisk shows a prompt on the Echo; approve or deny it there. Approved apps are listed in Magisk → Superuser.

## How it was installed (2026-11-28)

1. Downloaded `Magisk-v31.1.apk` from the official release page (github.com/topjohnwu/Magisk, v31.1). Checked its SHA-256 against the digest GitHub publishes, and checked that it's signed by the developer (CN=John Wu).
2. Confirmed the boot partition (`/dev/block/mmcblk0p9`, by-name `boot`) still matched the verified Kiosk Satellite backup from the same morning.
3. Installed the Magisk app. As adb root, ran Magisk's own `boot_patch.sh` with its armeabi-v7a binaries on a copy of the boot image (header v0, gzip kernel and ramdisk). The device-tree patch step reports "Failed to patch" on this device; that step is optional and changes nothing here.
4. Wrote the patched image with `dd` and read it back by hash, then rebooted.
5. Magisk's daemon reported "Magisk environment incomplete" because `/data/adb/magisk` was empty (the app normally fills it on first launch). Copied the same binaries (`busybox`, `magisk`, `magiskboot`, `magiskinit`, `magiskpolicy`, `init-ld`) and scripts from the APK into `/data/adb/magisk` (root-owned, 0755, `restorecon`) and rebooted. Magisk then ran all boot stages, and its app reports 31.1 installed (Ramdisk: Yes, Zygisk off).

The APK, the patched boot image and the hashes stay local in `~/SpaceBlack/magisk/`, never in Git.

## Check

```bash
adb shell 'su -c id'          # prompts on the Echo; uid=0 after you approve
adb shell ps -A | grep magiskd
```

## Roll back

Magisk → Uninstall Magisk → Restore Images puts the original boot image back. Or, as adb root, write the verified backup:

```bash
adb push backups/<kiosk-satellite-backup>/raw/p09_boot.img /data/local/tmp/boot.img
adb shell 'dd if=/data/local/tmp/boot.img of=/dev/block/mmcblk0p9 bs=1M && sync && sha256sum /dev/block/mmcblk0p9'
adb reboot
```

If the Echo ever fails to boot, it still reaches TWRP, where the same image can be written back.

A Kiosk Satellite update replaces the boot image and removes Magisk. Patch the new boot image the same way afterwards.
