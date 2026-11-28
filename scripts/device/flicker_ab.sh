#!/system/bin/sh
# Timed A/B flicker test. Usage: sh flicker_ab.sh <start_epoch_seconds> [phase_seconds]
# Changes brightness / Wi-Fi in phases, then restores the original settings.
start=$1
ph=${2:-45}
orig_mode=$(settings get system screen_brightness_mode)
orig_b=$(settings get system screen_brightness)
orig_wifi=$(settings get global wifi_on)
echo "orig: mode=$orig_mode brightness=$orig_b wifi_on=$orig_wifi"
while [ "$(date +%s)" -lt "$start" ]; do sleep 1; done
svc power stayon true   # 'usb' does not apply: this device reports AC (mains) power, not USB
input keyevent KEYCODE_WAKEUP
log() { echo "$(date +%H:%M:%S) $1 | bl=$(cat /sys/class/leds/lcd-backlight/brightness) case=$(( $(cat /sys/class/thermal/thermal_zone1/temp) / 1000 ))C"; }
log "PHASE A start: max brightness 255, adaptive off, Wi-Fi on"
settings put system screen_brightness_mode 0
settings put system screen_brightness 255
sleep $ph
log "PHASE B start: max brightness 255, Wi-Fi OFF"
svc wifi disable
sleep $ph
log "PHASE C start: normal brightness 102, Wi-Fi OFF"
settings put system screen_brightness 102
sleep $ph
log "PHASE D start: normal brightness 102, Wi-Fi on"
svc wifi enable
sleep $ph
log "RESTORE"
settings put system screen_brightness "$orig_b"
settings put system screen_brightness_mode "$orig_mode"
[ "$orig_wifi" = "0" ] || svc wifi enable
svc power stayon false
log "done: mode=$(settings get system screen_brightness_mode) brightness=$(settings get system screen_brightness) wifi_on=$(settings get global wifi_on)"
