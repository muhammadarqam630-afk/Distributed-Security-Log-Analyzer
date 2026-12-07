
$ErrorActionPreference = "Stop"

Set-Location (Split-Path -Parent $PSScriptRoot)

$dataset = "datasets/generated/phase6-large-100000.csv"

$runId = (Get-Date -Format "yyyyMMdd-HHmmss") +
    "-" + [guid]::NewGuid().ToString("N").Substring(0,8)

$output = "results/phase-06/arqam/large/$runId"

New-Item -ItemType Directory -Force $output | Out-Null

$workers = @(
    "arqam-worker-a@127.0.0.1:5001",
    "arqam-worker-b@127.0.0.1:5002",
    "arqam-worker-c@127.0.0.1:5003"
)

$listeners = @(
    Get-NetTCPConnection -State Listen |
    Where-Object {
        $_.LocalPort -in @(5001,5002,5003)
    }
)

if ($listeners.Count -ne 3 -or
    @($listeners.OwningProcess |
        Sort-Object -Unique).Count -ne 3) {

    throw "Three independent worker processes are required"
}

foreach ($listener in $listeners) {
    if ($listener.LocalAddress -ne "127.0.0.1") {
        throw "Expected localhost worker"
    }

    if ((Get-Process -Id $listener.OwningProcess).ProcessName -notin @("java","javaw")) {
        throw "Expected Java worker process"
    }
}

if (-not (Test-Path $dataset)) {
    throw "Large dataset missing"
}

$datasetHash = (Get-FileHash $dataset -Algorithm SHA256).Hash

$commit = (git rev-parse HEAD).Trim()

$java = (Get-Command java.exe).Source

$results = @()

$configurations = @()

# Experiment group 1: processing modes
foreach ($mode in @("SEQUENTIAL","MULTITHREADED","FORK_JOIN")) {

    $configurations += [pscustomobject]@{
        Group = "Mode"
        Mode = $mode
        Workers = 3
        Partition = 1024
    }
}

# Experiment group 2: worker counts
foreach ($count in @(1,2,3)) {

    $configurations += [pscustomobject]@{
        Group = "Workers"
        Mode = "FORK_JOIN"
        Workers = $count
        Partition = 1024
    }
}

# Experiment group 3: partition sizes
foreach ($size in @(256,512,1024,2048,4096)) {

    $configurations += [pscustomobject]@{
        Group = "Partition"
        Mode = "FORK_JOIN"
        Workers = 3
        Partition = $size
    }
}

# Experiment group 4: repeated execution
foreach ($repeat in 1..5) {

    $configurations += [pscustomobject]@{
        Group = "Repeat"
        Mode = "FORK_JOIN"
        Workers = 3
        Partition = 1024
    }
}

function Get-Metric {

    param([string]$Text,[string]$Name)

    $pattern = "(?m)^" +
        [regex]::Escape($Name) +
        ":\s*([^\r\n]+)"

    $match = [regex]::Match($Text,$pattern)

    if (-not $match.Success) {
        throw "Missing metric: $Name"
    }

    return $match.Groups[1].Value.Trim()
}

$index = 0

foreach ($config in $configurations) {

    $index++

    $registry = (
        $workers[0..($config.Workers - 1)] -join ","
    )

    $parallelism = if ($config.Mode -eq "SEQUENTIAL") {
        1
    } else {
        4
    }

    $name = "{0:D2}-{1}-{2}-w{3}-p{4}" -f `
        $index,
        $config.Group,
        $config.Mode,
        $config.Workers,
        $config.Partition

    $report = "$output/$name-report.txt"

    $arguments = @(
        "-cp",
        "java/target/classes",
        "com.dsla.distributed.cli.CoordinatorMain",
        "--dataset", $dataset,
        "--workers", $registry,
        "--mode", $config.Mode,
        "--partition-size", "$($config.Partition)",
        "--parallelism", "$parallelism",
        "--task-threshold", "128",
        "--failure-threshold", "5",
        "--concurrency", "$($config.Workers)",
        "--verify",
        "--attempts",
        "--report", $report
    )

    Write-Host ""
    Write-Host "[$index/16] $name" -ForegroundColor Cyan

    $info = New-Object System.Diagnostics.ProcessStartInfo

    $info.FileName = $java
    $info.Arguments = $arguments -join " "
    $info.WorkingDirectory = (Get-Location).Path
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true

    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $info

    try {

        if (-not $process.Start()) {
            throw "Unable to start coordinator"
        }

        $stdout = $process.StandardOutput.ReadToEndAsync()

        $stderr = $process.StandardError.ReadToEndAsync()

        if (-not $process.WaitForExit(300000)) {

            $process.Kill()
            $process.WaitForExit()

            throw "Coordinator exceeded experiment deadline"
        }

        $process.WaitForExit()

        $exitCode = $process.ExitCode

        $text = $stdout.GetAwaiter().GetResult()

        $errors = $stderr.GetAwaiter().GetResult()
    }
    finally {
        $process.Dispose()
    }

    $text | Set-Content "$output/$name-output.txt" -Encoding UTF8

    $errors | Set-Content "$output/$name-errors.txt" -Encoding UTF8

    if ($exitCode -ne 0) {

        Write-Host $errors

        throw "Coordinator failed: $name"
    }

    if ($text -notmatch "Structured security equivalence: true" -or
        $text -notmatch "DISTRIBUTED ANALYSIS COMPLETE") {

        throw "Structured equivalence failed: $name"
    }

    if ((Get-Metric $text "Total Logs") -ne "100000" -or
        (Get-Metric $text "Successful Logins") -ne "70000" -or
        (Get-Metric $text "Failed Logins") -ne "30000" -or
        (Get-Metric $text "Invalid Logs") -ne "0") {

        throw "Unexpected record accounting: $name"
    }

    $expectedTasks = [math]::Ceiling(
        100000 / $config.Partition
    )

    $tasks = [int](Get-Metric $text "Generated tasks")

    $accepted = [int](Get-Metric $text "Accepted responses")

    $unique = [int](Get-Metric $text "Accepted unique task identifiers")

    $participating = [int](Get-Metric $text "Participating workers")

    $failed = [int](Get-Metric $text "Failed attempts")

    $retries = [int](Get-Metric $text "Retry attempts")

    $peak = [int](Get-Metric $text "Peak concurrent exchanges")

    if ($tasks -ne $expectedTasks -or
        $accepted -ne $tasks -or
        $unique -ne $tasks -or
        $participating -ne $config.Workers -or
        $failed -ne 0 -or
        $retries -ne 0 -or
        $peak -lt 1 -or
        $peak -gt $config.Workers -or
        (Get-Metric $text "Ignored duplicate responses") -ne "0" -or
        (Get-Metric $text "Records covered by worker results") -ne "100000") {

        throw "Task or worker accounting failed: $name"
    }

    $duration = [double]::Parse(
        (Get-Metric $text "Total analysis time (ms)"),
        [Globalization.CultureInfo]::InvariantCulture
    )

    if ($duration -le 0) {
        throw "Invalid analysis duration"
    }

    $row = [pscustomobject]@{
        Experiment = $index
        Group = $config.Group
        Mode = $config.Mode
        Workers = $config.Workers
        PartitionSize = $config.Partition
        Tasks = $tasks
        Accepted = $accepted
        UniqueAccepted = $unique
        PeakConcurrency = $peak
        Retries = $retries
        Records = 100000
        Alerts = [int](Get-Metric $text "Total Alerts")
        AnalysisMs = $duration
        RecordsPerSecond = [math]::Round(
            100000 / ($duration / 1000), 2
        )
        Equivalent = $true
    }

    $results += $row

    $results | Export-Csv `
        "$output/measurements.csv" `
        -NoTypeInformation

    Write-Host (
        "PASS: Records=100000 Tasks=$tasks " +
        "Workers=$participating TimeMs=$duration"
    ) -ForegroundColor Green
}

if ((Get-FileHash $dataset -Algorithm SHA256).Hash -ne $datasetHash) {

    throw "Dataset changed during validation"
}

if ((git rev-parse HEAD).Trim() -ne $commit) {

    throw "Source commit changed during validation"
}

$markdown = @(
    "# Phase 6 - Large Dataset Localhost Validation",
    "",
    "**Tested commit:** $commit",
    "",
    "**Run ID:** $runId",
    "",
    "**Dataset SHA-256:** $datasetHash",
    "",
    "**Environment:** Three independent localhost worker JVMs.",
    "",
    "## Actual worker process information",
    "",
    '```text',
    ($listeners |
        Format-Table LocalAddress,LocalPort,OwningProcess |
        Out-String),
    '```',
    "",
    "## Actual measurements",
    "",
    "| Experiment | Group | Mode | Workers | Partition | Tasks | Peak concurrency | Analysis ms | Records/sec | Equivalent |",
    "|---:|---|---|---:|---:|---:|---:|---:|---:|---|"
)

foreach ($row in $results) {

    $markdown += (
        "| $($row.Experiment) | $($row.Group) | " +
        "$($row.Mode) | $($row.Workers) | " +
        "$($row.PartitionSize) | $($row.Tasks) | " +
        "$($row.PeakConcurrency) | $($row.AnalysisMs) | " +
        "$($row.RecordsPerSecond) | $($row.Equivalent) |"
    )
}

$markdown += @(
    "",
    "## Validation summary",
    "",
    "- Configurations passed: $($results.Count)",
    "- Records processed per configuration: 100000",
    "- Total records processed across executions: 1600000",
    "- Complete structured equivalence: true",
    "- Missing or duplicate accepted tasks: none",
    "- Unexpected retries: none",
    "",
    "Measured timings include distributed scheduling and global detection.",
    "They exclude CSV reading, reference verification and report export.",
    "",
    "These are independent JVM correctness and exploratory timing experiments.",
    "They are not controlled speedup benchmarks or physical multi-computer results.",
    "",
    "**Validation status: PASS**"
)

$markdown | Set-Content `
    "docs/phase-6-arqam-large-validation.md" `
    -Encoding UTF8

$results |
    Format-Table Experiment,Group,Mode,Workers,PartitionSize,Tasks,AnalysisMs,Equivalent

Write-Host ""
Write-Host "LARGE DATASET VALIDATION SUCCESSFUL" -ForegroundColor Green
Write-Host "Configurations passed: $($results.Count)"
Write-Host "Total records processed: 1600000"
Write-Host "Evidence: $output"
