#!/bin/bash
# verify_backup.sh: macOS/Linux port of verify_backup.ps1. Re-hashes every file listed in a
# backup's SHA256SUMS and compares (host only, no device needed).
# Usage: scripts/verify_backup.sh [backups/<folder>]   (default: the folder in logs/latest_backup.txt)
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
FOLDER="${1:-$(head -1 "$ROOT/logs/latest_backup.txt")}"
[ -f "$FOLDER/SHA256SUMS" ] || { echo "No SHA256SUMS in $FOLDER"; exit 1; }
cd "$FOLDER" || exit 1
n=0; fail=0
while read -r want rel; do
  rel="${rel#\*}"; n=$((n + 1))
  if [ ! -f "$rel" ]; then echo "MISSING  $rel"; fail=$((fail + 1)); continue; fi
  got="$(shasum -a 256 "$rel" | cut -d' ' -f1)"
  if [ "$got" = "$want" ]; then echo "OK       $rel"; else echo "MISMATCH $rel  expected $want got $got"; fail=$((fail + 1)); fi
done < SHA256SUMS
echo "$n files checked, $fail problems"
[ "$fail" = 0 ] || exit 2
