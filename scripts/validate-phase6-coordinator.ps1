
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot

Set-Location $root

$report = [System.Collections.Generic.List[string]]::new()

$sample = "datasets/sample/auth_sample.csv"

$registry = "arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003"

$cp = "java/target/classes;java/target/test-classes"

$ports = @(5001,5002,5003)

$completed = 0

function Add-Line([string]$line) {

    $report.Add($line)
}

function Get-Metric(
    [string[]]$lines,
    [string]$name
) {

    $pattern = "^" +
        [regex]::Escape($name) +
        ":\s*(.+)$"

    foreach ($line in $lines) {

        if ($line -match $pattern) {

            return $Matches[1].Trim()
        }
    }

    throw "Missing output metric: $name"
}

try {

    Add-Line "# Phase 6 - Coordinator Client and Partitioning Validation"

    Add-Line ""

    Add-Line "**Contributor:** Muhammad Arqam"

    Add-Line ""

    Add-Line "**Date:** $(Get-Date -Format o)"

    Add-Line ""

    Add-Line "**Branch:** $(git branch --show-current)"

    Add-Line ""

    Add-Line "**Source commit:** $(git rev-parse HEAD)"

    Add-Line ""

    Add-Line "## Actual automated test results"

    if (-not (Test-Path `
        "java/target/test-classes/com/dsla/distributed/coordinator/WorkerClientProbe.class")) {

        throw "Compile and package the application before validation"
    }

    $files = @(
        Get-ChildItem `
            java/target/surefire-reports `
            -Filter "TEST-*.xml"
    )

    if ($files.Count -eq 0) {

        throw "Maven test reports not found"
    }

    $rows = foreach ($file in $files) {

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

    $target = @(
        "WorkerClientTest",
        "WorkerEndpointTest",
        "WorkerRegistryTest",
        "TaskPartitionerTest"
    )

    $new = @(
        $rows | Where-Object {

            $target -contains (
                ($_.Class -split '\.')[-1]
            )
        }
    )

    $total = (
        $rows | Measure-Object Tests -Sum
    ).Sum

    $newTotal = (
        $new | Measure-Object Tests -Sum
    ).Sum

    $phase6 = @(
        $rows | Where-Object {

            $_.Class -like "com.dsla.distributed.*"
        }
    )

    $phase6Total = (
        $phase6 | Measure-Object Tests -Sum
    ).Sum

    $failures = (
        $rows | Measure-Object Failures -Sum
    ).Sum

    $errors = (
        $rows | Measure-Object Errors -Sum
    ).Sum

    $skipped = (
        $rows | Measure-Object Skipped -Sum
    ).Sum

    if ($new.Count -ne 4 -or
        $newTotal -ne 61 -or
        $phase6Total -ne 198 -or
        $total -ne 576 -or
        $failures -ne 0 -or
        $errors -ne 0 -or
        $skipped -ne 0) {

        throw "Unexpected automated test results. Run the complete clean package command before starting workers."
    }

    Add-Line ""

    Add-Line "| Test class | Tests | Failures | Errors | Skipped | Time (s) |"

    Add-Line "|---|---:|---:|---:|---:|---:|"

    foreach ($row in $new) {

        $name = ($row.Class -split '\.')[-1]

        Add-Line "| $name | $($row.Tests) | $($row.Failures) | $($row.Errors) | $($row.Skipped) | $($row.Time) |"
    }

    Add-Line ""

    Add-Line "- New coordinator tests: $newTotal"

    Add-Line "- Total Phase 6 tests: $phase6Total"

    Add-Line "- Combined tests: $total"

    Add-Line "- Failures: $failures"

    Add-Line "- Errors: $errors"

    Add-Line "- Skipped: $skipped"

    Add-Line ""

    Add-Line "Test results were read from the most recent clean package run completed before worker startup."

    Write-Host "Automated test reports verified: $total passed" `
        -ForegroundColor Green

    Add-Line ""

    Add-Line "## Independent worker processes"

    $listeners = @(
        Get-NetTCPConnection `
            -State Listen `
            -ErrorAction SilentlyContinue |
        Where-Object {

            $_.LocalPort -in $ports -and
            $_.LocalAddress -eq "127.0.0.1"
        } |
        Sort-Object LocalPort
    )

    $unique = @(
        $listeners.OwningProcess |
        Sort-Object -Unique
    )

    if ($listeners.Count -ne 3 -or
        $unique.Count -ne 3 -or
        @($listeners.LocalPort |
          Sort-Object -Unique).Count -ne 3) {

        throw "Expected three independent loopback worker processes"
    }

    Add-Line ""

    Add-Line "| Address | Port | Process ID | Process |"

    Add-Line "|---|---:|---:|---|"

    foreach ($listener in $listeners) {

        $process = Get-Process `
            -Id $listener.OwningProcess

        if ($process.ProcessName -notin @(
            "java", "javaw"
        )) {

            throw "Unexpected process on worker port"
        }

        Add-Line "| $($listener.LocalAddress) | $($listener.LocalPort) | $($process.Id) | $($process.ProcessName) |"
    }

    Add-Line ""

    Add-Line "**Registry:** $registry"

    Add-Line ""

    Add-Line "**Dataset SHA-256:** $((Get-FileHash $sample).Hash)"

    $summary = [System.Collections.Generic.List[string]]::new()

    Add-Line ""

    Add-Line "## Actual execution output"

    foreach ($mode in @(
        "SEQUENTIAL",
        "MULTITHREADED",
        "FORK_JOIN"
    )) {

        foreach ($size in @(16,30,40)) {

            $title = "$mode - Partition size $size"

            Write-Host $title `
                -ForegroundColor Cyan

            $previous = $ErrorActionPreference

            try {

                $ErrorActionPreference = "Continue"

                $lines = @(
                    & java -cp $cp `
                        com.dsla.distributed.coordinator.WorkerClientProbe `
                        $sample `
                        $registry `
                        $mode `
                        $size 2>&1 |
                    ForEach-Object {
                        $_.ToString()
                    }
                )

                $exitCode = $LASTEXITCODE

            } finally {

                $ErrorActionPreference = $previous
            }

            Add-Line ""

            Add-Line "### $title"

            Add-Line ""

            Add-Line '```text'

            foreach ($line in $lines) {

                Add-Line $line
            }

            Add-Line '```'

            $required = @(
                "Complete task coverage: true",
                "All partition statistics match: true",
                "Combined statistics match sequential: true",
                "WORKER CLIENT PROBE PASSED"
            )

            foreach ($marker in $required) {

                if ($lines -notcontains $marker) {

                    throw "Missing validation marker: $marker"
                }
            }

            if ($exitCode -ne 0) {

                throw "Probe exited unsuccessfully"
            }

            $records = [int](
                Get-Metric $lines "Combined records"
            )

            $success = [int](
                Get-Metric $lines "Successful logins"
            )

            $failed = [int](
                Get-Metric $lines "Failed logins"
            )

            $invalid = [int](
                Get-Metric $lines "Total invalid records"
            )

            $tasks = [int](
                Get-Metric $lines "Generated tasks"
            )

            $responses = [int](
                Get-Metric $lines "Accepted unique responses"
            )

            $workers = [int](
                Get-Metric $lines "Participating workers"
            )

            $time = Get-Metric `
                $lines "Probe loop time"

            $expectedTasks = [int][math]::Ceiling(
                112 / $size
            )

            if ($records -ne 112 -or
                $success -ne 77 -or
                $failed -ne 35 -or
                $invalid -ne 0 -or
                $tasks -ne $expectedTasks -or
                $responses -ne $tasks -or
                $workers -ne 3) {

                throw "Unexpected sample results: $title"
            }

            $summary.Add(
                "| $mode | $size | $tasks | $responses | $workers | $records | $success | $failed | $invalid | $time | PASS |"
            )

            $completed++

            Write-Host "PASS: $title" `
                -ForegroundColor Green
        }
    }

    Add-Line ""

    Add-Line "## Actual practical validation summary"

    Add-Line ""

    Add-Line "| Mode | Partition size | Tasks | Accepted responses | Workers | Records | Successful | Failed | Invalid | Probe time | Result |"

    Add-Line "|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|"

    foreach ($row in $summary) {

        Add-Line $row
    }

    if ($completed -ne 9) {

        throw "Expected nine practical configurations"
    }

    Add-Line ""

    Add-Line "## Validation scope and limitations"

    Add-Line ""

    Add-Line "- Practical configurations passed: $completed"

    Add-Line "- All three worker processing modes verified."

    Add-Line "- Three independent localhost JVMs verified."

    Add-Line "- Every remote partition matched sequential statistics."

    Add-Line "- Complete partition coverage and unique responses verified by the probe."

    Add-Line "- The probe dispatches tasks sequentially."

    Add-Line "- Probe timing includes local correctness verification."

    Add-Line "- Production concurrent scheduling, retry policies and global threat aggregation remain pending."

    Add-Line "- LAN testing has not been performed in this stage."

    Add-Line "- Worker processes remain running and must be stopped manually."

    Add-Line ""

    Add-Line "**Validation status: PASS**"

    $path = "docs/phase-6-arqam-coordinator-validation.md"

    $report | Set-Content `
        $path `
        -Encoding UTF8

    Write-Host "`nPHASE 6 COORDINATOR VALIDATION SUCCESSFUL" `
        -ForegroundColor Green

    Write-Host "New coordinator tests: $newTotal"

    Write-Host "Total Phase 6 tests: $phase6Total"

    Write-Host "Combined regression tests: $total"

    Write-Host "Independent workers: $($unique.Count)"

    Write-Host "Practical configurations: $completed"

    Write-Host "All partition statistics matched: true"

    Write-Host "Actual report saved to: $path"

} catch {

    Add-Line ""

    Add-Line "## Validation failure"

    Add-Line $_.Exception.Message

    Add-Line ""

    Add-Line "**Validation status: FAIL**"

    $report | Set-Content `
        "docs/phase-6-arqam-coordinator-validation-failed.md" `
        -Encoding UTF8

    throw
}