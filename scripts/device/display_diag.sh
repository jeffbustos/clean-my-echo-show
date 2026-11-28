#!/system/bin/sh
# Read-only display/backlight diagnostics for LineageOS on checkers.
# adb push scripts/device/display_diag.sh /data/local/tmp/ ; adb shell sh /data/local/tmp/display_diag.sh
echo "=== build ==="
getprop ro.lineage.version; getprop ro.build.fingerprint; uptime
echo "=== brightness settings (mode 1 = adaptive/auto) ==="
echo "screen_brightness_mode=$(settings get system screen_brightness_mode)"
echo "screen_brightness=$(settings get system screen_brightness)"
echo "screen_auto_brightness_adj=$(settings get system screen_auto_brightness_adj)"
echo "night_display_activated=$(settings get secure night_display_activated)"
echo "display_temperature_mode=$(settings get system display_temperature_mode)"
echo "=== backlight sysfs ==="
for d in /sys/class/leds/lcd-backlight /sys/class/backlight/*; do
  [ -d "$d" ] || continue
  for f in brightness max_brightness actual_brightness bl_power trigger; do
    [ -r "$d/$f" ] && echo "$d/$f=$(cat $d/$f 2>/dev/null)"
  done
done
echo "=== thermal zones (milli-degC) ==="
for z in /sys/class/thermal/thermal_zone*; do echo "$(basename $z) type=$(cat $z/type 2>/dev/null) temp=$(cat $z/temp 2>/dev/null)"; done
echo "=== cooling devices (backlight coolers dim the screen when hot) ==="
for c in /sys/class/thermal/cooling_device*; do echo "$(basename $c) type=$(cat $c/type 2>/dev/null) cur=$(cat $c/cur_state 2>/dev/null) max=$(cat $c/max_state 2>/dev/null)"; done
echo "=== power supply ==="
for p in /sys/class/power_supply/*; do echo "== $p"; cat $p/uevent 2>/dev/null; done
echo "=== dumpsys display (brightness/lux) ==="
dumpsys display | grep -iE 'brightness|lux|autobright|screenstate|ambient|dozing' | head -80
echo "=== light sensor ==="
dumpsys sensorservice | grep -iE 'light|als|lux|proximity' | head -40
echo "=== kernel log (may need root) ==="
dmesg 2>/dev/null | grep -iE 'backlight|pwm|bl_|lcm|thermal|ovp|uvlo|vbus|brown|lcd' | tail -40
echo "=== END ==="
