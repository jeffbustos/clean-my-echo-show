<#
  hw_validation.ps1 — live observation helpers for the physical hardware check (owner at the device, I watch over ADB).
  Read-only except -Test audio (starts a stock sound in a player app). Never uses dumpsys media.audio_flinger / media.camera.
  Usage: powershell -ExecutionPolicy Bypass -File scripts\hw_validation.ps1 -Test <name> [-Seconds 15]
    health    functional snapshot (same as the optimization validator)
    touch     owner taps 4 corners + centre, then swipes      -> touch coordinates range, number of touches
    keys      owner presses Vol+, Vol-, Mute, slides shutter  -> EV_KEY / EV_SW events per input device
    light     owner covers the sensor, then shines a light    -> ambient lux + backlight samples every second
    power     owner short-presses Mute, waits for AOD, wakes  -> wakefulness / display state every second
    bt        Bluetooth snapshot (state, profiles mask, A2DP sink/source, media sessions)
    audio     plays a stock ringtone through the default player (screen must be unlocked)
    camera    owner opens Camera / toggles shutter            -> camera open/close lines from logcat
    gating    privacy (mic gating) state readout before/after the owner toggles privacy
#>
param(
  [Parameter(Mandatory = $true)][ValidateSet('health', 'input', 'touch', 'keys', 'light', 'power', 'bt', 'audio', 'camera', 'gating')][string]$Test,
  [int]$Seconds = 15
)
. "$PSScriptRoot\adb_helpers.ps1"
$ErrorActionPreference = 'Continue'
$out = Join-Path $script:ProjectRoot ('Optimization\state\hw_validation_' + (Get-Date -Format 'yyyyMMdd'))
New-Item -ItemType Directory -Force $out | Out-Null
$stamp = Get-Date -Format 'HHmmss'
function Save-Text([string]$name, [string]$text) { [IO.File]::WriteAllText((Join-Path $out "$($Test)_$($stamp)_$name.txt"), $text, $script:Utf8) }
function Write-Step([string]$m) { Write-Host ('[{0}] {1}' -f (Get-Date -Format 'HH:mm:ss'), $m) }
function Get-InputDevices {
  # returns name -> /dev/input/eventN from /proc/bus/input/devices
  $map = @{}; $name = $null
  foreach ($l in ((Invoke-AdbShell 'cat /proc/bus/input/devices') -split "`n")) {
    if ($l -match '^N: Name=.(.+).$') { $name = $Matches[1] }
    elseif ($l -match '^H: Handlers=.*\b(event\d+)\b' -and $name) { $map[$name] = '/dev/input/' + $Matches[1]; $name = $null }
  }
  return $map
}
if ("$(& $script:Adb get-state)".Trim() -ne 'device') { Write-Step 'ERROR: no authorized ADB device'; exit 1 }

switch ($Test) {
  'health' {
    $h = Get-Health; $h | ConvertTo-Json | Tee-Object -Variable j | Out-Null; Save-Text 'health' $j
    $bad = @($h.Keys | Where-Object { $_ -notlike 'pid:*' -and $h[$_] -ne $true })
    Write-Step $(if ($bad.Count) { "Problems: $($bad -join ', ')" } else { 'All functional checks true' })
  }
  'input' {
    # touch + keys + switches in one capture (all input devices)
    Write-Step "Recording all input devices for $Seconds s..."
    # -tt = remote pty: getevent's stdout is then line-buffered, so nothing is lost when timeout stops it
    $raw = ((Invoke-AdbRaw "shell -tt timeout $Seconds getevent -lt" ($Seconds + 15)).Out -replace "`r", ''); Save-Text 'getevent' $raw
    $devs = Get-InputDevices; $rev = @{}; foreach ($k in $devs.Keys) { $rev[$devs[$k]] = $k }
    # getevent -t prefixes "[ seconds] " before the device path, so match the path anywhere in the line
    $tdev = $devs['goodix-ts']; $tl = (($raw -split "`n") | Where-Object { $_.Contains("$($tdev):") }) -join "`n"
    $xs = @([regex]::Matches($tl, 'ABS_MT_POSITION_X\s+([0-9a-f]{8})') | ForEach-Object { [Convert]::ToInt32($_.Groups[1].Value, 16) })
    $ys = @([regex]::Matches($tl, 'ABS_MT_POSITION_Y\s+([0-9a-f]{8})') | ForEach-Object { [Convert]::ToInt32($_.Groups[1].Value, 16) })
    # Goodix uses multitouch protocol B: a touch starts with a tracking id other than ffffffff (no BTN_TOUCH)
    $downs = ([regex]::Matches($tl, 'ABS_MT_TRACKING_ID\s+(?!ffffffff)[0-9a-f]{8}')).Count
    if ($xs.Count -and $ys.Count) {
      Write-Step ("TOUCH: {0} touches; X {1}..{2}, Y {3}..{4} (panel 960x480)" -f $downs, ($xs | Measure-Object -Minimum).Minimum, ($xs | Measure-Object -Maximum).Maximum, ($ys | Measure-Object -Minimum).Minimum, ($ys | Measure-Object -Maximum).Maximum)
      # which screen regions were reached (3x3 grid)
      $cells = @{}; $n = [Math]::Min($xs.Count, $ys.Count); for ($i = 0; $i -lt $n; $i++) { $cells['{0}{1}' -f [Math]::Min(2, [int]($ys[$i] / 160)), [Math]::Min(2, [int]($xs[$i] / 320))] = 1 }
      Write-Step ("TOUCH: grid cells reached (row,col of 3x3): {0}" -f (($cells.Keys | Sort-Object) -join ' '))
    } else { Write-Step 'TOUCH: no coordinates recorded' }
    $ev = @(($raw -split "`n") | Where-Object { $_ -match '(EV_KEY|EV_SW)' -and $_ -notmatch 'BTN_TOUCH|BTN_TOOL' })
    foreach ($e in $ev) { if ($e -match '(/dev/input/event\d+):\s+(EV_\w+)\s+(\w+)\s+(\w+)') { Write-Step ("KEY: {0,-12} {1} {2} {3}" -f $rev[$Matches[1]], $Matches[2], $Matches[3], $Matches[4]) } }
    if (-not $ev.Count) { Write-Step 'KEY: no key/switch events recorded' }
  }
  'touch' {
    $dev = (Get-InputDevices)['goodix-ts']
    Write-Step "Touchscreen $dev. Tap the 4 corners and the centre, then swipe. Recording $Seconds s..."
    $raw = Invoke-AdbShell "timeout $Seconds getevent -lt $dev" ($Seconds + 15); Save-Text 'getevent' $raw
    $xs = @([regex]::Matches($raw, 'ABS_MT_POSITION_X\s+([0-9a-f]{8})') | ForEach-Object { [Convert]::ToInt32($_.Groups[1].Value, 16) })
    $ys = @([regex]::Matches($raw, 'ABS_MT_POSITION_Y\s+([0-9a-f]{8})') | ForEach-Object { [Convert]::ToInt32($_.Groups[1].Value, 16) })
    $downs = ([regex]::Matches($raw, 'BTN_TOUCH\s+DOWN')).Count
    if ($xs.Count -and $ys.Count) {
      Write-Step ("Touches: {0}; X {1}..{2}, Y {3}..{4} (panel 960x480)" -f $downs, ($xs | Measure-Object -Minimum).Minimum, ($xs | Measure-Object -Maximum).Maximum, ($ys | Measure-Object -Minimum).Minimum, ($ys | Measure-Object -Maximum).Maximum)
    } else { Write-Step 'No touch coordinates recorded' }
  }
  'keys' {
    Write-Step "Press Vol+, Vol-, short Mute, hold Mute ~2 s, slide the camera shutter closed/open. Recording $Seconds s..."
    $raw = Invoke-AdbShell "timeout $Seconds getevent -lt" ($Seconds + 15); Save-Text 'getevent' $raw
    $devs = Get-InputDevices; $rev = @{}; foreach ($k in $devs.Keys) { $rev[$devs[$k]] = $k }
    $ev = @(($raw -split "`n") | Where-Object { $_ -match '(EV_KEY|EV_SW)' -and $_ -notmatch 'BTN_TOUCH|BTN_TOOL' })
    foreach ($e in $ev) { if ($e -match '(/dev/input/event\d+):\s+(EV_\w+)\s+(\w+)\s+(\w+)') { Write-Step ("  {0,-12} {1} {2} {3}" -f $rev[$Matches[1]], $Matches[2], $Matches[3], $Matches[4]) } }
    if (-not $ev.Count) { Write-Step 'No key/switch events recorded' }
  }
  'light' {
    Write-Step "Cover the light sensor for ~5 s, then shine a light at it. Sampling every second for $Seconds s..."
    $raw = Invoke-AdbShell ("for i in `$(seq 1 $Seconds); do echo T=`$i lux=`$(dumpsys display | grep -m1 -oE 'mAmbientLux=[0-9.]+') bl=`$(cat /sys/class/leds/lcd-backlight/brightness); sleep 1; done") ($Seconds * 3 + 20)
    Save-Text 'samples' $raw; ($raw -split "`n") | Where-Object { $_ } | ForEach-Object { Write-Step "  $_" }
  }
  'power' {
    Write-Step "Short-press Mute (screen off -> AOD clock), wait ~5 s, then wake it. Sampling every second for $Seconds s..."
    $raw = Invoke-AdbShell ("for i in `$(seq 1 $Seconds); do echo T=`$i `$(dumpsys power | grep -m1 -oE 'mWakefulness=[A-Za-z]+') `$(dumpsys power | grep -m1 -oE 'Display Power: state=[A-Z_]+') bl=`$(cat /sys/class/leds/lcd-backlight/brightness); sleep 1; done") ($Seconds * 3 + 20)
    Save-Text 'samples' $raw; ($raw -split "`n") | Where-Object { $_ } | ForEach-Object { Write-Step "  $_" }
  }
  'bt' {
    $full = Invoke-AdbShell 'dumpsys bluetooth_manager' 60; Save-Text 'bluetooth_manager' $full
    $ms = Invoke-AdbShell 'dumpsys media_session' 30; Save-Text 'media_session' $ms
    Write-Step ("disabled_profiles={0} (8196 = sink mode)" -f (Invoke-AdbShell 'settings get global bluetooth_disabled_profiles').Trim())
    ($full -split "`n") | Where-Object { $_ -match '^\s*(state:|enabled:|address:)|A2dpSink|A2dpService|AvrcpController|Connected|mConnectionState|Bonded devices' } |
      Select-Object -First 25 | ForEach-Object { Write-Step ("  " + ($_.Trim() -replace '([0-9A-F]{2}:){5}[0-9A-F]{2}', 'XX:XX:XX:XX:XX:XX')) }
    ($ms -split "`n") | Where-Object { $_ -match 'package=|active=|state=PlaybackState' } | Select-Object -First 12 | ForEach-Object { Write-Step "  $($_.Trim())" }
  }
  'audio' {
    $f = ((Invoke-AdbShell 'ls /system/media/audio/ringtones/ | head -1').Trim())
    if (-not $f) { Write-Step 'No stock ringtone found'; break }
    Write-Step "Playing /system/media/audio/ringtones/$f (choose a player if asked). Listen for clear sound; try the volume keys."
    Invoke-AdbShell "am start -a android.intent.action.VIEW -t audio/ogg -d file:///system/media/audio/ringtones/$f" | ForEach-Object { Write-Step "  $_" }
    Start-Sleep -Seconds 4
    $a = Invoke-AdbShell 'dumpsys audio' 60; Save-Text 'dumpsys_audio' $a
    ($a -split "`n") | Where-Object { $_ -match 'state:started|- STREAM_MUSIC:|Muted: |mode: ' } | Select-Object -First 8 | ForEach-Object { Write-Step "  $($_.Trim())" }
  }
  'camera' {
    $t0 = Get-DeviceTime
    Write-Step "Open the Camera app, check the preview, slide the shutter closed and open, close the app. Watching $Seconds s..."
    Start-Sleep -Seconds $Seconds
    $raw = Invoke-AdbShell "logcat -d -T '$t0' | grep -iE 'CameraService|Camera2|camera.*(open|close|connect|disconnect)|shutter|privacy'" 60; Save-Text 'logcat' $raw
    ($raw -split "`n") | Where-Object { $_ } | Select-Object -First 25 | ForEach-Object { Write-Step "  $_" }
  }
  'gating' {
    $r = Invoke-AdbShell 'for f in /sys/devices/platform/amazon-gating/state /sys/devices/platform/amazon-gating/enable; do echo $f=$(cat $f 2>&1); done'
    Save-Text 'state' $r; ($r -split "`n") | Where-Object { $_ } | ForEach-Object { Write-Step "  $_" }
  }
}
