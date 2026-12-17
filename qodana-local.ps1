param(
    [Parameter()]
    [switch] $ShowReport
)

$ErrorActionPreference = "Stop"

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw "Docker is not installed or is not available on PATH. Install Docker Desktop and open it before running Qodana."
}

& docker info *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Docker is unavailable. Start Docker Desktop and wait for its engine to become ready."
}

$projectRoot = (Resolve-Path $PSScriptRoot).Path
$resultsDirectory = Join-Path $projectRoot ".qodana\results"
if ([string]::IsNullOrWhiteSpace($env:LOCALAPPDATA)) {
    throw "LOCALAPPDATA is not set; cannot create the persistent Qodana cache directory."
}
$cacheDirectory = Join-Path $env:LOCALAPPDATA "JetBrains\Qodana\WoWFlipper\cache"
New-Item -ItemType Directory -Force -Path $resultsDirectory, $cacheDirectory | Out-Null

$dockerArguments = @("run", "--rm", "--pull=always")
if ($ShowReport) {
    $dockerArguments += @("-p", "127.0.0.1:4040:8080")
}
$dockerArguments += @(
    "-v", "${projectRoot}:/data/project",
    "-v", "${resultsDirectory}:/data/results",
    "-v", "${cacheDirectory}:/data/cache",
    "jetbrains/qodana-jvm-community:2026.3",
    "scan",
    "--results-dir", "/data/results",
    "--cache-dir", "/data/cache",
    "--report-dir", "/data/results/report"
)

if ($ShowReport) {
    $dockerArguments += "--show-report"
    Write-Host "Qodana report will be available at http://localhost:4040 while this command is running. Press Ctrl+C to stop it."
}
else {
    $dockerArguments += "--save-report"
}

& docker @dockerArguments
if ($LASTEXITCODE -ne 0) {
    throw "Qodana scan failed with exit code $LASTEXITCODE. Inspect the output above and the files under '$resultsDirectory'."
}

if (-not $ShowReport) {
    Write-Host "Qodana scan completed. Report: $(Join-Path $resultsDirectory 'report\index.html')"
    Write-Host "SARIF results and logs: $resultsDirectory"
}
