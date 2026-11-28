<#
  bench_run.ps1 — standardized, repeatable performance measurement for the Echo Show 5 (LineageOS).
  Changes nothing persistent. Temporarily keeps the screen on (svc power stayon true) during the run and restores it.
  NEVER calls 'dumpsys media.audio_flinger' (crashes the vendor audio HAL on checkers).

  Usage:
    powershell -ExecutionPolicy Bypass -File scripts\bench_run.ps1 -Label baseline [-Reboot] [-StabilizeMin 10]
             [-IdleMarks 0,15,30,60] [-Interact] [-CpuWindowSec 60]
  Output: Optimization\benchmarks\<label>_<timestamp>\ (raw\ + summary.csv + summary.txt + run.log)
#>
param(
  [Parameter(Mandatory = $true)][string]$Label,
  [switch]$Reboot,
  [int]$StabilizeMin = 10,
  [string]$IdleMarks = '0,15,30,60',   # string on purpose: 'powershell -File' cannot pass arrays (0,15,30,60 became 153060)
  [switch]$Interact,
  [int]$CpuWindowSec = 60,
  [string]$LauncherPkg = 'com.android.launcher3',
  [string[]]$PrepForceStop = @('com.android.settings', 'com.android.deskclock')
)
# NOTE: the device has a PIN lock screen. Scripts never enter credentials. Interaction tests are skipped
# automatically while the keyguard is showing; the owner must unlock the device first (and keep it unlocked with stayon).
. "$PSScriptRoot\adb_helpers.ps1"
$ErrorActionPreference = 'Continue'
# Parse into a NEW variable: reassigning the [string]-typed parameter would coerce the array back into one string.
[int[]]$marks = @($IdleMarks -split '[,; ]+' | Where-Object { $_ -match '^\d+$' } | ForEach-Object { [int]$_ })
$ts  = Get-Date -Format 'yyyyMMdd_HHmmss'
$out = Join-Path $script:ProjectRoot ("Optimization\benchmarks\{0}_{1}" -f $Label, $ts)
$raw = Join-Path $out 'raw'
New-Item -ItemType Directory -Force $raw | Out-Null
$log = Join-Path $out 'run.log'
function Write-Log([string]$m) { $l = '[{0}] {1}' -f (Get-Date -Format 'HH:mm:ss'), $m; Write-Host $l; Add-Content $log $l -Encoding UTF8 }
$rows = New-Object System.Collections.ArrayList

function Get-StatTicks {
  $l = (Invoke-AdbShell 'head -1 /proc/stat').Trim() -split '\s+'
  $v = $l[1..8] | ForEach-Object { [int64]$_ }
  return [pscustomobject]@{ Total = ($v | Measure-Object -Sum).Sum; Idle = $v[3] + $v[4] }
}
function Get-MemInfo {
  $h = @{}
  foreach ($line in (Invoke-AdbShell 'cat /proc/meminfo') -split "`n") { if ($line -match '^(\S+):\s+(\d+)') { $h[$Matches[1]] = [int64]$Matches[2] } }
  return $h
}
function Get-Temps {
  $h = @{}
  foreach ($line in (Invoke-AdbShell 'for z in /sys/class/thermal/thermal_zone*; do echo $(cat $z/type)=$(cat $z/temp); done') -split "`n") { if ($line -match '^(\S+)=(\d+)') { $h[$Matches[1]] = [math]::Round([int]$Matches[2] / 1000, 1) } }
  return $h
}
function Get-AppMem([string]$pkg, [string]$file) {
  $t = Invoke-AdbShell "dumpsys meminfo $pkg" 60
  [IO.File]::WriteAllText($file, $t, $script:Utf8)
  $r = [ordered]@{ PSS = $null; RSS = $null; USS = $null; SwapPss = $null }
  if ($t -match 'TOTAL PSS:\s+(\d+)\s+TOTAL RSS:\s+(\d+)(?:\s+TOTAL SWAP PSS:\s+(\d+))?') { $r.PSS = [int]$Matches[1]; $r.RSS = [int]$Matches[2]; if ($Matches[3]) { $r.SwapPss = [int]$Matches[3] } }
  if ($t -match '(?m)^\s+TOTAL\s+(\d+)\s+(\d+)\s+(\d+)') { $r.USS = [int]$Matches[2] + [int]$Matches[3] }
  return $r
}

function Invoke-IdleSample([string]$mark) {
  $d = Join-Path $raw $mark; New-Item -ItemType Directory -Force $d | Out-Null
  $mem = Get-MemInfo
  $zram = (Invoke-AdbShell 'cat /sys/block/zram0/mm_stat').Trim() -split '\s+'
  $psi = Invoke-AdbShell 'cat /proc/pressure/memory /proc/pressure/cpu /proc/pressure/io'
  [IO.File]::WriteAllText("$d\psi.txt", $psi, $script:Utf8)
  $psiMem10 = if ($psi -match 'some avg10=([\d.]+) avg60=([\d.]+) avg300=([\d.]+)') { [double]$Matches[2] } else { $null }
  $vm = Invoke-AdbShell 'grep -E ''pswpin|pswpout|allocstall_normal|allocstall_movable|pgmajfault'' /proc/vmstat'
  [IO.File]::WriteAllText("$d\vmstat.txt", $vm, $script:Utf8)
  $kills = [int]((Invoke-AdbShell 'logcat -b events -d 2>/dev/null | grep -c killinfo').Trim())
  $lmkMain = [int]((Invoke-AdbShell 'logcat -d 2>/dev/null | grep -c ''lowmemorykiller: Kill''').Trim())
  $tis = Invoke-AdbShell 'cat /sys/devices/system/cpu/cpu0/cpufreq/stats/time_in_state'
  [IO.File]::WriteAllText("$d\time_in_state.txt", $tis, $script:Utf8)
  $gov = (Invoke-AdbShell 'cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor').Trim()
  $online = (Invoke-AdbShell 'cat /sys/devices/system/cpu/online').Trim()
  # CPU window
  $s0 = Get-StatTicks; $t0 = Get-Temps
  Start-Sleep -Seconds $CpuWindowSec
  $s1 = Get-StatTicks; $t1 = Get-Temps
  $dt = $s1.Total - $s0.Total; $busy = if ($dt -gt 0) { [math]::Round(100 * (1 - ($s1.Idle - $s0.Idle) / $dt), 2) } else { $null }
  $top = Invoke-AdbShell 'top -b -d 3 -n 2 -m 12' 30
  [IO.File]::WriteAllText("$d\top.txt", $top, $script:Utf8)
  $mi = Invoke-AdbShell 'dumpsys meminfo' 120
  [IO.File]::WriteAllText("$d\dumpsys_meminfo.txt", $mi, $script:Utf8)
  $usedPss = if ($mi -match 'Used RAM:\s+([\d,]+)K') { [int]($Matches[1] -replace ',', '') } else { $null }
  $lostRam = if ($mi -match 'Lost RAM:\s+([\d,]+)K') { [int]($Matches[1] -replace ',', '') } else { $null }
  $cachedPss = if ($mi -match '(?m)^\s+([\d,]+)K: Cached$') { [int]($Matches[1] -replace ',', '') } else { 0 }
  $launcher = Get-AppMem $LauncherPkg "$d\launcher_meminfo.txt"
  $procs = [int]((Invoke-AdbShell 'ps -A | wc -l').Trim()) - 1
  $svcs = [int]((Invoke-AdbShell 'dumpsys activity services | grep -c ''ServiceRecord{''').Trim())
  $df = Invoke-AdbShell 'df -k /data /'
  [IO.File]::WriteAllText("$d\df.txt", $df, $script:Utf8)
  $dataUsed = if ($df -match '(?m)/dev/block/mmcblk0p16\s+\d+\s+(\d+)') { [int64]$Matches[1] } else { $null }
  $row = [pscustomobject][ordered]@{
    Label = $Label; Mark = $mark; Time = (Get-Date -Format 'HH:mm:ss'); Keyguard = (Test-Keyguard)
    Uptime_s = [int][double](((Invoke-AdbShell 'cat /proc/uptime').Trim() -split '\s+')[0])
    MemTotal_kB = $mem['MemTotal']; MemAvailable_kB = $mem['MemAvailable']; MemFree_kB = $mem['MemFree']; Cached_kB = $mem['Cached']
    AnonPages_kB = $mem['AnonPages']; SwapUsed_kB = $mem['SwapTotal'] - $mem['SwapFree']
    Zram_orig_kB = [int64]([int64]$zram[0] / 1024); Zram_mem_kB = [int64]([int64]$zram[2] / 1024)
    PSI_mem_some_avg60 = $psiMem10; LmkKills_events = $kills; LmkKills_log = $lmkMain
    AndroidUsedRAM_kB = $usedPss; LostRAM_kB = $lostRam; CachedProcPss_kB = $cachedPss
    Launcher_PSS_kB = $launcher.PSS; Launcher_RSS_kB = $launcher.RSS; Launcher_USS_kB = $launcher.USS
    Processes = $procs; ServiceRecords = $svcs; Data_used_kB = $dataUsed
    CPU_busy_pct = $busy; Governor = $gov; CPUs_online = $online
    Temp_case_C = $t1['case_virtual']; Temp_cpu_C = $t1['mtktscpu']; Temp_pmic_C = $t1['mtktspmic']; Temp_skin_C = $t1['skin_virtual']
  }
  [void]$rows.Add($row)
  Write-Log ("[{0}] MemAvailable={1:N0} kB  swap={2:N0} kB  zramRAM={3:N0} kB  CPU={4}%  case={5}C cpu={6}C  launcherPSS={7}  procs={8}" -f $mark, $row.MemAvailable_kB, $row.SwapUsed_kB, $row.Zram_mem_kB, $row.CPU_busy_pct, $row.Temp_case_C, $row.Temp_cpu_C, $row.Launcher_PSS_kB, $row.Processes)
}

function Test-Keyguard { return [bool]((Invoke-AdbShell 'dumpsys window | grep -c isKeyguardShowing=true').Trim() -ne '0') }

function Invoke-Interaction {
  $d = Join-Path $raw 'interaction'; New-Item -ItemType Directory -Force $d | Out-Null
  Invoke-AdbShell 'input keyevent KEYCODE_WAKEUP; input keyevent KEYCODE_HOME' | Out-Null; Start-Sleep 3
  if (Test-Keyguard) { Write-Log '[interaction] SKIPPED: lock screen (PIN) is showing. Owner must unlock the device first.'; return }
  # 1) launcher frame timing: 10 x open/close all-apps drawer
  Invoke-AdbShell "dumpsys gfxinfo $LauncherPkg reset" | Out-Null
  $s0 = Get-StatTicks; $tStart = Get-Date
  for ($i = 0; $i -lt 10; $i++) {
    Invoke-AdbShell 'input swipe 480 440 480 120 250' | Out-Null; Start-Sleep -Milliseconds 1200
    Invoke-AdbShell 'input swipe 480 120 480 440 250' | Out-Null; Start-Sleep -Milliseconds 1200
  }
  $s1 = Get-StatTicks
  $g = Invoke-AdbShell "dumpsys gfxinfo $LauncherPkg" 60
  [IO.File]::WriteAllText("$d\gfxinfo_launcher.txt", $g, $script:Utf8)
  $frames = if ($g -match 'Total frames rendered:\s+(\d+)') { [int]$Matches[1] } else { $null }
  $janky  = if ($g -match 'Janky frames:\s+(\d+)\s+\(([\d.]+)%\)') { [double]$Matches[2] } else { $null }
  $p = @{}; if ($frames -gt 0) { foreach ($q in 50, 90, 95, 99) { if ($g -match "$q" + 'th percentile:\s+(\d+)ms') { $p[$q] = [int]$Matches[1] } } }
  $busy = [math]::Round(100 * (1 - ($s1.Idle - $s0.Idle) / ($s1.Total - $s0.Total)), 2)
  Invoke-AdbShell 'input keyevent KEYCODE_HOME' | Out-Null; Start-Sleep 2
  # 2) cold app launches (force-stop first), 3 runs each
  $launch = @{}
  foreach ($cmp in 'com.android.deskclock/.DeskClock', 'com.android.settings/.Settings') {
    $times = @()
    for ($i = 0; $i -lt 3; $i++) {
      $o = Invoke-AdbShell "am start -W -S -n $cmp" 60
      Add-Content "$d\am_start.txt" ("== $cmp run $($i+1)`n" + $o) -Encoding UTF8
      if ($o -match 'TotalTime:\s+(\d+)') { $times += [int]$Matches[1] } elseif ($o -match 'WaitTime:\s+(\d+)') { $times += ('w' + $Matches[1]) }
      Start-Sleep 2; Invoke-AdbShell 'input keyevent KEYCODE_HOME' | Out-Null; Start-Sleep 3
    }
    $launch[$cmp] = $times
  }
  $t = Get-Temps
  $row = [pscustomobject][ordered]@{
    Label = $Label; Mark = 'interaction'; Time = (Get-Date -Format 'HH:mm:ss')
    Launcher_frames = $frames; Launcher_janky_pct = $janky; Frame_p50_ms = $p[50]; Frame_p90_ms = $p[90]; Frame_p95_ms = $p[95]; Frame_p99_ms = $p[99]
    CPU_busy_during_swipes_pct = $busy
    DeskClock_cold_ms = ($launch['com.android.deskclock/.DeskClock'] -join '/'); Settings_cold_ms = ($launch['com.android.settings/.Settings'] -join '/')
    Temp_case_C = $t['case_virtual']; Temp_cpu_C = $t['mtktscpu']
  }
  [void]$rows.Add($row)
  Write-Log ("[interaction] frames={0} janky={1}% p50/90/95/99={2}/{3}/{4}/{5}ms CPU={6}%  DeskClock={7}ms Settings={8}ms" -f $frames, $janky, $p[50], $p[90], $p[95], $p[99], $busy, $row.DeskClock_cold_ms, $row.Settings_cold_ms)
}

# ------------------------------------------------------------------ run
Write-Log "=== bench '$Label' start. reboot=$Reboot stabilize=${StabilizeMin}m marks=$($marks -join ',') interact=$Interact"
if ("$(& $script:Adb get-state)".Trim() -ne 'device') { Write-Log 'ERROR: no authorized ADB device'; exit 1 }
Save-AdbShell "$raw\packages_disabled.txt" 'pm list packages -d' | Out-Null
Save-AdbShell "$raw\settings_scales.txt" 'for k in window_animation_scale transition_animation_scale animator_duration_scale; do echo $k=$(settings get global $k); done' | Out-Null
if ($Reboot) {
  Write-Log 'Rebooting for a clean state'
  & $script:Adb reboot | Out-Null; Start-Sleep 15
  if (-not (Wait-AdbBoot 300)) { Write-Log 'ERROR: device did not finish booting in 300 s'; exit 1 }
  Write-Log 'Boot completed'
  Start-Sleep 20
}
Invoke-AdbShell 'svc power stayon true; input keyevent KEYCODE_WAKEUP; input keyevent KEYCODE_HOME' | Out-Null
foreach ($pk in $PrepForceStop) { Invoke-AdbShell "am force-stop $pk" | Out-Null }
$kg = Test-Keyguard
if ($kg) { Invoke-AdbShell 'input keyevent KEYCODE_BACK' | Out-Null }   # hide PIN bouncer, stay on lock-screen clock
Write-Log "Screen held on (stayon true). Keyguard showing=$kg. Force-stopped: $($PrepForceStop -join ', '). Stabilizing $StabilizeMin min"
Start-Sleep -Seconds ($StabilizeMin * 60)
$start = Get-Date
foreach ($m in $marks) {
  $target = $start.AddMinutes($m)
  $wait = ($target - (Get-Date)).TotalSeconds
  if ($wait -gt 0) { Start-Sleep -Seconds ([int]$wait) }
  Invoke-AdbShell 'input keyevent KEYCODE_WAKEUP' | Out-Null
  Invoke-IdleSample ('T+{0:D2}min' -f $m)
}
if ($Interact) { Invoke-Interaction }
Invoke-AdbShell 'svc power stayon false' | Out-Null
Write-Log 'Restored stayon=false'
$rows | Export-Csv (Join-Path $out 'summary.csv') -NoTypeInformation -Encoding UTF8
($rows | Format-List | Out-String) | Set-Content (Join-Path $out 'summary.txt') -Encoding UTF8
Set-Content (Join-Path $script:ProjectRoot "Optimization\benchmarks\latest_$Label.txt") $out -Encoding UTF8
Write-Log "=== bench '$Label' done -> $out"
