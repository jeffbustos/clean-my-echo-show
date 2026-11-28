<#
  restore_partition.ps1 — stream a raw image from the host into ONE eMMC partition over ADB (device in TWRP),
  then verify the partition's SHA-256 on the device. Refuses the partitions the developer says must never be written.

  Usage:
    powershell -ExecutionPolicy Bypass -File scripts\restore_partition.ps1 -Image backups\...\raw\p12_system.img -Partition 12
    (add -Force only for kb/dkb/persist, which are device-unique and should only be restored if corrupted)
#>
param(
  [Parameter(Mandatory = $true)][string]$Image,
  [Parameter(Mandatory = $true)][int]$Partition,
  [switch]$Force
)
$root = Split-Path -Parent $PSScriptRoot
$adb  = Join-Path $root 'tools\platform-tools\adb.exe'

$never = @{ 3 = 'lk'; 4 = 'tee1'; 6 = 'tee2'; 7 = 'expdb' }      # NEVER write (brick risk / exploit state)
$guard = @{ 1 = 'kb'; 2 = 'dkb'; 14 = 'persist' }                 # device-unique: only with -Force
$allow = @{ 5 = 'logo'; 8 = 'MISC'; 9 = 'boot'; 10 = 'recovery'; 11 = 'swdl'; 12 = 'system'; 13 = 'cache'; 15 = 'metadata'; 16 = 'userdata' }

if ($never.ContainsKey($Partition)) { Write-Host "REFUSED: p$Partition ($($never[$Partition])) must never be written."; exit 1 }
if ($guard.ContainsKey($Partition) -and -not $Force) { Write-Host "REFUSED: p$Partition ($($guard[$Partition])) is device-unique; rerun with -Force only if it is corrupted."; exit 1 }
if (-not ($allow.ContainsKey($Partition) -or $guard.ContainsKey($Partition))) { Write-Host "REFUSED: p$Partition is not a known partition."; exit 1 }
if ("$(& $adb get-state)".Trim() -ne 'recovery') { Write-Host 'Device is not in TWRP (recovery).'; exit 1 }

$dev = "/dev/block/mmcblk0p$Partition"
$devBytes = [int64]("$(& $adb shell cat /sys/class/block/mmcblk0p$Partition/size)".Trim()) * 512
$img = Get-Item $Image
if ($img.Length -ne $devBytes) { Write-Host "REFUSED: image is $($img.Length) bytes, $dev is $devBytes bytes."; exit 1 }
$want = (Get-FileHash -Algorithm SHA256 $img.FullName).Hash.ToLower()

& $adb shell "umount $dev 2>/dev/null; grep -c mmcblk0p$Partition /proc/mounts" | Out-Null
Write-Host "Writing $($img.Name) -> $dev ($($img.Length) bytes)..."
$psi = New-Object System.Diagnostics.ProcessStartInfo
$psi.FileName = $adb
$psi.Arguments = "exec-in dd of=$dev bs=1048576"
$psi.UseShellExecute = $false
$psi.RedirectStandardInput = $true
$psi.CreateNoWindow = $true
$proc = [System.Diagnostics.Process]::Start($psi)
$fs = [System.IO.File]::OpenRead($img.FullName)
try { $fs.CopyTo($proc.StandardInput.BaseStream, 4194304) } finally { $fs.Close(); $proc.StandardInput.Close() }
$proc.WaitForExit()
& $adb shell sync | Out-Null
$got = (("$(& $adb shell sha256sum $dev)").Trim() -split '\s+')[0].ToLower()
if ($got -eq $want) { Write-Host "VERIFIED: $dev sha256 $got" } else { Write-Host "MISMATCH: wanted $want, device has $got"; exit 2 }
