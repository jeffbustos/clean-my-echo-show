<#
  backup_partitions.ps1
  Raw-image every eMMC area of the Echo Show 5 (checkers) from TWRP over ADB, verify each image
  (expected size from sysfs, device-side SHA-256 vs host-side SHA-256), then take a file-level tar of /data.

  Usage (from the project folder, device booted into TWRP):
    powershell -ExecutionPolicy Bypass -File scripts\backup_partitions.ps1 [-Label stock_fireos] [-SkipFullDisk] [-SkipDataTar]

  Output: backups\<timestamp>_<label>\{raw,meta,files}\, manifest.csv, SHA256SUMS; log in logs\.
#>
param(
  [string]$Label = 'stock_fireos',
  [switch]$SkipFullDisk,
  [switch]$SkipDataTar
)
$ErrorActionPreference = 'Continue'
$root  = Split-Path -Parent $PSScriptRoot
$adb   = Join-Path $root 'tools\platform-tools\adb.exe'
$ts    = Get-Date -Format 'yyyyMMdd_HHmmss'
$out   = Join-Path $root ('backups\{0}_{1}' -f $ts, $Label)
$raw   = Join-Path $out 'raw'
$meta  = Join-Path $out 'meta'
$files = Join-Path $out 'files'
New-Item -ItemType Directory -Force $raw, $meta, $files | Out-Null
$log   = Join-Path $root ('logs\backup_{0}.log' -f $ts)

function Write-Log([string]$m) {
  $line = '[{0}] {1}' -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $m
  Write-Host $line
  Add-Content -Path $log -Value $line -Encoding UTF8
}
function Invoke-AdbShell([string]$cmdline) {
  # NOTE: no double quotes in $cmdline (Windows PowerShell 5.1 strips them when calling native exes).
  $r = & $adb shell $cmdline
  return (($r | ForEach-Object { "$_".TrimEnd("`r") }) -join "`n")
}
function Save-AdbStream([string]$arguments, [string]$path) {
  # Binary-safe: copy adb's raw stdout stream straight into a file (PowerShell pipes would corrupt it).
  $psi = New-Object System.Diagnostics.ProcessStartInfo
  $psi.FileName = $adb
  $psi.Arguments = $arguments
  $psi.UseShellExecute = $false
  $psi.RedirectStandardOutput = $true
  $psi.RedirectStandardError = $true
  $psi.CreateNoWindow = $true
  $proc = [System.Diagnostics.Process]::Start($psi)
  $errTask = $proc.StandardError.ReadToEndAsync()
  $fs = [System.IO.File]::Create($path)
  try { $proc.StandardOutput.BaseStream.CopyTo($fs, 4194304) } finally { $fs.Close() }
  $proc.WaitForExit()
  return [pscustomobject]@{ ExitCode = $proc.ExitCode; StdErr = $errTask.Result }
}
function Push-DeviceScript([string]$name) {
  $src = Join-Path $PSScriptRoot ('device\' + $name)
  $txt = [IO.File]::ReadAllText($src) -replace "`r`n", "`n"
  [IO.File]::WriteAllText($src, $txt, (New-Object Text.UTF8Encoding $false))
  & $adb push $src ('/tmp/' + $name) | Out-Null
}

Write-Log "=== Backup start -> $out"
$state = "$(& $adb get-state)".Trim()
if ($state -ne 'recovery') { Write-Log "ERROR: device state is '$state' (expected 'recovery' = TWRP). Aborting."; exit 1 }
$serial = "$(& $adb get-serialno)".Trim()
Write-Log "Device $serial is in $state"

Push-DeviceScript 'dump.sh'
Push-DeviceScript 'tar_data.sh'

# ---- Metadata --------------------------------------------------------------
Write-Log 'Saving metadata (props, partition table, GPT backup, eMMC ids)'
Invoke-AdbShell 'getprop'                                   | Set-Content (Join-Path $meta 'getprop.txt') -Encoding UTF8
Invoke-AdbShell 'cat /proc/partitions'                      | Set-Content (Join-Path $meta 'proc_partitions.txt') -Encoding UTF8
Invoke-AdbShell 'ls -l /dev/block/by-name/'                 | Set-Content (Join-Path $meta 'by-name_twrp.txt') -Encoding UTF8
Invoke-AdbShell 'for d in /sys/class/block/mmcblk0*; do echo $(basename $d) $(cat $d/size) $(grep PARTNAME $d/uevent); done' | Set-Content (Join-Path $meta 'sysfs_partitions.txt') -Encoding UTF8
Invoke-AdbShell 'sgdisk --print /dev/block/mmcblk0'         | Set-Content (Join-Path $meta 'gpt_print.txt') -Encoding UTF8
Invoke-AdbShell 'sgdisk --backup=/tmp/gpt_mmcblk0.sgdisk /dev/block/mmcblk0' | Out-Null
& $adb pull /tmp/gpt_mmcblk0.sgdisk (Join-Path $meta 'gpt_mmcblk0.sgdisk') | Out-Null
Invoke-AdbShell 'for f in name cid csd manfid date; do echo $f=$(cat /sys/block/mmcblk0/device/$f); done' | Set-Content (Join-Path $meta 'emmc_ids.txt') -Encoding UTF8
Invoke-AdbShell 'cat /proc/cpuinfo; cat /proc/version; cat /proc/cmdline' | Set-Content (Join-Path $meta 'kernel_cpu.txt') -Encoding UTF8
Invoke-AdbShell 'cat /proc/mounts'                          | Set-Content (Join-Path $meta 'mounts_before.txt') -Encoding UTF8

# ---- Unmount so raw images are consistent ------------------------------------
Write-Log 'Unmounting /sdcard /data /cache /persist /system for consistent raw images'
$m = Invoke-AdbShell 'umount /sdcard 2>/dev/null; umount /data 2>/dev/null; umount /cache 2>/dev/null; umount /persist 2>/dev/null; umount /system 2>/dev/null; grep mmcblk0 /proc/mounts'
if ($m.Trim()) { Write-Log "  still mounted (images of these may be slightly inconsistent): $m" } else { Write-Log '  no eMMC partitions mounted' }

# ---- Build target list ------------------------------------------------------
$names = (Invoke-AdbShell 'ls /sys/class/block') -split '\s+' | Where-Object { $_ -match '^mmcblk0(p\d+|boot[01])$' }
$targets = @()
foreach ($n in $names) {
  $sectors = [int64]((Invoke-AdbShell "cat /sys/class/block/$n/size").Trim())
  $uevent  = Invoke-AdbShell "cat /sys/class/block/$n/uevent"
  $pn = ''
  if ($uevent -match 'PARTNAME=(\S+)') { $pn = $Matches[1] }
  if ($n -match 'p(\d+)$') {
    $idx = [int]$Matches[1]; $fname = 'p{0:D2}_{1}.img' -f $idx, $pn; $order = 10 + $idx
  } elseif ($n -eq 'mmcblk0boot0') { $fname = 'boot0_preloader.img'; $order = 0 }
  else { $fname = 'boot1.img'; $order = 1 }
  $targets += [pscustomobject]@{ Order = $order; Dev = "/dev/block/$n"; PartName = $pn; File = $fname; Bytes = $sectors * 512 }
}
if (-not $SkipFullDisk) {
  $sectors = [int64]((Invoke-AdbShell 'cat /sys/class/block/mmcblk0/size').Trim())
  $targets += [pscustomobject]@{ Order = 999; Dev = '/dev/block/mmcblk0'; PartName = 'FULL_EMMC_USER_AREA'; File = 'mmcblk0_full_user_area.img'; Bytes = $sectors * 512 }
}
$targets = $targets | Sort-Object Order
Write-Log ("{0} targets, {1:N2} GiB total" -f $targets.Count, (($targets | Measure-Object Bytes -Sum).Sum / 1GB))

# ---- Dump + verify ----------------------------------------------------------
$results = @()
foreach ($t in $targets) {
  $dst = Join-Path $raw $t.File
  $status = 'NOT_RUN'
  for ($attempt = 1; $attempt -le 2; $attempt++) {
    Write-Log ("Dumping {0} [{1}] {2:N0} bytes -> raw\{3} (attempt {4})" -f $t.Dev, $t.PartName, $t.Bytes, $t.File, $attempt)
    $sw = [Diagnostics.Stopwatch]::StartNew()
    $r = Save-AdbStream ('exec-out sh /tmp/dump.sh ' + $t.Dev) $dst
    $sw.Stop()
    $actual  = (Get-Item $dst).Length
    $hostSha = (Get-FileHash -Algorithm SHA256 $dst).Hash.ToLower()
    $devSha  = (((Invoke-AdbShell ('sha256sum ' + $t.Dev)).Trim()) -split '\s+')[0].ToLower()
    if ($actual -ne $t.Bytes) { $status = 'SIZE_MISMATCH' }
    elseif ($hostSha -ne $devSha) { $status = 'HASH_MISMATCH' }
    else { $status = 'OK' }
    $mbps = 0; if ($sw.Elapsed.TotalSeconds -gt 0) { $mbps = [math]::Round($actual / 1MB / $sw.Elapsed.TotalSeconds, 1) }
    Write-Log ("  {0}: {1:N0}/{2:N0} bytes, host sha256 {3}, device sha256 {4}, {5} MB/s" -f $status, $actual, $t.Bytes, $hostSha, $devSha, $mbps)
    if ($r.StdErr -and $r.StdErr.Trim()) { Write-Log ('  adb stderr: ' + $r.StdErr.Trim()) }
    if ($status -eq 'OK') { break }
  }
  $results += [pscustomobject]@{ File = 'raw/' + $t.File; Device = $t.Dev; PartName = $t.PartName; ExpectedBytes = $t.Bytes; ActualBytes = $actual; DeviceSHA256 = $devSha; HostSHA256 = $hostSha; Status = $status }
}

# ---- File-level /data ---------------------------------------------------------
if (-not $SkipDataTar) {
  Write-Log 'Remounting /data and /cache for file-level backup'
  Invoke-AdbShell 'mount /data 2>/dev/null || mount -t ext4 /dev/block/mmcblk0p16 /data; mount /cache 2>/dev/null || mount -t ext4 /dev/block/mmcblk0p13 /cache; grep mmcblk0 /proc/mounts' | ForEach-Object { Write-Log "  $_" }
  $tarPath = Join-Path $files 'data.tar'
  Write-Log 'Streaming tar of /data -> files\data.tar'
  $r = Save-AdbStream 'exec-out sh /tmp/tar_data.sh' $tarPath
  & $adb pull /tmp/tar_data.err (Join-Path $files 'data.tar.stderr.txt') | Out-Null
  & $adb pull /tmp/data_filelist.txt (Join-Path $files 'data_filelist.txt') | Out-Null
  $tsz  = (Get-Item $tarPath).Length
  $tsha = (Get-FileHash -Algorithm SHA256 $tarPath).Hash.ToLower()
  Write-Log ("  data.tar {0:N0} bytes sha256 {1}" -f $tsz, $tsha)
  $results += [pscustomobject]@{ File = 'files/data.tar'; Device = '/data (file-level)'; PartName = 'userdata-files'; ExpectedBytes = ''; ActualBytes = $tsz; DeviceSHA256 = ''; HostSHA256 = $tsha; Status = 'HOST_HASH_ONLY' }
}

# ---- Manifest -----------------------------------------------------------------
$results | Export-Csv (Join-Path $out 'manifest.csv') -NoTypeInformation -Encoding UTF8
$results | ForEach-Object { '{0} *{1}' -f $_.HostSHA256, $_.File } | Set-Content (Join-Path $out 'SHA256SUMS') -Encoding ASCII
$bad = @($results | Where-Object { $_.Status -ne 'OK' -and $_.Status -ne 'HOST_HASH_ONLY' })
Write-Log ("=== Backup finished: {0} items, {1} problems. Folder: {2}" -f $results.Count, $bad.Count, $out)
foreach ($b in $bad) { Write-Log ("  PROBLEM: {0} {1}" -f $b.File, $b.Status) }
Set-Content -Path (Join-Path $root 'logs\latest_backup.txt') -Value $out -Encoding UTF8
