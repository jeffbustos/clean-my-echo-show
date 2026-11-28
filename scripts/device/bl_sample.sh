#!/system/bin/sh
# Sample backlight level + case temperature ~5x/second; print a line only when something changes
# (plus a heartbeat every 10 s). Usage: sh bl_sample.sh <seconds>
dur=${1:-180}
end=$(( $(date +%s) + dur ))
prev=""
last_hb=0
echo "start $(date +%H:%M:%S) duration=${dur}s"
while [ "$(date +%s)" -lt "$end" ]; do
  b=$(cat /sys/class/leds/lcd-backlight/brightness 2>/dev/null)
  t=$(cat /sys/class/thermal/thermal_zone1/temp 2>/dev/null)
  tc=$(( t / 1000 ))
  now=$(date +%s)
  if [ $(( now % 2 )) -eq 0 ] && [ "$now" != "$lux_t" ]; then
    lux=$(dumpsys display | grep -m1 'mAmbientLux=' | tr -d ' ')
    lux_t=$now
  fi
  cur="bl=$b case=${tc}C $lux"
  if [ "$cur" != "$prev" ] || [ $(( now - last_hb )) -ge 10 ]; then
    echo "$(date +%H:%M:%S) $cur"
    prev="$cur"; last_hb=$now
  fi
  sleep 0.2
done
echo "end $(date +%H:%M:%S)"
