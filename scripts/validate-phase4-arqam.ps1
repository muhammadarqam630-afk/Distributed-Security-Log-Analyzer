
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$reportPath = Join-Path $root `
    "docs/phase-4-arqam-validation-results.md"

$tempDir = Join-Path $env:TEMP `
    ("dsla-phase4-" + [guid]::NewGuid().ToString("N"))

New-Item -ItemType Directory -Force `
    -Path $tempDir | Out-Null

$report = [System.Collections.Generic.List[string]]::new()
$rows = [System.Collections.Generic.List[string]]::new()

function Add-Line([string]$line) {

    $report.Add($line)
}

function Add-Output(
    [string]$title,
    [string[]]$lines
) {

    Add-Line ""
    Add-Line "### $title"
    Add-Line ""
    Add-Line '```text'

    foreach ($line in $lines) {

        Add-Line $line
    }

    Add-Line '```'
}

function Get-Metric(
    [string[]]$lines,
    [string]$label
) {

    $pattern = "^" + [regex]::Escape($label) + ":\s*(.+)$"

    foreach ($line in $lines) {

        if ($line -match $pattern) {

            return $Matches[1].Trim()
        }
    }

    throw "Missing output metric: $label"
}

function Invoke-MavenCapture(
    [string]$title,
    [string[]]$arguments
) {

    Write-Host "`n$title" -ForegroundColor Cyan

    $previous = $ErrorActionPreference

    try {

        $ErrorActionPreference = "Continue"

        $output = @(
            & mvn -B -f java/pom.xml @arguments 2>&1 |
            ForEach-Object { $_.ToString() }
        )

        $code = $LASTEXITCODE

    } finally {

        $ErrorActionPreference = $previous
    }

    $output = @(
        $output | ForEach-Object {

            $_ -replace '\x1B\[[0-?]*[ -/]*[@-~]', ''
        }
    )

    $summary = @(
        $output | Where-Object {

            $_ -match 'Tests run:|BUILD SUCCESS|BUILD FAILURE|Total time:|Finished at:|Building jar:|Compiling \d+ source files'
        }
    )

    Add-Output $title $summary

    if ($code -ne 0 -or
        -not ($output -match 'BUILD SUCCESS')) {

        $output | Write-Host

        throw "$title failed"
    }

    $totalLine = @(
        $output | Where-Object {

            $_ -match 'Tests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+'
        }
    )[-1]

    if ($totalLine -notmatch
        'Tests run: (\d+), Failures: (\d+), Errors: (\d+), Skipped: (\d+)') {

        throw "Cannot read Maven test summary"
    }

    $count = [int]$Matches[1]
    $failures = [int]$Matches[2]
    $errors = [int]$Matches[3]
    $skipped = [int]$Matches[4]

    if ($count -eq 0 -or
        $failures -ne 0 -or
        $errors -ne 0 -or
        $skipped -ne 0) {

        throw "Unexpected Maven test results"
    }

    Write-Host "$count tests passed" -ForegroundColor Green

    return $count
}

function Invoke-Demo(
    [string]$dataset,
    [int]$consumers,
    [int]$capacity,
    [string]$mode,
    [string]$classPath = "java/target/classes"
) {

    $javaPath = (Get-Command java.exe -ErrorAction Stop).Source

    $startInfo = New-Object System.Diagnostics.ProcessStartInfo

    $startInfo.FileName = $javaPath

    $startInfo.Arguments = (
        '-cp "{0}" com.dsla.producerconsumer.ProducerConsumerDemo "{1}" {2} {3} {4}' -f
        $classPath,
        $dataset,
        $consumers,
        $capacity,
        $mode
    )

    $startInfo.WorkingDirectory = $root

    $startInfo.UseShellExecute = $false

    $startInfo.RedirectStandardOutput = $true

    $startInfo.RedirectStandardError = $true

    $startInfo.CreateNoWindow = $true

    $process = New-Object System.Diagnostics.Process

    $process.StartInfo = $startInfo

    try {

        if (-not $process.Start()) {

            throw "Unable to start Java process"
        }

        $stdoutTask = $process.StandardOutput.ReadToEndAsync()

        $stderrTask = $process.StandardError.ReadToEndAsync()

        if (-not $process.WaitForExit(120000)) {

            $process.Kill()

            $process.WaitForExit()

            throw "Java execution timed out: $mode/$consumers/$capacity"
        }

        $process.WaitForExit()

        $exitCode = $process.ExitCode

        $stdout = $stdoutTask.GetAwaiter().GetResult()

        $stderr = $stderrTask.GetAwaiter().GetResult()

        $lines = @(
            ($stdout -split '\r?\n') |
            ForEach-Object { $_.Trim() }

            if (-not [string]::IsNullOrWhiteSpace($stderr)) {

                ($stderr -split '\r?\n') |
                ForEach-Object { $_.Trim() }
            }
        )

        return [pscustomobject]@{

            ExitCode = [int]$exitCode

            Lines = [string[]]$lines
        }

    } finally {

        $process.Dispose()
    }
}

function Assert-Demo(
    $result,
    [string]$title
) {

    $lines = @(
        $result.Lines |
        ForEach-Object { $_.ToString().Trim() }
    )

    $workerMatch = $lines -contains `
        "Worker statistics match sequential: true"

    $finalMatch = $lines -contains `
        "Final core results match sequential: true"

    $shutdown = $lines -contains `
        "Graceful shutdown: true"

    $completed = $lines -contains `
        "Phase 4 demonstration completed."

    $exitValid = (
        $null -ne $result.ExitCode -and
        $result.ExitCode -eq 0
    )

    if (-not $exitValid -or
        -not $workerMatch -or
        -not $finalMatch -or
        -not $shutdown -or
        -not $completed) {

        Write-Host "`nValidation diagnostics:" `
            -ForegroundColor Red

        Write-Host "Exit code: $($result.ExitCode)"

        Write-Host "Exit code valid: $exitValid"

        Write-Host "Worker match: $workerMatch"

        Write-Host "Final match: $finalMatch"

        Write-Host "Graceful shutdown: $shutdown"

        Write-Host "Demonstration completed: $completed"

        Add-Output "FAILED - $title" $lines

        throw "Validation failed: $title"
    }

    Write-Host "Validation passed: $title" `
        -ForegroundColor Green
}


function Record-Demo(
    [string]$label,
    [string]$dataset,
    [int]$consumers,
    [int]$capacity,
    [string]$mode,
    [string]$classPath = "java/target/classes"
) {

    Write-Host "$label / $mode / C=$consumers / Q=$capacity"

    $result = Invoke-Demo `
        $dataset $consumers $capacity $mode $classPath

    Assert-Demo $result $label

    $lines = $result.Lines

    $produced = Get-Metric $lines "Produced records"
    $consumed = Get-Metric $lines "Consumed records"
    $success = Get-Metric $lines "Successful logins"
    $failed = Get-Metric $lines "Failed logins"
    $other = Get-Metric $lines "Other statuses"

    $reading = Get-Metric $lines "CSV reading"
    $sequential = Get-Metric $lines "Sequential analysis"
    $processing = Get-Metric $lines "Queue processing and merging"
    $detection = Get-Metric $lines "Global detection"
    $pipeline = Get-Metric $lines "Total pipeline"
    $speedup = Get-Metric $lines "Observed speedup"
    $efficiency = Get-Metric $lines "Worker-normalized efficiency"

    if ($produced -ne $consumed) {

        throw "Produced and consumed counts differ"
    }

    $rows.Add(
        "| $label | $mode | $consumers | $capacity | $produced | $consumed | $success | $failed | $other | $reading | $sequential | $processing | $detection | $pipeline | $speedup | $efficiency | PASS |"
    )

    Add-Output `
        "$label - $mode - $consumers consumers - capacity $capacity" `
        $lines

    return [pscustomobject]@{

        Produced = [int]$produced
        Consumed = [int]$consumed
        Success = [int]$success
        Failed = [int]$failed
        Other = [int]$other
    }
}

try {

    Add-Line "# Phase 4 - Arqam Validation Results"
    Add-Line ""
    Add-Line "**Project:** Distributed Security Log Analyzer"
    Add-Line "**Contributor:** Muhammad Arqam"
    Add-Line "**Validation timestamp:** $(Get-Date -Format o)"
    Add-Line "**Branch:** $(git branch --show-current)"
    Add-Line "**Source commit at execution:** $(git rev-parse HEAD)"
    Add-Line ""
    Add-Line "Timings below are observed single-run measurements."
    Add-Line "They are not warmed-up statistical benchmarks."
    Add-Line ""

    $targetTests = "-Dtest=QueueMessageTest,BufferContractTest,BufferCoordinationTest,ProducerConsumerWorkerTest,WorkerCoordinatorTest,ProducerConsumerAnalyzerTest"

    $newTests = Invoke-MavenCapture `
        "Phase 4 targeted tests" `
        @("clean", "test", $targetTests)

    if ($newTests -ne 76) {

        throw "Expected 76 new tests; observed $newTests. Review the test list."
    }

    $allTests = Invoke-MavenCapture `
        "Complete regression suite" `
        @("clean", "test")

    if ($allTests -lt $newTests) {

        throw "Combined test count is inconsistent"
    }

    $packageTests = Invoke-MavenCapture `
        "Application packaging" `
        @("clean", "package")

    if ($allTests -ne $packageTests) {

        throw "Regression and packaging test counts differ"
    }

    Add-Line ""
    Add-Line "## Automated test summary"
    Add-Line ""
    Add-Line "| Category | Actual result |"
    Add-Line "|---|---:|"
    Add-Line "| New Phase 4 tests passed | $newTests |"
    Add-Line "| Other existing tests passed | $($allTests - $newTests) |"
    Add-Line "| Combined tests passed | $allTests |"
    Add-Line "| Failures | 0 |"
    Add-Line "| Errors | 0 |"
    Add-Line "| Skipped | 0 |"
    Add-Line "| Build | BUILD SUCCESS |"

    $sample = "datasets/sample/auth_sample.csv"

    Add-Line ""
    Add-Line "**Sample SHA-256:** $((Get-FileHash $sample).Hash)"

    $sampleData = @(Import-Csv $sample)

    $validSample = @(
        $sampleData | Where-Object {

            $_.timestamp -and $_.ip -and $_.username -and
            $_.status -in @("SUCCESS","FAILED")
        }
    )

    Add-Line ""
    Add-Line "Independent CSV check of nonempty required fields and supported statuses:"
    Add-Line ""
    Add-Line "- CSV rows: $($sampleData.Count)"
    Add-Line "- Rows passing basic field/status check: $($validSample.Count)"
    Add-Line "- Successful: $(@($validSample | Where-Object {$_.status -eq 'SUCCESS'}).Count)"
    Add-Line "- Failed: $(@($validSample | Where-Object {$_.status -eq 'FAILED'}).Count)"
    Add-Line ""
    Add-Line "The basic CSV check does not reproduce every parser validation rule."

    foreach ($mode in @("MANUAL","BLOCKING_QUEUE")) {

        foreach ($count in @(1,2,4,8)) {

            $null = Record-Demo `
                "Sample" $sample $count 16 $mode
        }

        foreach ($capacity in @(1,4,64,256)) {

            $null = Record-Demo `
                "Capacity test" $sample 4 $capacity $mode
        }
    }

    $jar = "java/target/distributed-security-log-analyzer-1.0-SNAPSHOT.jar"

    if (-not (Test-Path $jar)) {

        throw "Expected JAR is missing"
    }

    foreach ($mode in @("MANUAL","BLOCKING_QUEUE")) {

        $null = Record-Demo `
            "Packaged JAR" $sample 4 16 $mode $jar
    }

    $empty = Join-Path $tempDir "empty.csv"

    "timestamp,ip,username,status" |
        Set-Content -Encoding ASCII $empty

    foreach ($mode in @("MANUAL","BLOCKING_QUEUE")) {

        $result = Record-Demo `
            "Empty dataset" $empty 4 1 $mode

        if ($result.Consumed -ne 0) {

            throw "Empty dataset validation failed"
        }
    }

    $large = Join-Path $tempDir "auth-100k.csv"

    $writer = [System.IO.StreamWriter]::new($large)

    try {

        $writer.WriteLine("timestamp,ip,username,status")

        $start = [datetime]"2026-11-25 10:00:00"

        for ($i = 0; $i -lt 100000; $i++) {

            $timestamp = $start.AddSeconds($i).ToString(
                "yyyy-MM-dd HH:mm:ss"
            )

            $ip = "192.168.1." + (($i % 200) + 1)

            $username = "user" + ($i % 500)

            $status = if (($i % 5) -eq 0) {

                "FAILED"

            } else {

                "SUCCESS"
            }

            $writer.WriteLine(
                "$timestamp,$ip,$username,$status"
            )
        }

    } finally {

        $writer.Dispose()
    }

    Add-Line ""
    Add-Line "**Synthetic dataset SHA-256:** $((Get-FileHash $large).Hash)"

    foreach ($mode in @("MANUAL","BLOCKING_QUEUE")) {

        foreach ($count in @(4,8)) {

            $result = Record-Demo `
                "100k synthetic" $large $count 64 $mode

            if ($result.Produced -ne 100000 -or
                $result.Consumed -ne 100000 -or
                $result.Success -ne 80000 -or
                $result.Failed -ne 20000 -or
                $result.Other -ne 0) {

                throw "Synthetic dataset count mismatch"
            }
        }
    }

    Add-Line ""
    Add-Line "## Repeated execution validation"
    Add-Line ""
    Add-Line "| Mode | Run | Actual status |"
    Add-Line "|---|---:|---|"

    foreach ($mode in @("MANUAL","BLOCKING_QUEUE")) {

        for ($i = 1; $i -le 10; $i++) {

            $result = Invoke-Demo `
                $sample 4 1 $mode

            Assert-Demo $result "$mode repeated run $i"

            Add-Line "| $mode | $i | PASS |"

            Write-Host "$mode Run $i : PASSED" `
                -ForegroundColor Green
        }
    }

    Add-Line ""
    Add-Line "## Invalid configuration validation"

    $invalid = @(
        @{
            Consumers = 0
            Capacity = 16
            Message = "Consumer count must be positive"
        },
        @{
            Consumers = 4
            Capacity = 0
            Message = "Queue capacity must be positive"
        }
    )

    foreach ($mode in @("MANUAL","BLOCKING_QUEUE")) {

        foreach ($case in $invalid) {

            $result = Invoke-Demo `
                $sample `
                $case.Consumers `
                $case.Capacity `
                $mode

            if ($result.ExitCode -eq 0 -or
                -not ($result.Lines -match
                    [regex]::Escape($case.Message))) {

                throw "Invalid configuration was not correctly rejected"
            }

            Add-Output `
                "PASS - $mode - $($case.Message)" `
                $result.Lines
        }
    }

    Add-Line ""
    Add-Line "## Actual performance summary"
    Add-Line ""
    Add-Line "| Dataset | Buffer | Consumers | Capacity | Produced | Consumed | Success | Failed | Other | Read | Sequential | Queue + merge | Detection | Pipeline | Speedup | Efficiency | Validation |"
    Add-Line "|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|"

    foreach ($row in $rows) {

        Add-Line $row
    }

    Add-Line ""
    Add-Line "Efficiency uses producer + consumer worker count."
    Add-Line "The coordinator and JVM internal threads are excluded."
    Add-Line "All full-pipeline timings include sequential final detection."

    Add-Line ""
    Add-Line "## Git contribution history"

    $history = @(
        git --no-pager log main..HEAD --format="%h %an %s"
    )

    Add-Output "Recorded branch commits" $history

    Add-Line ""
    Add-Line "## Validation conclusion"
    Add-Line ""
    Add-Line "All captured Maven operations succeeded."
    Add-Line "All 24 recorded execution configurations passed."
    Add-Line "All 20 additional repeated executions passed."
    Add-Line "All four invalid configuration checks passed."
    Add-Line "Large-dataset record counts matched the generator."
    Add-Line "Core sequential equivalence and graceful shutdown were verified."
    Add-Line "Structured alert-field equivalence and warmed-up benchmarking remain separate integration tasks."

    $report | Set-Content `
        -Encoding UTF8 `
        -Path $reportPath

    Write-Host "`nPHASE 4 VALIDATION SUCCESSFUL" `
        -ForegroundColor Green

    Write-Host "New tests: $newTests"
    Write-Host "Combined tests: $allTests"
    Write-Host "Recorded configurations: $($rows.Count)"
    Write-Host "Repeated executions: 20"
    Write-Host "Results saved to: $reportPath"

} catch {

    Add-Line ""
    Add-Line "## Validation failure"
    Add-Line ""
    Add-Line $_.Exception.Message

    $failurePath = Join-Path $root `
        "docs/phase-4-arqam-validation-failed.md"

    $report | Set-Content `
        -Encoding UTF8 `
        -Path $failurePath

    throw

} finally {

    Remove-Item $tempDir `
        -Recurse -Force `
        -ErrorAction SilentlyContinue
}
