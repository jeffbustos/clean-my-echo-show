<#
  verify_backup.ps1 — re-hash every file listed in a backup's SHA256SUMS and compare (host-only, no device needed).
  Usage: powershell -ExecutionPolicy Bypass -File scripts\verify_backup.ps1 [path\to\backups\<folder>]
  Default folder: the one named in logs\latest_backup.txt
#>
param([string]$Folder)
$root = Split-Path -Parent $PSScriptRoot
if (-not $Folder) { $Folder = (Get-Content (Join-Path $root 'logs\latest_backup.txt') -TotalCount 1).Trim() }
$sums = Join-Path $Folder 'SHA256SUMS'
if (-not (Test-Path $sums)) { Write-Host "No SHA256SUMS in $Folder"; exit 1 }
$fail = 0; $n = 0
foreach ($line in Get-Content $sums) {
  if ($line -notmatch '^([0-9a-f]{64}) \*(.+)$') { continue }
  $want = $Matches[1]; $rel = $Matches[2]; $n++
  $path = Join-Path $Folder ($rel -replace '/', '\')
  if (-not (Test-Path $path)) { Write-Host "MISSING  $rel"; $fail++; continue }
  $got = (Get-FileHash -Algorithm SHA256 $path).Hash.ToLower()
  if ($got -eq $want) { Write-Host ("OK       {0}  ({1:N0} bytes)" -f $rel, (Get-Item $path).Length) }
  else { Write-Host "MISMATCH $rel  expected $want got $got"; $fail++ }
}
Write-Host ("{0} files checked, {1} problems" -f $n, $fail)
if ($fail) { exit 2 }
