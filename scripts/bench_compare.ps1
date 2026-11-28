<#
  bench_compare.ps1 — compare two bench_run.ps1 result folders (summary.csv) mark by mark and print a Markdown table.
  Usage: powershell -ExecutionPolicy Bypass -File scripts\bench_compare.ps1 -Before <folder> -After <folder> [-Out file.md]
#>
param([Parameter(Mandatory = $true)][string]$Before, [Parameter(Mandatory = $true)][string]$After, [string]$Out = '')
$b = @(Import-Csv (Join-Path $Before 'summary.csv'))
$a = @(Import-Csv (Join-Path $After 'summary.csv'))
$metrics = @(
  @{ K = 'MemAvailable_kB'; N = 'MemAvailable (MB)'; S = 1024 }, @{ K = 'MemFree_kB'; N = 'MemFree (MB)'; S = 1024 },
  @{ K = 'Cached_kB'; N = 'Page cache (MB)'; S = 1024 }, @{ K = 'AnonPages_kB'; N = 'Anon pages (MB)'; S = 1024 },
  @{ K = 'SwapUsed_kB'; N = 'Swap used (MB)'; S = 1024 }, @{ K = 'Zram_mem_kB'; N = 'zram RAM cost (MB)'; S = 1024 },
  @{ K = 'AndroidUsedRAM_kB'; N = 'Android "Used RAM" (MB)'; S = 1024 }, @{ K = 'LostRAM_kB'; N = 'Android "Lost RAM" (MB)'; S = 1024 },
  @{ K = 'Launcher_PSS_kB'; N = 'Trebuchet PSS (MB)'; S = 1024 }, @{ K = 'Processes'; N = 'Processes'; S = 1 },
  @{ K = 'ServiceRecords'; N = 'Running services'; S = 1 }, @{ K = 'CPU_busy_pct'; N = 'CPU busy (%)'; S = 1 },
  @{ K = 'PSI_mem_some_avg60'; N = 'PSI mem some avg60'; S = 1 }, @{ K = 'LmkKills_events'; N = 'LMK kills'; S = 1 },
  @{ K = 'Temp_case_C'; N = 'Case temp (C)'; S = 1 }, @{ K = 'Temp_cpu_C'; N = 'CPU temp (C)'; S = 1 },
  @{ K = 'Uptime_s'; N = 'Uptime (h)'; S = 3600 })
function Get-Num($row, $k, $s) { $v = 0.0; if ($row -and [double]::TryParse(($row.$k -replace ',', ''), [Globalization.NumberStyles]::Float, [Globalization.CultureInfo]::InvariantCulture, [ref]$v)) { return $v / $s } return $null }
function Get-Mean($rows, $k, $s) { $vals = @($rows | ForEach-Object { Get-Num $_ $k $s } | Where-Object { $_ -ne $null }); if ($vals.Count) { return ($vals | Measure-Object -Average).Average } return $null }
function Format-N($v) { if ($v -eq $null) { return 'n/a' } return $v.ToString('0.##', [Globalization.CultureInfo]::InvariantCulture) }

$sb = New-Object Text.StringBuilder
[void]$sb.AppendLine("Before: ``$(Split-Path $Before -Leaf)``, After: ``$(Split-Path $After -Leaf)``")
[void]$sb.AppendLine('')
[void]$sb.AppendLine('### Mean over all idle marks')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('| Metric | Before | After | Change |')
[void]$sb.AppendLine('|---|---|---|---|')
foreach ($m in $metrics) {
  $x = Get-Mean $b $m.K $m.S; $y = Get-Mean $a $m.K $m.S
  $d = if ($x -ne $null -and $y -ne $null) { $y - $x } else { $null }
  $ds = if ($d -eq $null) { 'n/a' } elseif ($d -gt 0) { '+' + (Format-N $d) } else { Format-N $d }
  [void]$sb.AppendLine("| $($m.N) | $(Format-N $x) | $(Format-N $y) | $ds |")
}
[void]$sb.AppendLine('')
[void]$sb.AppendLine('### Per mark (MemAvailable MB / CPU % / case C)')
[void]$sb.AppendLine('')
[void]$sb.AppendLine('| Mark | Before | After |')
[void]$sb.AppendLine('|---|---|---|')
foreach ($mark in @($b.Mark + $a.Mark | Select-Object -Unique)) {
  $rb = $b | Where-Object { $_.Mark -eq $mark } | Select-Object -First 1; $ra = $a | Where-Object { $_.Mark -eq $mark } | Select-Object -First 1
  $fb = if ($rb) { '{0} / {1} / {2}' -f (Format-N (Get-Num $rb 'MemAvailable_kB' 1024)), (Format-N (Get-Num $rb 'CPU_busy_pct' 1)), (Format-N (Get-Num $rb 'Temp_case_C' 1)) } else { '-' }
  $fa = if ($ra) { '{0} / {1} / {2}' -f (Format-N (Get-Num $ra 'MemAvailable_kB' 1024)), (Format-N (Get-Num $ra 'CPU_busy_pct' 1)), (Format-N (Get-Num $ra 'Temp_case_C' 1)) } else { '-' }
  [void]$sb.AppendLine("| $mark | $fb | $fa |")
}
$text = $sb.ToString()
if ($Out) { [IO.File]::WriteAllText($Out, $text, (New-Object Text.UTF8Encoding $false)) }
$text
