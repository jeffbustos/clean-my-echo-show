<#
  post_reboot_check.ps1 — reboot the Echo and verify that the applied optimizations persist and nothing regressed.
  Takes a health snapshot before the reboot, reboots, waits for boot + settle time, then checks:
    - same functional health (booleans stay true, every core process is running again)
    - expected packages disabled / settings applied / tmp files absent
    - persistent processes of disabled packages (com.android.se) are really gone after boot
    - crash buffer and error log since boot, print-spooler bind timeouts at boot, boot-progress timings
  Usage: powershell -ExecutionPolicy Bypass -File scripts\post_reboot_check.ps1 [-SettleSec 120] [-NoReboot]
  Read-only apart from the reboot itself.
#>
param([int]$SettleSec = 120, [switch]$NoReboot)
. "$PSScriptRoot\adb_helpers.ps1"
$ErrorActionPreference = 'Continue'
$out = Join-Path $script:ProjectRoot ('Optimization\state\post_reboot_' + (Get-Date -Format 'yyyyMMdd_HHmmss'))
New-Item -ItemType Directory -Force $out | Out-Null
function Write-Log([string]$m) { $l = '[{0}] {1}' -f (Get-Date -Format 'HH:mm:ss'), $m; Write-Host $l; Add-Content (Join-Path $out 'run.log') $l -Encoding UTF8 }

# Final applied set (2026-11-26): printspooler re-enabled (disabling it stalls system_server's android.bg thread 2x10 s at
# every boot) and com.android.se re-enabled (persistent apps are still started at boot when disabled, so no benefit).
$expectedDisabled = @('com.android.bips', 'com.android.printservice.recommendation', 'com.android.egg',
  'com.android.traceur', 'com.android.managedprovisioning', 'com.android.dynsystem', 'com.android.smspush')
$expectedSettings = @{ window_animation_scale = '0.5'; transition_animation_scale = '0.5'; animator_duration_scale = '0.5' }
$absentFiles = @('/data/local/tmp/bl_sample.sh', '/data/local/tmp/display_diag.sh', '/data/local/tmp/flicker_ab.sh')

if ("$(& $script:Adb get-state)".Trim() -ne 'device') { Write-Log 'ERROR: no authorized ADB device'; exit 1 }
$before = Get-Health
$before | ConvertTo-Json | Set-Content (Join-Path $out 'health_before_reboot.json') -Encoding UTF8

if (-not $NoReboot) {
  Write-Log 'Rebooting'
  & $script:Adb reboot | Out-Null
  Start-Sleep -Seconds 15
  if (-not (Wait-AdbBoot 300)) { Write-Log 'ERROR: device did not report boot_completed within 300 s'; exit 2 }
  Write-Log "boot_completed. Settling $SettleSec s"
  Start-Sleep -Seconds $SettleSec
}

$problems = @()
$after = Get-Health
$after | ConvertTo-Json | Set-Content (Join-Path $out 'health_after_reboot.json') -Encoding UTF8
$problems += @(Compare-Health $before $after -ignorePids)

$dis = @((Invoke-AdbShell 'pm list packages -d') -split "`n" | ForEach-Object { $_.Trim() -replace '^package:', '' } | Where-Object { $_ })
foreach ($p in $expectedDisabled) { if ($dis -notcontains $p) { $problems += "$p is not disabled after reboot" } }
foreach ($p in $dis) { if ($expectedDisabled -notcontains $p) { $problems += "unexpected disabled package: $p" } }
Write-Log ("Disabled packages ({0}): {1}" -f $dis.Count, ($dis -join ', '))
foreach ($k in $expectedSettings.Keys) {
  $v = (Invoke-AdbShell "settings get global $k").Trim()
  if ($v -ne $expectedSettings[$k]) { $problems += "global.$k = $v (expected $($expectedSettings[$k]))" }
}
foreach ($f in $absentFiles) { if ((Invoke-AdbShell "ls $f 2>/dev/null").Trim()) { $problems += "$f is present again" } }
foreach ($proc in $expectedDisabled) {
  $pid_ = (Invoke-AdbShell "pidof $proc").Trim()
  Write-Log "  process $proc : $(if ($pid_) { "RUNNING pid $pid_" } else { 'not running' })"
  if ($pid_) { $problems += "$proc is running although its package is disabled" }
}

# Logs since boot (the buffers start at this boot after a reboot)
Save-AdbShell (Join-Path $out 'logcat_crash.txt') 'logcat -b crash -d' 60 | Out-Null
Save-AdbShell (Join-Path $out 'logcat_errors.txt') 'logcat -d *:E' 60 | Out-Null
Save-AdbShell (Join-Path $out 'boot_progress.txt') 'logcat -b events -d | grep -E ''boot_progress|sf_stop_bootanim|wm_boot_animation_done''' 60 | Out-Null
Save-AdbShell (Join-Path $out 'spooler_and_se.txt') 'logcat -d | grep -iE ''Cannot get spooler|RemotePrintSpooler|SecureElement|com\.android\.se[^a-z]|smspush|WapPush''' 60 | Out-Null
Save-AdbShell (Join-Path $out 'adb_tcp.txt') 'getprop service.adb.tcp.port; grep -i '':15B3 '' /proc/net/tcp /proc/net/tcp6' 30 | Out-Null
Save-AdbShell (Join-Path $out 'uptime_mem.txt') 'cat /proc/uptime; grep -E ''MemTotal|MemAvailable|MemFree|^Cached|SwapTotal|SwapFree'' /proc/meminfo; ps -A | wc -l' 30 | Out-Null

$crash = Get-Content (Join-Path $out 'logcat_crash.txt') -Raw
$crashLines = @(($crash -split "`n") | Where-Object { $_ -match 'FATAL|Abort message|signal \d+ \(' })
if ($crashLines.Count -gt 0) { $problems += "crash buffer since boot has $($crashLines.Count) crash line(s), see logcat_crash.txt" }
$spool = @((Get-Content (Join-Path $out 'spooler_and_se.txt')) | Where-Object { $_ -notmatch '^#' -and $_ -match 'Cannot get spooler' })
Write-Log "Print-spooler bind timeouts since boot: $($spool.Count) (each = one 10 s wait on system_server's android.bg thread)"
foreach ($l in (Get-Content (Join-Path $out 'boot_progress.txt') | Where-Object { $_ -notmatch '^#' -and $_ -match 'boot_progress_enable_screen|sf_stop_bootanim|boot_progress_system_run|boot_progress_ams_ready' })) { Write-Log "  $l" }

if ($problems.Count -eq 0) { Write-Log 'POST-REBOOT CHECK PASSED'; $status = 'PASSED' }
else { Write-Log 'POST-REBOOT CHECK FOUND PROBLEMS:'; foreach ($p in $problems) { Write-Log "  - $p" }; $status = 'FAILED' }
[ordered]@{ Status = $status; Problems = $problems; DisabledPackages = $dis; SpoolerTimeouts = $spool.Count; Folder = $out } |
  ConvertTo-Json -Depth 4 | Set-Content (Join-Path $out 'summary.json') -Encoding UTF8
if ($status -ne 'PASSED') { exit 3 }
