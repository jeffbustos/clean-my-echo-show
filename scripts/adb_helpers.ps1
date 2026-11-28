# adb_helpers.ps1 — dot-source this:  . "$PSScriptRoot\adb_helpers.ps1"
# Shared, binary/quote-safe ADB helpers for Windows PowerShell 5.1.
# Remote commands must not contain double quotes (use single quotes on the device side).

$script:ProjectRoot = Split-Path -Parent $PSScriptRoot
$script:Adb = Join-Path $script:ProjectRoot 'tools\platform-tools\adb.exe'
$script:Utf8 = New-Object Text.UTF8Encoding $false

function Invoke-AdbRaw([string]$argString, [int]$timeoutSec = 90) {
  $psi = New-Object System.Diagnostics.ProcessStartInfo
  $psi.FileName = $script:Adb; $psi.Arguments = $argString
  $psi.UseShellExecute = $false; $psi.RedirectStandardOutput = $true; $psi.RedirectStandardError = $true
  $psi.CreateNoWindow = $true
  $psi.StandardOutputEncoding = [Text.Encoding]::UTF8; $psi.StandardErrorEncoding = [Text.Encoding]::UTF8
  $p = [Diagnostics.Process]::Start($psi)
  $o = $p.StandardOutput.ReadToEndAsync(); $e = $p.StandardError.ReadToEndAsync()
  if (-not $p.WaitForExit($timeoutSec * 1000)) { try { $p.Kill() } catch {}; return [pscustomobject]@{ Out = ''; Err = "TIMEOUT ${timeoutSec}s"; Code = -1 } }
  $p.WaitForExit()
  return [pscustomobject]@{ Out = $o.Result; Err = $e.Result; Code = $p.ExitCode }
}

# Run a shell command on the device and return stdout (trimmed of CR).
function Invoke-AdbShell([string]$cmd, [int]$timeoutSec = 90) {
  $r = Invoke-AdbRaw ('shell ' + $cmd) $timeoutSec
  return ($r.Out -replace "`r", '')
}

# Run and save to a file with a header; returns the result object.
function Save-AdbShell([string]$path, [string]$cmd, [int]$timeoutSec = 90) {
  $r = Invoke-AdbRaw ('shell ' + $cmd) $timeoutSec
  $hdr = "# command: adb shell $cmd`n# exit: $($r.Code)   collected: $(Get-Date -Format s)`n"
  $body = ($r.Out -replace "`r", '')
  if ($r.Err -and $r.Err.Trim()) { $body += "`n# stderr:`n" + $r.Err }
  [IO.File]::WriteAllText($path, $hdr + $body, $script:Utf8)
  return $r
}

# Functional health snapshot used to validate every optimization step (booleans must stay true; pids must not change).
function Get-Health {
  $h = [ordered]@{}
  foreach ($p in 'system_server', 'com.android.systemui', 'com.android.phone', 'com.android.bluetooth', 'surfaceflinger', 'audioserver', 'android.hardware.audio.service', 'com.android.launcher3') {
    $h["pid:$p"] = (Invoke-AdbShell "pidof $p").Trim()
  }
  $h['wifi_enabled']   = [bool]((Invoke-AdbShell 'dumpsys wifi | grep -c ''Wi-Fi is enabled''').Trim() -ne '0')
  $h['wlan0_ipv4']     = [bool]((Invoke-AdbShell 'ip -4 addr show wlan0 | grep -c inet').Trim() -ne '0')
  $gw = (Invoke-AdbShell 'ip route show table all | grep default | grep wlan0 | head -1').Trim() -split '\s+'
  $h['gateway_ping']   = if ($gw.Count -ge 3) { [bool]((Invoke-AdbShell ("ping -c 2 -W 2 " + $gw[2] + " | grep -c 'bytes from'")).Trim() -ne '0') } else { $false }
  $h['bt_state_on']    = [bool]((Invoke-AdbShell 'dumpsys bluetooth_manager | grep -c ''state: ON''').Trim() -ne '0')
  $h['bt_a2dp_sink']   = [bool]((Invoke-AdbShell 'dumpsys activity services com.android.bluetooth | grep -c A2dpSinkService').Trim() -ne '0')
  $h['bt_gatt']        = [bool]((Invoke-AdbShell 'dumpsys activity services com.android.bluetooth | grep -c GattService').Trim() -ne '0')
  $h['audio_flinger']  = [bool]((Invoke-AdbShell 'service check media.audio_flinger').Contains(': found'))
  $h['audio_policy']   = [bool]((Invoke-AdbShell 'service check media.audio_policy').Contains(': found'))
  $h['camera_service'] = [bool]((Invoke-AdbShell 'service check media.camera').Contains(': found'))
  $h['keystore']       = [bool]((Invoke-AdbShell 'service check android.security.keystore').Contains(': found'))
  $h['light_sensor']   = [bool]((Invoke-AdbShell 'dumpsys sensorservice | grep -c ''Light Sensor''').Trim() -ne '0')
  $h['touch_device']   = [bool]((Invoke-AdbShell 'grep -c goodix-ts /proc/bus/input/devices').Trim() -ne '0')
  $kc = 0; [void][int]::TryParse((Invoke-AdbShell 'grep -cE ''gpio-keys|mtk-kpd'' /proc/bus/input/devices').Trim(), [ref]$kc)
  $h['keys_devices']   = [bool]($kc -ge 2)
  $h['echoparts_on']   = [bool]((Invoke-AdbShell 'pm list packages -e org.lineageos.echoparts').Contains('org.lineageos.echoparts'))
  $h['doze_component'] = [bool]((Invoke-AdbShell 'dumpsys activity services com.android.systemui | grep -c DozeService').Trim() -ne '0')
  $h['pm_ok']          = [bool]((Invoke-AdbShell 'pm path android').Contains('framework-res.apk'))
  return $h
}
# $ignorePids: after a reboot every pid changes by design; then only "a process that existed is now missing" counts.
function Compare-Health($before, $after, [switch]$ignorePids) {
  $problems = @()
  foreach ($k in @($before.Keys)) {
    if ($k -like 'pid:*') {
      if ($ignorePids) { if ($before[$k] -and -not $after[$k]) { $problems += "$k missing (process not running)" } }
      elseif ($before[$k] -and $after[$k] -ne $before[$k]) { $problems += "$k changed ($($before[$k]) -> $($after[$k])): process restarted or died" }
    } elseif ($before[$k] -eq $true -and $after[$k] -ne $true) { $problems += "$k regressed (true -> $($after[$k]))" }
  }
  return $problems
}
function Get-DeviceTime { return (Invoke-AdbShell 'date +%m-%d\ %H:%M:%S.000').Trim() }

function Wait-AdbBoot([int]$timeoutSec = 240) {
  $deadline = (Get-Date).AddSeconds($timeoutSec)
  & $script:Adb wait-for-device | Out-Null
  while ((Get-Date) -lt $deadline) {
    if ((Invoke-AdbShell 'getprop sys.boot_completed').Trim() -eq '1') { return $true }
    Start-Sleep -Seconds 3
  }
  return $false
}
