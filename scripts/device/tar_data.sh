#!/sbin/sh
# File-level tar of /data to stdout. Errors go to /tmp/tar_data.err (pulled afterwards).
cd /data || exit 1
find /data -xdev > /tmp/data_filelist.txt 2>/dev/null
tar -cf - . 2>/tmp/tar_data.err
