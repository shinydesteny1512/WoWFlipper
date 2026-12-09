param(
  [string]$WowInstallPath = $env:WOW_INSTALL_PATH
)

$ErrorActionPreference = 'Stop'

$envFile = Join-Path $PSScriptRoot '.env'
if ([string]::IsNullOrWhiteSpace($WowInstallPath) -and (Test-Path -LiteralPath $envFile)) {
  foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line -match '^\s*#' -or $line -match '^\s*$') { continue }
    if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)$' -and $Matches[1] -eq 'WOW_INSTALL_PATH') {
      $WowInstallPath = $Matches[2].Trim().Trim('"').Trim("'")
      break
    }
  }
}

if ([string]::IsNullOrWhiteSpace($WowInstallPath)) {
  throw 'Set WOW_INSTALL_PATH in .env or the environment, or pass -WowInstallPath.'
}

$source = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot 'wow-addon\WoWFlipper'))
$install = [System.IO.Path]::GetFullPath($WowInstallPath)
$addonsPath = Join-Path $install 'Interface\AddOns'
$destination = Join-Path $addonsPath 'WoWFlipper'

if (-not (Test-Path -LiteralPath (Join-Path $source 'WoWFlipper.toc'))) {
  throw "WoWFlipper addon source was not found: $source"
}
if (-not (Test-Path -LiteralPath $addonsPath)) {
  throw "WoW AddOns folder was not found: $addonsPath. Pass the correct game install path with -WowInstallPath."
}

New-Item -ItemType Directory -Path $destination -Force | Out-Null

$files = Get-ChildItem -LiteralPath $source -File -Recurse
foreach ($file in $files) {
  $relativePath = $file.FullName.Substring($source.Length).TrimStart('\')
  $targetFile = Join-Path $destination $relativePath
  $targetDirectory = Split-Path -Parent $targetFile
  New-Item -ItemType Directory -Path $targetDirectory -Force | Out-Null
  Copy-Item -LiteralPath $file.FullName -Destination $targetFile -Force
  Write-Host "Updated $relativePath"
}

Write-Host "WoWFlipper addon synced to $destination"
Write-Host 'In WoW, run /reload to load the updated addon.'
