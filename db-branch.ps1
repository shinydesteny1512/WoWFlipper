param(
    [Parameter()]
    [ValidateSet("up", "down", "status")]
    [string] $Action = "up",

    [Parameter(Mandatory = $true)]
    [ValidateRange(1024, 65535)]
    [int] $Port
)

$ErrorActionPreference = "Stop"

$branch = (& git -C $PSScriptRoot rev-parse --abbrev-ref HEAD).Trim()
if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($branch)) {
    throw "Could not determine the current Git branch. Run this script from a checked-out repository branch."
}
if ($branch -eq "HEAD") {
    throw "Branch databases require a named Git branch; the repository is in detached-HEAD state."
}
if ($branch -eq "master") {
    throw "This helper is for feature branches. Use 'docker compose' for the shared local database on master."
}

$branchSlug = ($branch.ToLowerInvariant() -replace "[^a-z0-9]+", "-").Trim("-")
if ([string]::IsNullOrWhiteSpace($branchSlug)) {
    throw "The current branch name cannot be converted to a Compose project name."
}
$branchSlug = $branchSlug.Substring(0, [Math]::Min(32, $branchSlug.Length)).TrimEnd("-")
$hasher = [System.Security.Cryptography.SHA256]::Create()
try {
    $branchHash = [BitConverter]::ToString($hasher.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($branch))).Replace("-", "").ToLowerInvariant().Substring(0, 8)
}
finally {
    $hasher.Dispose()
}
$projectName = "wowflipper-$branchSlug-$branchHash"

$previousDbPort = $env:WOWFLIPPER_DB_PORT
$previousDbVolume = $env:WOWFLIPPER_DB_VOLUME
$env:WOWFLIPPER_DB_PORT = "$Port"
$env:WOWFLIPPER_DB_VOLUME = "${projectName}_postgres"
$composeArgs = @("compose", "--project-name", $projectName, "--file", (Join-Path $PSScriptRoot "compose.yaml"))

try {
    switch ($Action) {
        "up" {
            & docker @composeArgs up -d postgres
            if ($LASTEXITCODE -ne 0) { throw "Could not start the branch database." }
            Write-Host "Branch database is running for '$branch'."
            Write-Host "Backend JDBC URL: jdbc:postgresql://localhost:$Port/wowflipper"
            Write-Host "Set WOWFLIPPER_DB_URL to this URL in the backend run configuration."
            Write-Host "Data volume: ${projectName}_postgres (kept when stopped with this script's down action)."
        }
        "down" {
            & docker @composeArgs down
            if ($LASTEXITCODE -ne 0) { throw "Could not stop the branch database." }
            Write-Host "Branch database stopped. Its data volume was preserved."
        }
        "status" {
            & docker @composeArgs ps postgres
            if ($LASTEXITCODE -ne 0) { throw "Could not query the branch database status." }
        }
    }
}
finally {
    if ($null -eq $previousDbPort) {
        Remove-Item Env:WOWFLIPPER_DB_PORT -ErrorAction SilentlyContinue
    }
    else {
        $env:WOWFLIPPER_DB_PORT = $previousDbPort
    }

    if ($null -eq $previousDbVolume) {
        Remove-Item Env:WOWFLIPPER_DB_VOLUME -ErrorAction SilentlyContinue
    }
    else {
        $env:WOWFLIPPER_DB_VOLUME = $previousDbVolume
    }
}
