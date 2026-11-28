<#
  optimize_apply.ps1 — apply (or roll back) one approved optimization group with health validation.
  Every change is logged to Optimization\change_log.csv and Optimization\CHANGELOG.md with its original state
  and the exact rollback command. If validation fails, the group is rolled back automatically.

  Usage:
    powershell -ExecutionPolicy Bypass -File scripts\optimize_apply.ps1 -Group <name> [-Rollback] [-ObserveSec 90]
  Groups:
    G1_tmp_cleanup      delete leftover diagnostic scripts in /data/local/tmp
    G2_low_risk_apps    disable printing stack, Easter egg, Traceur, ManagedProvisioning, DSU loader
    G3_wap_push         disable com.android.smspush (WAP push; running on a modem-less device)
    G4_animations       window/transition/animator scales 1.0 -> 0.5
    G5_secure_element   controlled disable test of com.android.se (persistent, no SE hardware)
#>
param(
  [Parameter(Mandatory = $true)][ValidateSet('G1_tmp_cleanup', 'G2_low_risk_apps', 'G3_wap_push', 'G4_animations', 'G5_secure_element')][string]$Group,
  [switch]$Rollback,
  [int]$ObserveSec = 90,
  [string]$Only = ''   # optional comma-separated subset of the group's items (e.g. roll back one package)
)
. "$PSScriptRoot\adb_helpers.ps1"
$ErrorActionPreference = 'Continue'
$opt = Join-Path $script:ProjectRoot 'Optimization'
$csv = Join-Path $opt 'change_log.csv'
$md  = Join-Path $opt 'CHANGELOG.md'
$vdir = Join-Path $opt ('state\validation_' + $Group + '_' + $(if ($Rollback) { 'rollback_' } else { '' }) + (Get-Date -Format 'yyyyMMdd_HHmmss'))
New-Item -ItemType Directory -Force $vdir | Out-Null
function Write-Log([string]$m) { $l = '[{0}] {1}' -f (Get-Date -Format 'HH:mm:ss'), $m; Write-Host $l; Add-Content (Join-Path $vdir 'run.log') $l -Encoding UTF8 }

$groups = @{
  'G1_tmp_cleanup'    = @{ Kind = 'files'; Items = @('/data/local/tmp/bl_sample.sh', '/data/local/tmp/display_diag.sh', '/data/local/tmp/flicker_ab.sh') }
  'G2_low_risk_apps'  = @{ Kind = 'pkg'; Items = @('com.android.printspooler', 'com.android.bips', 'com.android.printservice.recommendation', 'com.android.egg', 'com.android.traceur', 'com.android.managedprovisioning', 'com.android.dynsystem') }
  'G3_wap_push'       = @{ Kind = 'pkg'; Items = @('com.android.smspush') }
  'G4_animations'     = @{ Kind = 'setting'; Items = @('window_animation_scale', 'transition_animation_scale', 'animator_duration_scale'); New = '0.5' }
  'G5_secure_element' = @{ Kind = 'pkg'; Items = @('com.android.se') }
}
$g = $groups[$Group]
if ($Only) {
  $want = @($Only -split '[,; ]+' | Where-Object { $_ })
  $bad = @($want | Where-Object { $g.Items -notcontains $_ })
  if ($bad.Count) { Write-Host "ERROR: not in group $Group : $($bad -join ', ')"; exit 1 }
  $g = @{ Kind = $g.Kind; Items = $want; New = $g.New }
}

# Get-Health, Compare-Health and Get-DeviceTime live in adb_helpers.ps1 (shared with post_reboot_check.ps1).

function Add-ChangeRecord($item, $action, $orig, $new, $rollbackCmd, $result) {
  if (-not (Test-Path $csv)) { 'Timestamp,Group,Item,Action,OriginalState,NewState,RollbackCommand,Result' | Set-Content $csv -Encoding UTF8 }
  $line = '"{0}","{1}","{2}","{3}","{4}","{5}","{6}","{7}"' -f (Get-Date -Format s), $Group, $item, $action, $orig, $new, $rollbackCmd, $result
  Add-Content $csv $line -Encoding UTF8
}

# ------------------------------------------------------------------ run
if ("$(& $script:Adb get-state)".Trim() -ne 'device') { Write-Log 'ERROR: no authorized ADB device'; exit 1 }
$mode = if ($Rollback) { 'ROLLBACK' } else { 'APPLY' }
Write-Log "=== $mode $Group"
$before = Get-Health
$before | ConvertTo-Json | Set-Content (Join-Path $vdir 'health_before.json') -Encoding UTF8
$t0 = Get-DeviceTime
$applied = @()

foreach ($item in $g.Items) {
  switch ($g.Kind) {
    'pkg' {
      $orig = if (((Invoke-AdbShell "pm list packages -d $item") -split "`n" | ForEach-Object { $_.Trim() }) -contains "package:$item") { 'disabled' } else { 'enabled' }
      if ($Rollback) { $o = (Invoke-AdbShell "pm enable $item").Trim(); $new = 'enabled'; $rb = "pm disable-user --user 0 $item" }
      else { $o = (Invoke-AdbShell "pm disable-user --user 0 $item").Trim(); $new = 'disabled-user'; $rb = "adb shell pm enable $item" }
      Write-Log "  $item : $orig -> $o"
      Add-ChangeRecord $item $(if ($Rollback) { 'enable' } else { 'disable-user' }) $orig $new $rb $o
      $applied += $item
    }
    'setting' {
      $orig = (Invoke-AdbShell "settings get global $item").Trim()
      $val = if ($Rollback) { '1.0' } else { $g.New }
      Invoke-AdbShell "settings put global $item $val" | Out-Null
      $now = (Invoke-AdbShell "settings get global $item").Trim()
      Write-Log "  global.$item : $orig -> $now"
      Add-ChangeRecord "global.$item" 'settings put' $orig $now "adb shell settings put global $item $orig" 'ok'
      $applied += $item
    }
    'files' {
      if ($Rollback) {
        $local = Join-Path $PSScriptRoot ('device\' + (Split-Path $item -Leaf))
        & $script:Adb push $local $item | Out-Null
        Write-Log "  restored $item from $local"
        Add-ChangeRecord $item 'push' 'absent' 'present' "adb shell rm $item" 'restored'
      } else {
        $sha = ((Invoke-AdbShell "sha256sum $item").Trim() -split '\s+')[0]
        $o = (Invoke-AdbShell "rm $item && echo removed").Trim()
        Write-Log "  $item (sha256 $sha) : $o"
        Add-ChangeRecord $item 'rm' "present sha256=$sha" 'absent' "adb push scripts\device\$(Split-Path $item -Leaf) $item" $o
      }
      $applied += $item
    }
  }
}

Write-Log "Observing $ObserveSec s for crashes/regressions"
Start-Sleep -Seconds $ObserveSec
$after = Get-Health
$after | ConvertTo-Json | Set-Content (Join-Path $vdir 'health_after.json') -Encoding UTF8
$crash = Invoke-AdbShell "logcat -b crash -d -T '$t0'" 60
$errs  = Invoke-AdbShell "logcat -d -T '$t0' *:E" 60
[IO.File]::WriteAllText((Join-Path $vdir 'logcat_crash.txt'), $crash, $script:Utf8)
[IO.File]::WriteAllText((Join-Path $vdir 'logcat_errors.txt'), $errs, $script:Utf8)
$related = ($errs -split "`n") | Where-Object { $_ -match 'FATAL|AndroidRuntime|has died|ANR in|NoSuchElement|SecureElement|WapPush|smspush|PrintSpooler|printspooler|Traceur|ManagedProvisioning|dynsystem|bips' }
$problems = @(Compare-Health $before $after)
$crashLines = @(($crash -split "`n") | Where-Object { $_ -match 'FATAL|beginning of crash|Abort message|signal \d' })
if ($crashLines.Count -gt 0) { $problems += "crash buffer has $($crashLines.Count) new crash line(s)" }
Write-Log ("Related error lines: {0}" -f @($related).Count)
foreach ($r in ($related | Select-Object -First 15)) { Write-Log "    $r" }

if ($problems.Count -eq 0) {
  Write-Log "VALIDATION PASSED for $mode $Group"
  $status = 'PASSED'
} else {
  Write-Log "VALIDATION FAILED for $mode $Group :"
  foreach ($p in $problems) { Write-Log "  - $p" }
  $status = 'FAILED'
  if (-not $Rollback) {
    Write-Log 'Auto-rolling back this group'
    foreach ($item in $applied) {
      switch ($g.Kind) {
        'pkg'     { Invoke-AdbShell "pm enable $item" | Out-Null; Add-ChangeRecord $item 'auto-rollback enable' 'disabled-user' 'enabled' '' 'auto-rollback' }
        'setting' { Invoke-AdbShell "settings put global $item 1.0" | Out-Null; Add-ChangeRecord "global.$item" 'auto-rollback' $g.New '1.0' '' 'auto-rollback' }
        'files'   { $local = Join-Path $PSScriptRoot ('device\' + (Split-Path $item -Leaf)); & $script:Adb push $local $item | Out-Null; Add-ChangeRecord $item 'auto-rollback push' 'absent' 'present' '' 'auto-rollback' }
      }
    }
    $status = 'FAILED-ROLLED-BACK'
  }
}
$summary = [ordered]@{ Group = $Group; Mode = $mode; Status = $status; Items = $applied; Problems = $problems; RelatedErrorLines = @($related).Count; ValidationDir = $vdir }
$summary | ConvertTo-Json -Depth 4 | Set-Content (Join-Path $vdir 'summary.json') -Encoding UTF8
Write-Log "=== $mode $Group : $status"
if ($status -ne 'PASSED') { exit 3 }
