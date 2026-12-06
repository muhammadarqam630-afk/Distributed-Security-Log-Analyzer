
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot

Set-Location $root

$tempDir = Join-Path $env:TEMP (
    "dsla-phase5-" + [guid]::NewGuid().ToString("N")
)

New-Item -ItemType Directory -Force $tempDir |
Out-Null

New-Item -ItemType Directory -Force "docs" |
Out-Null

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

    $pattern = "^" +
        [regex]::Escape($label) +
        ":\s*(.+)$"

    foreach ($line in $lines) {

        if ($line -match $pattern) {

            return $Matches[1].Trim()
        }
    }

    throw "Missing metric: $label"
}

function Run-Maven(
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

    Add-Output $title $output

    if ($code -ne 0 -or
        -not ($output -match "BUILD SUCCESS")) {

        throw "$title failed"
    }

    $files = @(
        Get-ChildItem java/target/surefire-reports `
            -Filter "TEST-*.xml"
    )

    if ($files.Count -eq 0) {

        throw "No Maven test reports found"
    }

    $tests = 0
    $failures = 0
    $errors = 0
    $skipped = 0

    foreach ($file in $files) {

        [xml]$xml = Get-Content $file.FullName -Raw

        $tests += [int]$xml.testsuite.tests
        $failures += [int]$xml.testsuite.failures
        $errors += [int]$xml.testsuite.errors
        $skipped += [int]$xml.testsuite.skipped
    }

    if ($tests -eq 0 -or
        $failures -ne 0 -or
        $errors -ne 0 -or
        $skipped -ne 0) {

        throw "Unexpected Maven test results"
    }

    Write-Host "$tests tests passed" `
        -ForegroundColor Green

    return $tests
}

function Invoke-Demo(
    [string]$dataset,
    [int]$parallelism,
    [int]$threshold,
    [int]$failureThreshold = 5,
    [string]$classPath = "java/target/classes"
) {

    $info = New-Object System.Diagnostics.ProcessStartInfo

    $info.FileName = (
        Get-Command java.exe -ErrorAction Stop
    ).Source

    $info.Arguments = (
        '-cp "{0}" com.dsla.forkjoin.ForkJoinDemo "{1}" {2} {3} {4}' -f
        $classPath,
        $dataset,
        $parallelism,
        $threshold,
        $failureThreshold
    )

    $info.WorkingDirectory = $root

    $info.UseShellExecute = $false

    $info.RedirectStandardOutput = $true

    $info.RedirectStandardError = $true

    $info.CreateNoWindow = $true

    $process = New-Object System.Diagnostics.Process

    $process.StartInfo = $info

    try {

        if (-not $process.Start()) {

            throw "Unable to start Java"
        }

        $stdoutTask =
            $process.StandardOutput.ReadToEndAsync()

        $stderrTask =
            $process.StandardError.ReadToEndAsync()

        if (-not $process.WaitForExit(120000)) {

            $process.Kill()

            $process.WaitForExit()

            throw "Java execution timed out"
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

    $required = @(
        "Statistics match sequential: true",
        "Complete security results match: true",
        "RecursiveAction classification match: true",
        "Task tree valid: true",
        "Action tree valid: true",
        "Both pools terminated: true",
        "Phase 5 demonstration completed."
    )

    $missing = @(
        $required | Where-Object {

            $result.Lines -notcontains $_
        }
    )

    if ($result.ExitCode -ne 0 -or
        $missing.Count -gt 0) {

        Add-Output "FAILED - $title" $result.Lines

        Write-Host "Exit code: $($result.ExitCode)"

        Write-Host "Missing confirmations: $missing"

        throw "Validation failed: $title"
    }
}

function Record-Demo(
    [string]$label,
    [string]$dataset,
    [int]$parallelism,
    [int]$threshold,
    [int]$failureThreshold = 5,
    [string]$classPath = "java/target/classes"
) {

    $title = "$label - P=$parallelism T=$threshold F=$failureThreshold"

    Write-Host $title -ForegroundColor Cyan

    $result = Invoke-Demo `
        $dataset `
        $parallelism `
        $threshold `
        $failureThreshold `
        $classPath

    Assert-Demo $result $title

    $lines = $result.Lines

    Add-Output $title $lines

    $records = Get-Metric $lines "Total records"

    $inputRecords = Get-Metric $lines "Input list records"

    $success = Get-Metric $lines "Successful logins"

    $failed = Get-Metric $lines "Failed logins"

    $invalid = Get-Metric $lines "Total invalid records"

    $readerInvalid = Get-Metric $lines "Reader invalid records"

    $processed = Get-Metric $lines "Processed records"

    $tasks = Get-Metric $lines "Total tasks"

    $leaves = Get-Metric $lines "Leaf tasks"

    $splits = Get-Metric $lines "Split tasks"

    $depth = Get-Metric $lines "Maximum recursion depth"

    $minLeaf = Get-Metric $lines "Minimum leaf size"

    $maxLeaf = Get-Metric $lines "Maximum leaf size"

    $workers = Get-Metric $lines "Participating workers"

    $steals = Get-Metric $lines "Estimated steal count"

    $alerts = Get-Metric $lines "Structured alert count"

    $reading = Get-Metric $lines "CSV reading"

    $seq = Get-Metric $lines "Sequential analysis"

    $recursive = Get-Metric $lines "RecursiveTask execution"

    $detection = Get-Metric $lines "Global detection"

    $pipeline = Get-Metric $lines "Total ForkJoin pipeline"

    $action = Get-Metric $lines "RecursiveAction classification"

    $speedup = Get-Metric $lines "Observed speedup"

    $efficiency = Get-Metric $lines "Worker-normalized efficiency"

    if ([long]$tasks -ne 2 * [long]$leaves - 1 -or
        [long]$splits -ne [long]$leaves - 1 -or
        [int]$maxLeaf -gt $threshold) {

        throw "Invalid recursive task statistics"
    }

    if ([int]$processed -ne [int]$inputRecords) {

        throw "Processed input count mismatch"
    }

    if ([int]$records -ne
        ([int]$inputRecords + [int]$readerInvalid)) {

        throw "Total record count mismatch"
    }

    if (([int]$success + [int]$failed + [int]$invalid) `
        -ne [int]$records) {

        throw "Login statistics mismatch"
    }

    $rows.Add(
        "| $label | $parallelism | $threshold | $failureThreshold | $records | $success | $failed | $invalid | $tasks | $leaves | $depth | $minLeaf | $maxLeaf | $workers | $steals | $alerts | $reading | $seq | $recursive | $detection | $pipeline | $action | $speedup | $efficiency | PASS |"
    )

    Write-Host "PASS: $title" -ForegroundColor Green

    return [pscustomobject]@{

        Records = [int]$records

        Success = [int]$success

        Failed = [int]$failed

        Invalid = [int]$invalid

        Tasks = [long]$tasks

        Leaves = [long]$leaves

        Depth = [int]$depth
    }
}

try {

    Add-Line "# Phase 5 - Arqam Validation Results"

    Add-Line ""

    Add-Line "**Project:** Distributed Security Log Analyzer"

    Add-Line "**Contributor:** Muhammad Arqam"

    Add-Line "**Timestamp:** $(Get-Date -Format o)"

    Add-Line "**Branch:** $(git branch --show-current)"

    Add-Line "**Source commit:** $(git rev-parse HEAD)"

    Add-Line ""

    Add-Line "## Execution environment"

    $cpu = Get-CimInstance Win32_Processor |
        Select-Object -First 1

    $computer = Get-CimInstance Win32_ComputerSystem

    Add-Line "- CPU: $($cpu.Name)"

    Add-Line "- Physical cores: $($cpu.NumberOfCores)"

    Add-Line "- Logical processors: $($cpu.NumberOfLogicalProcessors)"

    Add-Line "- RAM (GiB): $([math]::Round($computer.TotalPhysicalMemory / 1GB, 2))"

    $javaVersion = @(
        cmd.exe /c "java -version 2>&1"
    )

    Add-Output "Java version" $javaVersion

    Add-Line ""

    Add-Line "Timings are actual single-run observations."

    Add-Line "Pool creation, monitoring and shutdown contribute to measured overhead."

    $target = "-Dtest=ForkJoinConfigurationTest,ForkJoinPartialResultTest,ForkJoinTaskStatisticsTest,LogAnalysisTaskTest,LogClassificationActionTest,ForkJoinPoolManagerTest,ForkJoinAnalyzerTest"

    $newTests = Run-Maven `
        "Targeted Phase 5 automated tests" `
        @("clean", "test", $target)

    if ($newTests -ne 92) {

        throw "Expected 92 new tests, observed $newTests"
    }

    $allTests = Run-Maven `
        "Complete regression suite" `
        @("clean", "test")

    if ($allTests -ne 333) {

        throw "Expected 333 combined tests, observed $allTests"
    }

    $packageTests = Run-Maven `
        "Application packaging" `
        @("clean", "package")

    if ($packageTests -ne $allTests) {

        throw "Packaging and regression test counts differ"
    }

    Add-Line ""
    Add-Line "## Actual automated test summary"
    Add-Line ""
    Add-Line "| Metric | Result |"
    Add-Line "|---|---:|"
    Add-Line "| New Phase 5 tests passed | $newTests |"
    Add-Line "| Previous tests passed | $($allTests - $newTests) |"
    Add-Line "| Combined tests passed | $allTests |"
    Add-Line "| Failures | 0 |"
    Add-Line "| Errors | 0 |"
    Add-Line "| Skipped | 0 |"
    Add-Line "| Packaging | BUILD SUCCESS |"

    $sample = "datasets/sample/auth_sample.csv"

    Add-Line ""

    Add-Line "**Sample SHA-256:** $((Get-FileHash $sample).Hash)"

    foreach ($p in @(1,2,4,8)) {

        $result = Record-Demo "Sample" $sample $p 16

        if ($result.Records -ne 112 -or
            $result.Success -ne 77 -or
            $result.Failed -ne 35 -or
            $result.Invalid -ne 0 -or
            $result.Tasks -ne 15) {

            throw "Sample statistics differ from baseline"
        }
    }

    foreach ($t in @(1,4,8,28,32,64,128)) {

        $null = Record-Demo `
            "Granularity" $sample 4 $t
    }

    $empty = Join-Path $tempDir "empty.csv"

    "timestamp,ip,username,status" |
        Set-Content -Encoding ASCII $empty

    $result = Record-Demo `
        "Empty dataset" $empty 4 16

    if ($result.Records -ne 0 -or
        $result.Tasks -ne 1) {

        throw "Empty dataset validation failed"
    }

    $malformed = Join-Path $tempDir "malformed.csv"

    @"
timestamp,ip,username,status
2026-12-06 10:00:01,192.168.1.10,admin,SUCCESS
2026-12-06 10:00:02,192.168.1.10,admin,FAILED
2026-12-06 10:00:03,192.168.1.20,root,SUCCESS
2026-02-30 10:00:00,192.168.1.10,admin,FAILED
2026-12-06 10:00:05,192.168.1.10,admin,UNKNOWN
broken-row
"@ | Set-Content -Encoding ASCII $malformed

    $result = Record-Demo `
        "Malformed dataset" $malformed 4 1

    if ($result.Records -ne 6 -or
        $result.Success -ne 2 -or
        $result.Failed -ne 1 -or
        $result.Invalid -ne 3) {

        throw "Malformed-record accounting differs"
    }

    foreach ($f in @(1,3,10)) {

        $null = Record-Demo `
            "Security threshold" `
            $sample 4 16 $f
    }

    $jar = "java/target/distributed-security-log-analyzer-1.0-SNAPSHOT.jar"

    if (-not (Test-Path $jar)) {

        throw "Packaged JAR missing"
    }

    $null = Record-Demo `
        "Packaged JAR" $sample 4 16 5 $jar

    $large = Join-Path $tempDir "auth-100k.csv"

    $writer = [System.IO.StreamWriter]::new($large)

    try {

        $writer.WriteLine(
            "timestamp,ip,username,status"
        )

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

    Add-Line "**Large dataset SHA-256:** $((Get-FileHash $large).Hash)"

    foreach ($p in @(1,2,4,8)) {

        foreach ($t in @(128,1024,8192)) {

            $result = Record-Demo `
                "100k synthetic" $large $p $t

            if ($result.Records -ne 100000 -or
                $result.Success -ne 80000 -or
                $result.Failed -ne 20000 -or
                $result.Invalid -ne 0) {

                throw "Large dataset statistics mismatch"
            }
        }
    }

    Add-Line ""
    Add-Line "## Repeated execution validation"

    for ($i = 1; $i -le 10; $i++) {

        $result = Invoke-Demo `
            $sample 4 8 5

        Assert-Demo $result "Repeated execution $i"

        Add-Output `
            "Repeated execution $i - PASS" `
            $result.Lines

        Write-Host "Repeated execution $i passed" `
            -ForegroundColor Green
    }

    Add-Line ""
    Add-Line "## Invalid configuration validation"

    $cases = @(
        @{
            P = 0
            T = 16
            F = 5
            Message = "Parallelism must be between"
        },
        @{
            P = -1
            T = 16
            F = 5
            Message = "Parallelism must be between"
        },
        @{
            P = 4
            T = 0
            F = 5
            Message = "Task threshold must be positive"
        },
        @{
            P = 4
            T = -1
            F = 5
            Message = "Task threshold must be positive"
        },
        @{
            P = 4
            T = 16
            F = 0
            Message = "Failure threshold must be positive"
        },
        @{
            P = 4
            T = 16
            F = -1
            Message = "Failure threshold must be positive"
        }
    )

    foreach ($case in $cases) {

        $result = Invoke-Demo `
            $sample $case.P $case.T $case.F

        if ($result.ExitCode -eq 0 -or
            -not ($result.Lines -match
                [regex]::Escape($case.Message))) {

            throw "Invalid configuration not rejected"
        }

        Add-Output `
            "Invalid P=$($case.P) T=$($case.T) F=$($case.F) - PASS" `
            $result.Lines

        Write-Host "Invalid configuration rejected" `
            -ForegroundColor Green
    }

    Add-Line ""
    Add-Line "## Actual execution and performance summary"
    Add-Line ""
    Add-Line "| Dataset | P | T | F | Records | Success | Failed | Invalid | Tasks | Leaves | Depth | Min leaf | Max leaf | Workers | Steals | Alerts | Read | Sequential | Recursive | Detection | Pipeline | Action | Speedup | Efficiency | Result |"

    Add-Line "|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|"

    foreach ($row in $rows) {

        Add-Line $row
    }

    Add-Line ""
    Add-Line "## Git contribution history"

    $history = @(
        git --no-pager log main..HEAD `
            --format="%h %an %s"
    )

    Add-Output "Branch commits" $history

    if ($rows.Count -ne 29) {

        throw "Expected 29 recorded configurations"
    }

    Add-Line ""
    Add-Line "## Validation conclusion"
    Add-Line ""
    Add-Line "- New Phase 5 tests passed: $newTests"
    Add-Line "- Combined automated tests passed: $allTests"
    Add-Line "- Practical configurations passed: $($rows.Count)"
    Add-Line "- Repeated execution checks passed: 10"
    Add-Line "- Invalid configuration checks passed: 6"
    Add-Line "- Largest dataset validated: 100000 records"
    Add-Line "- RecursiveTask statistics matched sequential statistics."
    Add-Line "- Complete structured security equivalence passed."
    Add-Line "- RecursiveAction preserved record order and classification."
    Add-Line "- Recursive task-tree consistency checks passed."
    Add-Line "- Both dedicated pools terminated in every successful run."
    Add-Line "- Final global detection remains sequential."
    Add-Line "- Controlled performance optimization remains a separate task."

    $reportPath = Join-Path $root `
        "docs/phase-5-arqam-validation-results.md"

    $report | Set-Content `
        -Path $reportPath `
        -Encoding UTF8

    Write-Host "`nPHASE 5 VALIDATION SUCCESSFUL" `
        -ForegroundColor Green

    Write-Host "New tests: $newTests"

    Write-Host "Combined tests: $allTests"

    Write-Host "Practical configurations: $($rows.Count)"

    Write-Host "Repeated executions: 10"

    Write-Host "Invalid configurations: 6"

    Write-Host "Results saved to: $reportPath"

} catch {

    Add-Line ""
    Add-Line "## Validation failure"

    Add-Line $_.Exception.Message

    $report | Set-Content `
        -Encoding UTF8 `
        -Path "docs/phase-5-arqam-validation-failed.md"

    throw

} finally {

    Remove-Item $tempDir `
        -Recurse `
        -Force `
        -ErrorAction SilentlyContinue
}
