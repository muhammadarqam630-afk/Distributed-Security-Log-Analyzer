
param(
    [Parameter(Mandatory=$true)]
    [string]$Adapter,

    [Parameter(Mandatory=$true)]
    [ValidateSet('localhost','lan')]
    [string]$Topology,

    [Parameter(Mandatory=$true)]
    [string]$WorkersFile,

    [int[]]$Sizes = @(1000,10000,100000),
    [int[]]$WorkerCounts = @(1,2),
    [int[]]$ThreadCounts = @(1,2,4),
    [int]$Warmups = 2,
    [int]$Runs = 5,
    [int]$Threshold = 1024,
    [int]$LocalThreads = 4,

    [switch]$Resume
)

$ErrorActionPreference = 'Stop'

$root = "results/phase-06/$Topology"
$progressFile = "$root/matrix-progress.csv"

if (Test-Path "$root/matrix.csv") {
    throw "Matrix already completed."
}

New-Item -ItemType Directory -Force $root | Out-Null

$base = @(
    Get-Content $WorkersFile |
    Where-Object {
        $_.Trim() -and !$_.StartsWith('#')
    }
)

$manifest = @()

if (Test-Path $progressFile) {
    if (!$Resume) {
        throw "Existing progress detected. Use -Resume."
    }

    $manifest = @(Import-Csv $progressFile)
}

function Invoke-Cli([string[]]$Arguments) {

    & java -Xms512m -Xmx2g `
        -cp java/target/classes `
        com.dsla.benchmark.phase6.Phase6Cli @Arguments

    if ($LASTEXITCODE -ne 0) {
        throw "Java failed: $Arguments"
    }
}

function Test-CompletedRun([string]$dir) {

    foreach ($file in @(
        "summary.csv",
        "raw.csv",
        "attempts.csv"
    )) {
        if (!(Test-Path "$dir/$file")) {
            return $false
        }
    }

    $summary = @(Import-Csv "$dir/summary.csv")
    $raw = @(Import-Csv "$dir/raw.csv")
    $attempts = @(Import-Csv "$dir/attempts.csv")

    if ($summary.Count -ne 5) {
        return $false
    }

    if ($raw.Count -ne (5 * $Runs)) {
        return $false
    }

    if ($attempts.Count -eq 0) {
        return $false
    }

    if (@($summary | Where-Object {
        $_.results_match -ne "true"
    }).Count -gt 0) {
        return $false
    }

    if (@($raw | Where-Object {
        $_.results_match -ne "true"
    }).Count -gt 0) {
        return $false
    }

    if (@($attempts | Where-Object {
        $_.accepted -ne "true" -or
        [int]$_.attempt -ne 1
    }).Count -gt 0) {
        return $false
    }

    return $true
}

foreach ($n in $WorkerCounts) {

    if ($n -lt 1 -or $n -gt $base.Count) {
        throw "Invalid worker count"
    }

    foreach ($mode in @(
        'SEQUENTIAL',
        'MULTITHREADED',
        'FORK_JOIN'
    )) {

        $threadsToUse = if ($mode -eq 'SEQUENTIAL') {
            @(1)
        } else {
            $ThreadCounts
        }

        foreach ($threads in $threadsToUse) {

            $label = "w$n-$mode-t$threads"
            $config = "$root/$label-workers.tsv"
            $weights = "$root/$label-capacity.tsv"

            $expectedConfig = @(
                $base |
                Select-Object -First $n |
                ForEach-Object {
                    $p = $_ -split "`t"

                    if ($p.Count -ne 4) {
                        throw "Bad worker TSV"
                    }

                    "$($p[0])`t$($p[1])`t$($p[2])`t$threads"
                }
            )

            $existing = @(
                $manifest | Where-Object {
                    $_.workers -eq "$n" -and
                    $_.local_mode -eq $mode -and
                    $_.local_threads -eq "$threads"
                }
            )

            if ($existing.Count -gt 0) {

                if (!(Test-Path $config) -or
                    !(Test-Path $weights) -or
                    !(Test-Path "$weights.raw.csv")) {
                    throw "Missing existing calibration: $label"
                }

                if (Compare-Object @(Get-Content $config) $expectedConfig) {
                    throw "Worker configuration changed: $label"
                }

                Write-Host "REUSE calibration: $label" `
                    -ForegroundColor Cyan

            } else {

                $expectedConfig |
                    Set-Content -Encoding UTF8 $config

                Invoke-Cli @(
                    'distributed-calibrate',
                    $Adapter,
                    'datasets/generated/auth_calibration_10000.csv',
                    $config,
                    $mode,
                    "$Threshold",
                    $weights,
                    "$Warmups",
                    "$Runs"
                )
            }

            foreach ($size in $Sizes) {

                foreach ($strategy in @(
                    'EQUAL',
                    'WEIGHTED'
                )) {

                    $dir = "$root/$label/$size/$strategy"

                    $previous = @(
                        $manifest | Where-Object {
                            $_.directory -eq $dir
                        }
                    )

                    if ($previous.Count -gt 0) {

                        if ($previous.Count -ne 1 -or
                            $previous[0].warmups -ne "$Warmups" -or
                            $previous[0].runs -ne "$Runs" -or
                            $previous[0].threshold -ne "$Threshold" -or
                            $previous[0].baseline_threads -ne "$LocalThreads") {
                            throw "Incompatible previous configuration: $dir"
                        }

                        if (!(Test-CompletedRun $dir)) {
                            throw "Invalid existing result: $dir"
                        }

                        Write-Host "SKIP completed: $dir" `
                            -ForegroundColor Green

                        continue
                    }

                    if (Test-Path $dir) {
                        throw "Unregistered result directory: $dir"
                    }

                    $capacity = if ($strategy -eq 'EQUAL') {
                        '-'
                    } else {
                        $weights
                    }

                    Write-Host "RUN: $dir" `
                        -ForegroundColor Yellow

                    Invoke-Cli @(
                        'distributed-benchmark',
                        $Adapter,
                        "datasets/generated/auth_$size.csv",
                        $config,
                        $mode,
                        "$Threshold",
                        $strategy,
                        $capacity,
                        "$LocalThreads",
                        "$Warmups",
                        "$Runs",
                        $dir
                    )

                    if (!(Test-CompletedRun $dir)) {
                        throw "New result validation failed: $dir"
                    }

                    $manifest += [pscustomobject]@{
                        topology = $Topology
                        workers = $n
                        local_mode = $mode
                        local_threads = $threads
                        baseline_threads = $LocalThreads
                        threshold = $Threshold
                        records = $size
                        strategy = $strategy
                        warmups = $Warmups
                        runs = $Runs
                        directory = $dir
                    }

                    $manifest |
                        Export-Csv $progressFile `
                        -NoTypeInformation `
                        -Encoding UTF8

                    Write-Host "Completed configurations: $($manifest.Count)"
                }
            }
        }
    }
}

$expected = $WorkerCounts.Count *
    (1 + 2 * $ThreadCounts.Count) *
    $Sizes.Count * 2

if ($manifest.Count -ne $expected) {
    throw "Matrix count mismatch"
}

$manifest |
    Export-Csv "$root/matrix.csv" `
    -NoTypeInformation `
    -Encoding UTF8

Write-Host "Completed configurations: $($manifest.Count)" `
    -ForegroundColor Green
