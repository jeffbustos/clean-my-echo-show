<#
  echo_diagnostics.ps1 — READ-ONLY diagnostic audit of the Echo Show 5 (LineageOS) over ADB.

  * Writes NOTHING to the device: every command runs inline via `adb shell` (no push, no settings put,
    no pm disable/uninstall, no reboot, no root escalation).
  * Saves every raw output to  "Echo Show Diagnostics\<timestamp>\raw\<name>.txt"  plus index.csv.
  * Redacts the serial number, MAC addresses and Wi-Fi SSIDs from all saved files afterwards.

  Usage:  powershell -ExecutionPolicy Bypass -File scripts\echo_diagnostics.ps1 [-SnapshotGapSeconds 10]
#>
param([int]$SnapshotGapSeconds = 10)
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
$adb  = Join-Path $root 'tools\platform-tools\adb.exe'
$ts   = Get-Date -Format 'yyyy-MM-dd_HHmmss'
$out  = Join-Path $root ('Echo Show Diagnostics\' + $ts)
$raw  = Join-Path $out 'raw'
New-Item -ItemType Directory -Force $raw | Out-Null
$index = New-Object System.Collections.ArrayList
$utf8 = New-Object Text.UTF8Encoding $false

function Invoke-Adb([string]$argString, [int]$timeoutSec = 90) {
  # Arguments go straight to CreateProcess (no PowerShell re-quoting). Remote commands must not contain double quotes.
  $psi = New-Object System.Diagnostics.ProcessStartInfo
  $psi.FileName = $adb; $psi.Arguments = $argString
  $psi.UseShellExecute = $false; $psi.RedirectStandardOutput = $true; $psi.RedirectStandardError = $true
  $psi.CreateNoWindow = $true
  $psi.StandardOutputEncoding = [Text.Encoding]::UTF8; $psi.StandardErrorEncoding = [Text.Encoding]::UTF8
  $p = [Diagnostics.Process]::Start($psi)
  $o = $p.StandardOutput.ReadToEndAsync(); $e = $p.StandardError.ReadToEndAsync()
  if (-not $p.WaitForExit($timeoutSec * 1000)) {
    try { $p.Kill() } catch {}
    return [pscustomobject]@{ Out = ''; Err = "TIMEOUT after ${timeoutSec}s"; Code = -1 }
  }
  $p.WaitForExit()
  return [pscustomobject]@{ Out = $o.Result; Err = $e.Result; Code = $p.ExitCode }
}

function Save-Cmd([string]$name, [string]$cmd, [int]$timeoutSec = 90) {
  $sw = [Diagnostics.Stopwatch]::StartNew()
  $r = Invoke-Adb ('shell ' + $cmd) $timeoutSec
  $sw.Stop()
  $hdr = "# command: adb shell $cmd`n# exit: $($r.Code)   seconds: $([math]::Round($sw.Elapsed.TotalSeconds,1))   collected: $(Get-Date -Format s)`n"
  $body = $r.Out
  if ($r.Err -and $r.Err.Trim()) { $body += "`n# stderr:`n" + $r.Err }
  [IO.File]::WriteAllText((Join-Path $raw ($name + '.txt')), $hdr + $body, $utf8)
  $status = 'ok'
  if ($r.Code -ne 0) { $status = "exit $($r.Code)" }
  if (-not $r.Out.Trim()) { $status += ' (no output)' }
  [void]$index.Add([pscustomobject]@{ Name = $name; Status = $status; Seconds = [math]::Round($sw.Elapsed.TotalSeconds,1); Command = $cmd })
  Write-Host ('{0,-24} {1}' -f $name, $status)
}

# ---------------------------------------------------------------- device detection
$devList = (& $adb devices -l) | Select-Object -Skip 1 | Where-Object { $_.Trim() }
$envText = "adb: $adb`n$((& $adb version) -join "`n")`n`ndevices:`n$($devList -join "`n")"
[IO.File]::WriteAllText((Join-Path $raw 'host_adb_environment.txt'), $envText, $utf8)
$ready = @($devList | Where-Object { $_ -match '^\S+\s+device\b' })
if ($ready.Count -eq 0) {
  $pnp = Get-PnpDevice -PresentOnly -ErrorAction SilentlyContinue | Where-Object { $_.InstanceId -match 'VID_1949|VID_18D1|VID_0E8D' } | ForEach-Object { "$($_.Status) $($_.FriendlyName) $($_.InstanceId)" }
  $msg = @"
NO AUTHORIZED ADB DEVICE FOUND.
adb devices: $($devList -join ' | ')
USB devices from Amazon/Google/MediaTek: $($pnp -join ' | ')
To connect:
 1. Plug the Echo's micro-USB port into this PC (data cable, ideally not through a hub/dock).
 2. On the Echo: unlock the screen; Settings > System > Developer options > Android debugging = on;
    pull down the notification shade, tap the USB notification, choose 'File transfer'.
 3. Accept 'Allow USB debugging?' on the Echo (tick 'Always allow from this computer').
 4. Re-run this script.
"@
  [IO.File]::WriteAllText((Join-Path $raw 'host_adb_environment.txt'), $envText + "`n`n" + $msg, $utf8)
  Write-Host $msg
  exit 2
}
if ($ready.Count -gt 1) { Write-Host 'More than one device connected; using the first.' }
$serial = ($ready[0] -split '\s+')[0]
$env:ANDROID_SERIAL = $serial
Write-Host "Device detected and authorized. Output: $out"

# ---------------------------------------------------------------- command catalogue (all read-only)
$cmds = @(
  # 1. identification / hardware
  @('getprop',               'getprop', 60),
  @('cpuinfo',               'cat /proc/cpuinfo', 30),
  @('cpu_topology_freq',     'echo possible=$(cat /sys/devices/system/cpu/possible) present=$(cat /sys/devices/system/cpu/present) online=$(cat /sys/devices/system/cpu/online); for c in /sys/devices/system/cpu/cpu[0-9]*; do echo $(basename $c) online=$(cat $c/online 2>/dev/null) cur=$(cat $c/cpufreq/scaling_cur_freq 2>/dev/null) hwmin=$(cat $c/cpufreq/cpuinfo_min_freq 2>/dev/null) hwmax=$(cat $c/cpufreq/cpuinfo_max_freq 2>/dev/null) min=$(cat $c/cpufreq/scaling_min_freq 2>/dev/null) max=$(cat $c/cpufreq/scaling_max_freq 2>/dev/null) gov=$(cat $c/cpufreq/scaling_governor 2>/dev/null); done; echo available_freqs=$(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_available_frequencies 2>/dev/null); echo available_governors=$(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors 2>/dev/null); ls /sys/devices/system/cpu/cpufreq/ 2>&1; cat /sys/devices/system/cpu/cpu0/cpufreq/stats/time_in_state 2>/dev/null', 30),
  @('gpu',                   'echo egl=$(getprop ro.hardware.egl) opengles=$(getprop ro.opengles.version); dumpsys SurfaceFlinger | grep -iE ''GLES|EGL version|refresh|vsync period|hwc''; ls /proc/gpufreq/ 2>&1; cat /proc/gpufreq/gpufreq_var_dump 2>&1 | head -20; cat /proc/gpufreq/gpufreq_opp_dump 2>&1 | head -20', 60),
  @('display',               'wm size; wm density; dumpsys display | grep -iE ''DisplayDeviceInfo|mBaseDisplayInfo|supportedModes|renderFrameRate|refreshRate|density|PhysicalDisplayInfo'' | head -40', 60),
  @('input_devices',         'cat /proc/bus/input/devices', 30),
  @('input_dumpsys',         'dumpsys input | grep -iE ''^ *[0-9]+: |Identifier|Classes|Sources|KeyLayoutFile|KeyCharacterMapFile|touch|Viewport|SurfaceWidth|SurfaceHeight'' | head -150', 60),
  @('leds_backlight',        'ls /sys/class/leds/ 2>&1; for f in brightness max_brightness; do echo lcd-backlight/$f=$(cat /sys/class/leds/lcd-backlight/$f 2>&1); done; echo screen_brightness=$(settings get system screen_brightness) screen_brightness_mode=$(settings get system screen_brightness_mode) screen_off_timeout=$(settings get system screen_off_timeout)', 30),
  @('sensors',               'dumpsys sensorservice | head -150', 60),
  @('audio_hw',              'cat /proc/asound/cards 2>&1; echo; cat /proc/asound/pcm 2>&1; echo; ls /dev/snd/ 2>&1', 30),
  # NOTE: 'dumpsys media.audio_flinger' is deliberately NOT run: on checkers its 'Hal stream dump' crashes the vendor
  # audio HAL and audioserver restarts (observed 2026-11-25 19:32:55). Use the policy/service dumps below instead.
  @('audio_policy',          'dumpsys media.audio_policy | grep -iE ''Device|devices|Mic|Speaker|input|output|Module'' | head -120', 60),
  @('audio_service',         'dumpsys audio | grep -iE ''mode|stream|volume|mute|mic|devices|ringer'' | head -80', 60),
  @('camera',                'dumpsys media.camera | head -80; ls -l /dev/video* 2>&1; pm list features | grep -i camera', 60),
  @('wifi',                  'dumpsys wifi | grep -iE ''Wi-Fi is|mWifiInfo|Supplicant state|RSSI|Frequency|Link speed|country|mScanResults|wifi_state|Verbose'' | head -40', 60),
  @('bluetooth',             'dumpsys bluetooth_manager | head -80', 60),
  @('telephony',             'dumpsys telephony.registry 2>&1 | head -25; echo; getprop | grep -iE ''ril\.|telephony|radio\.|gsm\.'' | head -40', 60),
  @('battery_power_supply',  'dumpsys battery; for p in /sys/class/power_supply/*; do echo == $p; cat $p/uevent 2>/dev/null; done', 30),
  @('features',              'pm list features', 30),
  # 2. operating system
  @('os_props',              'for p in ro.lineage.version ro.lineage.build.version ro.lineage.display.version ro.lineage.releasetype ro.build.version.release ro.build.version.sdk ro.build.version.security_patch ro.vendor.build.security_patch ro.build.fingerprint ro.build.type ro.build.tags ro.build.date ro.build.id ro.product.first_api_level ro.treble.enabled ro.boot.verifiedbootstate ro.boot.flash.locked ro.boot.veritymode ro.boot.vbmeta.device_state ro.boot.unlocked_kernel ro.secure ro.debuggable ro.adb.secure service.adb.root persist.sys.root_access ro.boot.selinux ro.config.low_ram ro.boot.hardware ro.board.platform ro.hardware ro.product.model ro.product.name ro.product.device ro.product.board ro.product.manufacturer ro.product.brand ro.product.cpu.abi ro.product.cpu.abilist ro.sf.lcd_density ro.build.ab_update ro.boot.slot_suffix ro.boot.lk_build_desc ro.boot.pl_build_desc ro.boot.bootreason sys.boot_completed dalvik.vm.heapsize dalvik.vm.heapgrowthlimit dalvik.vm.heapstartsize ro.zram.size ro.lmk.use_minfree_levels ro.lmk.use_psi; do echo $p=$(getprop $p); done; echo selinux=$(getenforce)', 30),
  @('kernel',                'uname -a; cat /proc/version; echo; cat /proc/cmdline 2>&1', 30),
  @('root_status',           'echo uid=$(id -u) context=$(id -Z 2>/dev/null); id; echo su=$(which su 2>/dev/null); ls -l /system/xbin/su /system/bin/su /sbin/su /debug_ramdisk/su 2>&1; pm list packages | grep -iE ''magisk|supersu|kernelsu|superuser|apatch'' || echo no_root_manager_package', 30),
  @('gapps',                 'pm list packages | grep -iE ''google|gms|vending|gsf|microg'' || echo no_google_packages', 30),
  @('recovery_hint',         'ls -l /dev/block/by-name/recovery /dev/block/by-name/swdl /dev/block/platform/soc/by-name/recovery 2>&1; ls -l /dev/block/platform/bootdevice/by-name/ 2>&1 | head -40', 30),
  # 3. memory
  @('meminfo_proc',          'cat /proc/meminfo', 30),
  @('free',                  'free -m 2>&1; free -k 2>&1', 30),
  @('dumpsys_meminfo',       'dumpsys meminfo', 120),
  @('swap_zram',             'cat /proc/swaps; for f in disksize comp_algorithm max_comp_streams mm_stat io_stat mem_limit; do echo zram0/$f=$(cat /sys/block/zram0/$f 2>&1); done; ls /sys/block/ | grep -i zram', 30),
  @('vm_tunables',           'for f in swappiness vfs_cache_pressure min_free_kbytes extra_free_kbytes watermark_scale_factor page-cluster dirty_ratio dirty_background_ratio overcommit_memory drop_caches; do echo vm.$f=$(cat /proc/sys/vm/$f 2>&1); done', 30),
  @('memory_pressure',       'for r in memory cpu io; do echo == $r; cat /proc/pressure/$r 2>&1; done; echo; grep -E ''pgscan|pgsteal|allocstall|pswpin|pswpout|pgmajfault|kswapd'' /proc/vmstat', 30),
  @('lmk_config',            'getprop | grep -iE ''lmk|low_ram|zram|swap|lmkd'' ; echo; ps -A -o PID,USER,RSS,NAME | grep -iE ''lmkd|kswapd|zram''; echo; for f in minfree adj; do echo lowmemorykiller/$f=$(cat /sys/module/lowmemorykiller/parameters/$f 2>&1); done', 30),
  @('procstats_1h',          'dumpsys procstats --hours 1', 120),
  # 4. storage
  @('df',                    'df -h; echo; df -k', 30),
  @('mounts',                'mount | grep -E ''mmcblk|dm-|loop| /data | /system| /vendor| /cache| /persist|tmpfs on /storage|fuse|sdcardfs''', 30),
  @('partitions',            'cat /proc/partitions', 30),
  @('diskstats',             'dumpsys diskstats', 120),
  @('storage_volumes',       'sm list-volumes all 2>&1; sm list-disks all 2>&1', 30),
  @('local_tmp',             'ls -la /data/local/tmp/ 2>&1', 30),
  # 5. applications / services
  @('packages_all',          'pm list packages -f -i -U', 60),
  @('packages_system',       'pm list packages -s', 60),
  @('packages_third_party',  'pm list packages -3 -f -i', 60),
  @('packages_disabled',     'pm list packages -d', 60),
  @('packages_enabled',      'pm list packages -e', 60),
  @('home_launcher',         'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2>&1; echo; cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2>&1', 30),
  @('ps',                    'ps -A -o PID,PPID,USER,RSS,VSZ,S,PCY,%CPU,TIME,NAME', 30),
  @('activity_services',     'dumpsys activity services | grep -E ''ServiceRecord\{|app=ProcessRecord|isForeground=true'' | head -400', 120),
  @('activity_lru',          'dumpsys activity lru', 60),
  @('activity_processes',    'dumpsys activity processes | grep -E ''^ *(Proc|PERS|Persistent|\*APP\*|APP\*)|curAdj|setProcState'' | head -200', 60),
  @('cpuinfo_dumpsys',       'dumpsys cpuinfo', 60),
  @('power_wakelocks',       'dumpsys power | grep -iE ''mWakefulness|mStayOn|Wake Locks|WakeLock|SuspendBlocker|mHolding|mIsPowered|mPlugType|PARTIAL_WAKE|FULL_WAKE|SCREEN_'' | head -80', 60),
  @('alarms',                'dumpsys alarm | head -150', 60),
  @('jobs',                  'dumpsys jobscheduler | grep -E ''JOB #|Pending queue|Active jobs|Ready jobs'' | head -80', 60),
  @('deviceidle',            'dumpsys deviceidle | head -40', 60),
  @('settings_selected',     'for k in window_animation_scale transition_animation_scale animator_duration_scale stay_on_while_plugged_in wifi_sleep_policy zram_enabled; do echo global.$k=$(settings get global $k); done; for k in doze_always_on doze_enabled night_display_activated; do echo secure.$k=$(settings get secure $k); done', 30),
  # 6. performance
  @('uptime_load',           'uptime; cat /proc/loadavg; cat /proc/uptime', 30),
  @('thermal',               'for z in /sys/class/thermal/thermal_zone*; do echo $(basename $z) type=$(cat $z/type 2>/dev/null) temp=$(cat $z/temp 2>/dev/null) policy=$(cat $z/policy 2>/dev/null); done; echo; dumpsys thermalservice 2>&1 | head -60', 60),
  @('dmesg_tail',            'dmesg 2>&1 | tail -250', 60)
)

foreach ($c in $cmds) { Save-Cmd $c[0] $c[1] $c[2] }

# ---------------------------------------------------------------- three idle snapshots ~10 s apart
$snap = 'date +%H:%M:%S; cat /proc/uptime /proc/loadavg; head -1 /proc/stat; grep -E ''^(MemTotal|MemFree|MemAvailable|Buffers|Cached|SwapTotal|SwapFree|Active\(file\)|Inactive\(file\)|Shmem|SReclaimable|Mlocked):'' /proc/meminfo; echo online=$(cat /sys/devices/system/cpu/online); for c in /sys/devices/system/cpu/cpu[0-9]*; do f=$(cat $c/cpufreq/scaling_cur_freq 2>/dev/null); echo $(basename $c)=${f:-offline}; done; for z in /sys/class/thermal/thermal_zone*; do echo $(cat $z/type)=$(cat $z/temp); done; echo == top; top -b -d 2 -n 2 -m 15'
for ($i = 1; $i -le 3; $i++) {
  $t0 = Get-Date
  Save-Cmd ('snapshot_' + $i) $snap 60
  if ($i -lt 3) { $wait = $SnapshotGapSeconds - ((Get-Date) - $t0).TotalSeconds; if ($wait -gt 0) { Start-Sleep -Milliseconds ([int]($wait * 1000)) } }
}

# ---------------------------------------------------------------- redaction (serial, MACs, SSIDs)
$ssids = New-Object System.Collections.Generic.HashSet[string]
foreach ($f in Get-ChildItem $raw -Filter *.txt) {
  $t = [IO.File]::ReadAllText($f.FullName)
  foreach ($m in [regex]::Matches($t, '(?i)\bSSID[:=]\s*"([^"]+)"')) { [void]$ssids.Add($m.Groups[1].Value) }
  if ($f.Name -eq 'wifi.txt') { foreach ($m in [regex]::Matches($t, '"([^"<>]{1,32})"\s+<?(?:[0-9a-f]{2}:){5}|"([^"<>]{1,32})"\s+<MAC>')) { foreach ($g in 1, 2) { if ($m.Groups[$g].Success) { [void]$ssids.Add($m.Groups[$g].Value) } } } }
}
foreach ($f in Get-ChildItem $raw -Filter *.txt) {
  $t = [IO.File]::ReadAllText($f.FullName)
  $t = $t.Replace($serial, '<SERIAL>')
  $t = [regex]::Replace($t, '(?i)\b([0-9a-f]{2}[:-]){5}[0-9a-f]{2}\b', '<MAC>')
  foreach ($s in $ssids) { if ($s.Length -ge 2 -and $s -ne '<unknown ssid>') { $t = $t.Replace($s, '<SSID>') } }
  [IO.File]::WriteAllText($f.FullName, $t, $utf8)
}
$index | Export-Csv (Join-Path $out 'index.csv') -NoTypeInformation -Encoding UTF8
Write-Host ("Collected {0} outputs; redacted serial, MAC addresses and {1} SSID(s). Folder: {2}" -f $index.Count, $ssids.Count, $out)
Set-Content -Path (Join-Path $root 'Echo Show Diagnostics\latest.txt') -Value $out -Encoding UTF8
