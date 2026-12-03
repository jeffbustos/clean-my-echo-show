#!/system/bin/sh
# Set only the MT8163 root hub's delay. Runtime power control stays automatic.
[ "$(getprop ro.product.device)" = checkers ] || exit 0
hub=/sys/devices/platform/mt_usb/musb-hdrc/usb1
[ "$(cat "$hub/product" 2>/dev/null)" = 'MUSB HDRC host driver' ] || exit 0
delay="$hub/power/autosuspend_delay_ms"
# Respect a different ROM or a manually configured delay.
[ "$(cat "$delay" 2>/dev/null)" = 0 ] || exit 0
echo 2000 > "$delay"
