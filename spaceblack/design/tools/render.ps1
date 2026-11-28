<#
  render.ps1 — render Space Black HTML design sources to PNG at exact native size with headless Edge.
  Usage: powershell -ExecutionPolicy Bypass -File render.ps1 -Page home.html [-Query 'f=Inter'] -Out <png> [-Width 960] [-Height 480]
  Fonts and textures load from local files; a short virtual-time budget lets web fonts finish loading before the capture.
#>
param(
  [Parameter(Mandatory = $true)][string]$Page,
  [string]$Query = '',
  [Parameter(Mandatory = $true)][string]$Out,
  [int]$Width = 960, [int]$Height = 480
)
$edge = "${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe"
if (-not (Test-Path $edge)) { $edge = "$env:ProgramFiles\Google\Chrome\Application\chrome.exe" }
$src = Join-Path (Join-Path $PSScriptRoot '..\src') $Page
$uri = ([Uri][IO.Path]::GetFullPath($src)).AbsoluteUri + $(if ($Query) { '?' + $Query } else { '' })
$outFull = [IO.Path]::GetFullPath($Out)
New-Item -ItemType Directory -Force (Split-Path $outFull) | Out-Null
$prof = Join-Path $env:TEMP 'sb_render_profile'
$edgeArgs = @('--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1', '--no-first-run',
          "--user-data-dir=$prof", '--allow-file-access-from-files', '--virtual-time-budget=4000',
          "--window-size=$Width,$Height", "--screenshot=$outFull", $uri)
$p = Start-Process -FilePath $edge -ArgumentList $edgeArgs -PassThru -WindowStyle Hidden -Wait
Add-Type -AssemblyName System.Drawing
$img = [Drawing.Image]::FromFile($outFull); $w = $img.Width; $h = $img.Height; $img.Dispose()
'{0}  {1}x{2}  {3:N0} B' -f (Split-Path $outFull -Leaf), $w, $h, (Get-Item $outFull).Length
if ($w -ne $Width -or $h -ne $Height) { Write-Warning "unexpected size $w x $h" }
