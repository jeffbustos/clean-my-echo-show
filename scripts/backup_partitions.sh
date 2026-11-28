#!/bin/bash
# backup_partitions.sh: macOS/Linux port of backup_partitions.ps1.
# Raw-images every eMMC area of the Echo Show 5 (checkers) from TWRP over adb and verifies each
# image: the size must match sysfs, and the device-side and host-side SHA-256 must match. Then it
# takes a file-level tar of /data.
#
# Usage (from the project folder, with the device booted into TWRP):
#   scripts/backup_partitions.sh [--label kiosk_satellite] [--full-disk] [--skip-data-tar]
#
# Output: backups/<timestamp>_<label>/{raw,meta,files}/, manifest.csv, SHA256SUMS; log in logs/.
# backups/ and logs/ are gitignored. They hold device identifiers, so never publish them.
set -u
LABEL=kiosk_satellite; FULL_DISK=0; DATA_TAR=1
while [ $# -gt 0 ]; do
  case "$1" in
    --label) LABEL="$2"; shift 2 ;;
    --full-disk) FULL_DISK=1; shift ;;
    --skip-data-tar) DATA_TAR=0; shift ;;
    *) echo "unknown option: $1" >&2; exit 64 ;;
  esac
done

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ADB="${ADB:-$(command -v adb || echo "$HOME/Library/Android/sdk/platform-tools/adb")}"
TS="$(date +%Y%m%d_%H%M%S)"
OUT="$ROOT/backups/${TS}_${LABEL}"
RAW="$OUT/raw"; META="$OUT/meta"; FILES="$OUT/files"
mkdir -p "$RAW" "$META" "$FILES" "$ROOT/logs"
LOG="$ROOT/logs/backup_${TS}.log"

log() { local l="[$(date '+%Y-%m-%d %H:%M:%S')] $*"; echo "$l"; echo "$l" >> "$LOG"; }
ash() { "$ADB" shell "$1" | tr -d '\r'; }
hsha() { shasum -a 256 "$1" | cut -d' ' -f1; }
fsize() { stat -f %z "$1" 2>/dev/null || stat -c %s "$1"; }

log "=== Backup start -> $OUT"
STATE="$("$ADB" get-state 2>/dev/null | tr -d '\r')"
if [ "$STATE" != recovery ]; then log "ERROR: device state is '$STATE' (expected 'recovery' = TWRP). Aborting."; exit 1; fi
log "Device is in $STATE"
"$ADB" push "$ROOT/scripts/device/dump.sh" /tmp/dump.sh >/dev/null
"$ADB" push "$ROOT/scripts/device/tar_data.sh" /tmp/tar_data.sh >/dev/null

# ---- Metadata
log 'Saving metadata (props, partition table, GPT backup, eMMC ids)'
ash 'getprop' > "$META/getprop.txt"
ash 'cat /proc/partitions' > "$META/proc_partitions.txt"
ash 'ls -l /dev/block/by-name/' > "$META/by-name_twrp.txt"
ash 'for d in /sys/class/block/mmcblk0*; do echo $(basename $d) $(cat $d/size) $(grep PARTNAME $d/uevent); done' > "$META/sysfs_partitions.txt"
ash 'sgdisk --print /dev/block/mmcblk0' > "$META/gpt_print.txt"
ash 'sgdisk --backup=/tmp/gpt_mmcblk0.sgdisk /dev/block/mmcblk0' >/dev/null
"$ADB" pull /tmp/gpt_mmcblk0.sgdisk "$META/gpt_mmcblk0.sgdisk" >/dev/null
ash 'for f in name cid csd manfid date; do echo $f=$(cat /sys/block/mmcblk0/device/$f); done' > "$META/emmc_ids.txt"
ash 'cat /proc/cpuinfo; cat /proc/version; cat /proc/cmdline' > "$META/kernel_cpu.txt"
ash 'cat /proc/mounts' > "$META/mounts_before.txt"

# ---- Unmount so raw images are consistent
log 'Unmounting /sdcard /data /cache /persist /system /vendor /product for consistent raw images'
M="$(ash 'for m in /sdcard /data /cache /persist /system_root /system /vendor /product; do umount $m 2>/dev/null; done; grep mmcblk0 /proc/mounts')"
if [ -n "$M" ]; then log "  still mounted (images of these may be slightly inconsistent): $M"; else log '  no eMMC partitions mounted'; fi

# ---- Targets: "order dev partname file bytes"
TARGETS="$(mktemp)"
for n in $(ash 'ls /sys/class/block' | grep -E '^mmcblk0(p[0-9]+|boot[01])$'); do
  sectors="$(ash "cat /sys/class/block/$n/size")"
  pn="$(ash "cat /sys/class/block/$n/uevent" | sed -n 's/^PARTNAME=//p')"
  case "$n" in
    *p[0-9]*) idx="${n##*p}"; file="$(printf 'p%02d_%s.img' "$idx" "$pn")"; order=$((10 + idx)) ;;
    mmcblk0boot0) file=boot0_preloader.img; order=0 ;;
    *) file=boot1.img; order=1 ;;
  esac
  echo "$order /dev/block/$n ${pn:--} $file $((sectors * 512))" >> "$TARGETS"
done
if [ "$FULL_DISK" = 1 ]; then
  sectors="$(ash 'cat /sys/class/block/mmcblk0/size')"
  echo "999 /dev/block/mmcblk0 FULL_EMMC_USER_AREA mmcblk0_full_user_area.img $((sectors * 512))" >> "$TARGETS"
fi
sort -n -o "$TARGETS" "$TARGETS"
log "$(wc -l < "$TARGETS" | tr -d ' ') targets, $(awk '{s+=$5} END {printf "%.2f", s/1073741824}' "$TARGETS") GiB total"

# ---- Dump + verify
echo '"File","Device","PartName","ExpectedBytes","ActualBytes","DeviceSHA256","HostSHA256","Status"' > "$OUT/manifest.csv"
: > "$OUT/SHA256SUMS"
PROBLEMS=0; ITEMS=0
while read -r order dev pn file bytes; do
  dst="$RAW/$file"; status=NOT_RUN
  for attempt in 1 2; do
    log "Dumping $dev [$pn] $bytes bytes -> raw/$file (attempt $attempt)"
    start=$(date +%s)
    "$ADB" exec-out sh /tmp/dump.sh "$dev" > "$dst" 2>>"$LOG" < /dev/null
    secs=$(( $(date +%s) - start )); [ "$secs" -gt 0 ] || secs=1
    actual="$(fsize "$dst")"; hs="$(hsha "$dst")"
    ds="$("$ADB" shell "sha256sum $dev" < /dev/null | tr -d '\r' | cut -d' ' -f1)"
    if [ "$actual" != "$bytes" ]; then status=SIZE_MISMATCH
    elif [ "$hs" != "$ds" ]; then status=HASH_MISMATCH
    else status=OK; fi
    log "  $status: $actual/$bytes bytes, host sha256 $hs, device sha256 $ds, $((actual / 1048576 / secs)) MB/s"
    [ "$status" = OK ] && break
  done
  ITEMS=$((ITEMS + 1)); [ "$status" = OK ] || { PROBLEMS=$((PROBLEMS + 1)); log "  PROBLEM: raw/$file $status"; }
  echo "\"raw/$file\",\"$dev\",\"$pn\",\"$bytes\",\"$actual\",\"$ds\",\"$hs\",\"$status\"" >> "$OUT/manifest.csv"
  echo "$hs *raw/$file" >> "$OUT/SHA256SUMS"
done < "$TARGETS"
rm -f "$TARGETS"

# ---- File-level /data
if [ "$DATA_TAR" = 1 ]; then
  log 'Remounting /data and /cache for file-level backup'
  ash 'mount /data 2>/dev/null || mount -t ext4 /dev/block/by-name/userdata /data; mount /cache 2>/dev/null; grep mmcblk0 /proc/mounts' | while read -r l; do log "  $l"; done
  log 'Streaming tar of /data -> files/data.tar'
  "$ADB" exec-out sh /tmp/tar_data.sh > "$FILES/data.tar" < /dev/null
  "$ADB" pull /tmp/tar_data.err "$FILES/data.tar.stderr.txt" >/dev/null
  "$ADB" pull /tmp/data_filelist.txt "$FILES/data_filelist.txt" >/dev/null
  tsz="$(fsize "$FILES/data.tar")"; tsha="$(hsha "$FILES/data.tar")"
  log "  data.tar $tsz bytes sha256 $tsha"
  echo "\"files/data.tar\",\"/data (file-level)\",\"userdata-files\",\"\",\"$tsz\",\"\",\"$tsha\",\"HOST_HASH_ONLY\"" >> "$OUT/manifest.csv"
  echo "$tsha *files/data.tar" >> "$OUT/SHA256SUMS"
  ITEMS=$((ITEMS + 1))
fi

log "=== Backup finished: $ITEMS items, $PROBLEMS problems. Folder: $OUT"
echo "$OUT" > "$ROOT/logs/latest_backup.txt"
[ "$PROBLEMS" = 0 ]
