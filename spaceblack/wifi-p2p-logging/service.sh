#!/system/bin/sh
[ "$(getprop ro.product.device)" = checkers ] || exit 0
control=/proc/net/wlan/dbg_level
for attempt in $(seq 1 90); do
    if [ "$(getprop sys.boot_completed)" = 1 ] && [ -w "$control" ]; then
        grep -Eq 'DBG_P2P_IDX[[:space:]]+\(0x16\):[[:space:]]+0x0f' "$control" || exit 0
        echo 0x16:0x0d > "$control"
        exit $?
    fi
    sleep 2
done
