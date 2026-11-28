#!/sbin/sh
# Read-only device inventory. Run from TWRP: adb push + adb shell sh /tmp/device_inventory.sh
echo "=== date ==="; date
echo "=== getprop ==="; getprop
echo "=== partitions (GPT names from sysfs) ==="
for d in /sys/class/block/mmcblk0*; do
  n=$(basename $d)
  pn=$(grep PARTNAME $d/uevent 2>/dev/null | cut -d= -f2)
  sz=$(cat $d/size 2>/dev/null)
  echo "$n name=$pn sectors=$sz bytes=$((sz*512))"
done
echo "=== by-name ==="; ls -l /dev/block/by-name/ 2>/dev/null || ls -l /dev/block/platform/*/by-name/
echo "=== /proc/partitions ==="; cat /proc/partitions
echo "=== /proc/mounts ==="; cat /proc/mounts
echo "=== cpuinfo ==="; cat /proc/cpuinfo
echo "=== meminfo ==="; head -5 /proc/meminfo
echo "=== cmdline ==="; cat /proc/cmdline
echo "=== kernel ==="; cat /proc/version
echo "=== tools ==="
for t in sha256sum md5sum dd tar busybox toybox sgdisk blockdev; do printf "%s: " $t; command -v $t || echo missing; done
echo "=== emmc ==="
for f in name cid csd manfid date; do printf "%s: " $f; cat /sys/block/mmcblk0/device/$f 2>/dev/null || echo n/a; done
printf "boot0 force_ro: "; cat /sys/block/mmcblk0boot0/force_ro 2>/dev/null
printf "boot1 force_ro: "; cat /sys/block/mmcblk0boot1/force_ro 2>/dev/null
echo "=== fstab ==="; cat /etc/recovery.fstab 2>/dev/null; cat /etc/twrp.fstab 2>/dev/null
echo "=== /data top ==="; ls -la /data 2>/dev/null
echo "=== /data/app ==="; ls -la /data/app 2>/dev/null
echo "=== /data/media/0 ==="; ls -la /data/media/0 2>/dev/null
echo "=== /cache/recovery ==="; ls -la /cache/recovery 2>/dev/null
echo "=== END ==="
