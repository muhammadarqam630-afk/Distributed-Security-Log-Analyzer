
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot

Set-Location $root

$tempDir = Join-Path $env:TEMP (
    "dsla-phase6-worker-" +
    [guid]::NewGuid().ToString("N")
)

New-Item -ItemType Directory -Force $tempDir |
Out-Null

$report = [System.Collections.Generic.List[string]]::new()

$processes = @()

$ports = @(5001,5002,5003)

$validated = $false

function Add-Line([string]$line) {

    $report.Add($line)
}

function Wait-Worker(
    $process,
    [int]$port,
    [string]$stdout
) {

    $limit = (Get-Date).AddSeconds(15)

    do {

        $process.Refresh()

        if ($process.HasExited) {

            throw "Worker exited before readiness: $port"
        }

        $listeners = @(
            Get-NetTCPConnection `
                -LocalPort $port `
                -State Listen `
                -ErrorAction SilentlyContinue |
            Where-Object {

                $_.OwningProcess -eq $process.Id
            }
        )

        if ($listeners.Count -eq 1 -and
            (Test-Path $stdout)) {

            $ready = Select-String `
                -Path $stdout `
                -Pattern "^WORKER READY$" `
                -Quiet

            if ($ready) {

                return
            }
        }

        Start-Sleep -Milliseconds 100

    } while ((Get-Date) -lt $limit)

    throw "Worker readiness timeout on port $port"
}

try {

    Add-Line "# Phase 6 - Worker Validation Results"

    Add-Line ""

    Add-Line "**Contributor:** Muhammad Arqam"

    Add-Line ""

    Add-Line "**Date:** $(Get-Date -Format o)"

    Add-Line ""

    Add-Line "**Branch:** $(git branch --show-current)"

    Add-Line ""

    Add-Line "**Tested commit:** $(git rev-parse HEAD)"

    Add-Line ""

    Add-Line "## Automated tests and application packaging"

    Write-Host "Building and testing application..." `
        -ForegroundColor Cyan

    $previous = $ErrorActionPreference

    try {

        $ErrorActionPreference = "Continue"

        $buildOutput = @(
            & mvn -B -f java/pom.xml clean package 2>&1 |
            ForEach-Object {
                $_.ToString()
            }
        )

        $buildCode = $LASTEXITCODE

    } finally {

        $ErrorActionPreference = $previous
    }

    $buildOutput = @(
        $buildOutput | ForEach-Object {

            $_ -replace '\x1B\[[0-?]*[ -/]*[@-~]', ''
        }
    )

    Add-Line ""

    Add-Line '```text'

    foreach ($line in $buildOutput) {

        Add-Line $line
    }

    Add-Line '```'

    if ($buildCode -ne 0 -or
        -not ($buildOutput -match "BUILD SUCCESS")) {

        throw "Application build failed"
    }

    $testRows = foreach ($file in (
        Get-ChildItem `
            java/target/surefire-reports `
            -Filter "TEST-*.xml"
    )) {

        [xml]$xml = Get-Content `
            $file.FullName -Raw

        [pscustomobject]@{

            Class = [string]$xml.testsuite.name

            Tests = [int]$xml.testsuite.tests

            Failures = [int]$xml.testsuite.failures

            Errors = [int]$xml.testsuite.errors

            Skipped = [int]$xml.testsuite.skipped

            Time = [string]$xml.testsuite.time
        }
    }

    $workerClasses = @(
        "WorkerAnalyzerTest",
        "WorkerRequestHandlerTest",
        "WorkerServerTest"
    )

    $workerTests = @(
        $testRows | Where-Object {

            $workerClasses -contains (
                ($_.Class -split '\.')[-1]
            )
        }
    )

    $distributedTests = @(
        $testRows | Where-Object {

            $_.Class -like "com.dsla.distributed.*"
        }
    )

    $total = (
        $testRows | Measure-Object Tests -Sum
    ).Sum

    $workerTotal = (
        $workerTests | Measure-Object Tests -Sum
    ).Sum

    $distributedTotal = (
        $distributedTests |
        Measure-Object Tests -Sum
    ).Sum

    $failures = (
        $testRows | Measure-Object Failures -Sum
    ).Sum

    $errors = (
        $testRows | Measure-Object Errors -Sum
    ).Sum

    $skipped = (
        $testRows | Measure-Object Skipped -Sum
    ).Sum

    if ($workerTests.Count -ne 3 -or
        $workerTotal -ne 44 -or
        $distributedTotal -ne 137 -or
        $total -ne 515 -or
        $failures -ne 0 -or
        $errors -ne 0 -or
        $skipped -ne 0) {

        throw "Unexpected automated test results"
    }

    Add-Line ""

    Add-Line "## Actual worker test summary"

    Add-Line ""

    Add-Line "| Test class | Tests | Failures | Errors | Skipped | Time (s) |"

    Add-Line "|---|---:|---:|---:|---:|---:|"

    foreach ($row in $workerTests) {

        $name = ($row.Class -split '\.')[-1]

        Add-Line "| $name | $($row.Tests) | $($row.Failures) | $($row.Errors) | $($row.Skipped) | $($row.Time) |"
    }

    Add-Line ""

    Add-Line "- Worker tests passed: $workerTotal"

    Add-Line "- Distributed tests passed: $distributedTotal"

    Add-Line "- Combined tests passed: $total"

    Add-Line "- Failures: $failures"

    Add-Line "- Errors: $errors"

    Add-Line "- Skipped: $skipped"

    Write-Host "All $total tests passed" `
        -ForegroundColor Green

    $occupied = @(
        Get-NetTCPConnection -State Listen `
            -ErrorAction SilentlyContinue |
        Where-Object {
            $_.LocalPort -in $ports
        }
    )

    if ($occupied.Count -gt 0) {

        $occupied | Format-Table

        throw "Stop existing workers before automated validation"
    }

    Add-Line ""

    Add-Line "## Independent localhost worker processes"

    Add-Line ""

    Add-Line "| Worker | Address | Port | Process ID | TCP connected |"

    Add-Line "|---|---|---:|---:|---|"

    $java = (Get-Command java.exe).Source

    for ($i = 0; $i -lt $ports.Count; $i++) {

        $port = $ports[$i]

        $id = "validation-worker-$($i + 1)"

        $stdout = Join-Path `
            $tempDir "$id-out.txt"

        $stderr = Join-Path `
            $tempDir "$id-error.txt"

        $arguments = @(
            "-cp"
            "java/target/classes"
            "com.dsla.distributed.cli.WorkerMain"
            "127.0.0.1"
            "$port"
            "$id"
            "2"
            "8"
            "4"
            "15000"
            "30000"
            "5000"
        )

        $process = Start-Process `
            -FilePath $java `
            -ArgumentList $arguments `
            -WorkingDirectory $root `
            -RedirectStandardOutput $stdout `
            -RedirectStandardError $stderr `
            -WindowStyle Hidden `
            -PassThru

        $processes += [pscustomobject]@{

            Process = $process

            Port = $port

            WorkerId = $id

            Stdout = $stdout

            Stderr = $stderr
        }

        Wait-Worker `
            $process `
            $port `
            $stdout

        Write-Host "$id ready on port $port (PID $($process.Id))" `
            -ForegroundColor Green
    }

    $distinctPids = @(
        $processes |
        ForEach-Object {
            $_.Process.Id
        } |
        Sort-Object -Unique
    )

    if ($distinctPids.Count -ne 3) {

        throw "Expected three independent JVMs"
    }

    foreach ($worker in $processes) {

        $client = New-Object `
            System.Net.Sockets.TcpClient

        $connected = $false

        try {

            $attempt = $client.BeginConnect(
                "127.0.0.1",
                $worker.Port,
                $null,
                $null
            )

            try {

                if (-not $attempt.AsyncWaitHandle.WaitOne(2000)) {

                    throw "TCP connection timed out"
                }

                $client.EndConnect($attempt)

                $connected = $client.Connected

            } finally {

                $attempt.AsyncWaitHandle.Close()
            }

        } finally {

            $client.Close()
        }

        if (-not $connected) {

            throw "TCP connectivity verification failed"
        }

        Add-Line "| $($worker.WorkerId) | 127.0.0.1 | $($worker.Port) | $($worker.Process.Id) | $connected |"

        Write-Host "TCP connectivity passed: $($worker.Port)" `
            -ForegroundColor Green
    }

    Add-Line ""

    Add-Line "## Worker startup output"

    foreach ($worker in $processes) {

        Add-Line ""

        Add-Line "### $($worker.WorkerId)"

        Add-Line ""

        Add-Line '```text'

        foreach ($line in (
            Get-Content $worker.Stdout
        )) {

            Add-Line $line
        }

        Add-Line '```'
    }

    Add-Line ""

    Add-Line "## Validation scope"

    Add-Line ""

    Add-Line "- Real TCP request/response handling was verified by automated tests."

    Add-Line "- Three independent localhost worker JVMs were started successfully."

    Add-Line "- All three listening ports passed TCP connectivity checks."

    Add-Line "- Independent-process distributed task scheduling is pending coordinator implementation."

    Add-Line "- LAN validation has not yet been performed."

    Add-Line "- The automatic process cleanup below uses process termination. Graceful shutdown is verified separately through server tests and manual Ctrl+C execution."

    $validated = $true

} catch {

    Add-Line ""

    Add-Line "## Validation failure"

    Add-Line $_.Exception.Message

    throw

} finally {

    $cleanupFailures = 0

    foreach ($worker in $processes) {

        try {

            $worker.Process.Refresh()

            if (-not $worker.Process.HasExited) {

                $worker.Process.Kill()

                if (-not $worker.Process.WaitForExit(5000)) {

                    throw "Worker did not stop"
                }
            }

        } catch {

            $cleanupFailures++

            Add-Line "Cleanup error for $($worker.WorkerId): $($_.Exception.Message)"
        }
    }

    $remaining = @(
        Get-NetTCPConnection `
            -State Listen `
            -ErrorAction SilentlyContinue |
        Where-Object {
            $_.LocalPort -in $ports
        }
    )

    Add-Line ""

    Add-Line "## Automatic process cleanup"

    Add-Line ""

    Add-Line "- Processes created: $($processes.Count)"

    Add-Line "- Cleanup errors: $cleanupFailures"

    Add-Line "- Remaining listeners on selected ports: $($remaining.Count)"

    if ($cleanupFailures -ne 0 -or
        $remaining.Count -ne 0) {

        $validated = $false
    }

    Add-Line ""

    if ($validated) {

        Add-Line "**Validation status: PASS**"

        $path = "docs/phase-6-arqam-worker-validation.md"

    } else {

        Add-Line "**Validation status: FAIL**"

        $path = "docs/phase-6-arqam-worker-validation-failed.md"
    }

    $report | Set-Content `
        $path `
        -Encoding UTF8

    Remove-Item `
        $tempDir `
        -Recurse `
        -Force `
        -ErrorAction SilentlyContinue
}

if (-not $validated) {

    throw "Worker validation did not complete successfully"
}

Write-Host "`nPHASE 6 WORKER VALIDATION SUCCESSFUL" `
    -ForegroundColor Green

Write-Host "New worker tests: $workerTotal"

Write-Host "Total distributed tests: $distributedTotal"

Write-Host "Combined regression tests: $total"

Write-Host "Independent worker JVMs: $($processes.Count)"

Write-Host "TCP connectivity checks passed: $($processes.Count)"

Write-Host "Remaining worker listeners: $($remaining.Count)"

Write-Host "Actual report saved to: $path"
