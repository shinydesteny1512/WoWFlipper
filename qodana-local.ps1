param(
    [Parameter()]
    [switch] $ShowReport,

    [Parameter()]
    [ValidateRange(0, 120)]
    [int] $TimeoutMinutes = 15
)

$ErrorActionPreference = "Stop"

$docker = Get-Command docker -ErrorAction SilentlyContinue
if (-not $docker) {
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

$containerLabel = "com.wowflipper.local-scan=true"
$lockPath = Join-Path $cacheDirectory "local-scan.lock"
try {
    $lockStream = [System.IO.File]::Open(
        $lockPath,
        [System.IO.FileMode]::OpenOrCreate,
        [System.IO.FileAccess]::ReadWrite,
        [System.IO.FileShare]::None
    )
}
catch [System.IO.IOException] {
    throw "Another local Qodana scan is already using this cache. Wait for it to finish before starting another."
}

$orphanedContainers = & docker ps --all --quiet --filter "label=$containerLabel"
if ($LASTEXITCODE -eq 0) {
    foreach ($orphanedContainer in $orphanedContainers) {
        if (-not [string]::IsNullOrWhiteSpace($orphanedContainer)) {
            & docker rm --force $orphanedContainer *> $null
        }
    }
}

$runId = [guid]::NewGuid().ToString("N").Substring(0, 8)
$containerName = "wowflipper-qodana-$PID-$runId"
$dockerArguments = @("run", "--rm", "--pull=always", "--name", $containerName, "--label", $containerLabel)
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

if ($TimeoutMinutes -gt 0) {
    $timeoutMilliseconds = $TimeoutMinutes * 60 * 1000
    $dockerArguments += @("--timeout", [string] $timeoutMilliseconds, "--timeout-exit-code", "124")
}

if ($ShowReport) {
    $dockerArguments += "--show-report"
    Write-Host "Qodana report will be available at http://localhost:4040 while the scan runs. Press Ctrl+C to stop it."
}
else {
    $dockerArguments += "--save-report"
}

$dockerJob = $null
try {
    $dockerJob = Start-Job -ArgumentList (,$dockerArguments) -ScriptBlock {
        param([string[]] $DockerArgs)

        & docker @DockerArgs 2>&1 | ForEach-Object { Write-Output $_ }
        $exitCode = $LASTEXITCODE
        [pscustomobject]@{ ExitCode = $exitCode }
    }

    $timedOut = $false
    $jobResult = $null
    $watchdogDeadline = if ($TimeoutMinutes -gt 0) { (Get-Date).AddMinutes($TimeoutMinutes).AddSeconds(60) } else { $null }
    while ($dockerJob.State -notin @("Completed", "Failed", "Stopped")) {
        $jobMessages = Receive-Job -Job $dockerJob -ErrorAction SilentlyContinue
        foreach ($message in $jobMessages) {
            if ($message.PSObject.Properties.Match("ExitCode").Count -gt 0) {
                $jobResult = $message
            }
            else {
                Write-Output $message
            }
        }

        if ($watchdogDeadline -and (Get-Date) -ge $watchdogDeadline) {
            $timedOut = $true
            Write-Warning "Qodana did not exit within $($TimeoutMinutes + 1) minutes. Stopping its container."
            & docker stop --time 10 $containerName *> $null
            $stopDeadline = (Get-Date).AddSeconds(15)
            while ($dockerJob.State -notin @("Completed", "Failed", "Stopped") -and (Get-Date) -lt $stopDeadline) {
                Start-Sleep -Milliseconds 500
            }
            break
        }

        Start-Sleep -Milliseconds 500
    }

    $remainingMessages = Receive-Job -Job $dockerJob -ErrorAction SilentlyContinue
    foreach ($message in $remainingMessages) {
        if ($message.PSObject.Properties.Match("ExitCode").Count -gt 0) {
            $jobResult = $message
        }
        else {
            Write-Output $message
        }
    }

    if ($timedOut) {
        throw "Qodana exceeded its local watchdog limit. Inspect '$resultsDirectory' for diagnostics."
    }
    if ($jobResult.ExitCode -eq 124) {
        throw "Qodana exceeded its configured $TimeoutMinutes-minute analysis limit. Inspect '$resultsDirectory' for diagnostics."
    }
    if ($null -eq $jobResult.ExitCode -or $jobResult.ExitCode -ne 0) {
        throw "Qodana scan failed with exit code '$($jobResult.ExitCode)'. Inspect '$resultsDirectory' for diagnostics."
    }

    if (-not $ShowReport) {
        Write-Host "Qodana scan completed. Report: $(Join-Path $resultsDirectory 'report\index.html')"
        Write-Host "SARIF results and logs: $resultsDirectory"
    }
}
finally {
    try { & docker stop --time 5 $containerName *> $null } catch { }
    try { & docker rm --force $containerName *> $null } catch { }

    if ($dockerJob) {
        if ($dockerJob.State -eq "Running") {
            Stop-Job -Job $dockerJob
        }
        Remove-Job -Job $dockerJob -Force -ErrorAction SilentlyContinue
    }

    $lockStream.Dispose()
}
