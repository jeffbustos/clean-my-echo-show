#!/sbin/sh
# Stream a block device to stdout (stderr suppressed so it cannot corrupt the raw stream).
dd if="$1" bs=1048576 2>/dev/null
