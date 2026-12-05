$ErrorActionPreference = "Stop"

$root = "results/phase-04"

$sizes = @(1000, 10000, 100000, 1000000)

$summary = @()

$raw = @()

foreach ($size in $sizes) {

    $directory = "$root/pipeline/$size"

    $summaryFile = "$directory/pipeline-summary.csv"

    $rawFile = "$directory/pipeline-raw.csv"

    if (-not (Test-Path $summaryFile)) {

        throw "Missing summary: $summaryFile"
    }

    if (-not (Test-Path $rawFile)) {

        throw "Missing raw measurements: $rawFile"
    }

    $datasetSummary = @(Import-Csv $summaryFile)

    $datasetRaw = @(Import-Csv $rawFile)

    if ($datasetSummary.Count -ne 16) {

        throw "Expected 16 configurations for $size records"
    }

    if ($datasetRaw.Count -ne 80) {

        throw "Expected 80 measurement triplets for $size records"
    }

    foreach ($row in $datasetSummary) {

        if ([int]$row.records -ne $size) {

            throw "Incorrect dataset record count"
        }

        if ($row.results_match -ne "true") {

            throw "Security result mismatch for $size records"
        }

        if ([double]$row.pipeline_ms -le 0) {

            throw "Invalid pipeline execution time"
        }

        if ([double]$row.speedup -le 0) {

            throw "Invalid speedup"
        }
    }

    $summary += $datasetSummary

    $raw += $datasetRaw

    Write-Host "PASS: $size records"
}

if ($summary.Count -ne 64) {

    throw "Expected 64 total configurations"
}

if ($raw.Count -ne 320) {

    throw "Expected 320 total measured triplets"
}

$uniqueConfigurations = @(
    $summary |
        Group-Object records, consumers, queue_capacity
)

if ($uniqueConfigurations.Count -ne 64) {

    throw "Missing or duplicate benchmark configurations"
}

foreach ($configuration in $uniqueConfigurations) {

    if ($configuration.Count -ne 1) {

        throw "Duplicate benchmark configuration"
    }
}

$summary |
    Export-Csv "$root/pipeline-summary.csv" `
        -NoTypeInformation -Encoding UTF8

$raw |
    Export-Csv "$root/pipeline-raw.csv" `
        -NoTypeInformation -Encoding UTF8

Write-Host "`n======================================"

Write-Host "FINAL VALIDATION PASSED"

Write-Host "Configurations: $($summary.Count)"

Write-Host "Measured triplets: $($raw.Count)"

Write-Host "All security analysis results match"

Write-Host "======================================"

$best = @(
    $summary |
        Group-Object records |
        ForEach-Object {

            $_.Group |
                Sort-Object {
                    [double]$_.pipeline_ms
                } |
                Select-Object -First 1
        }
)

Write-Host "`nFASTEST PIPELINE CONFIGURATIONS"

$best |
    Select-Object records,
                  consumers,
                  queue_capacity,
                  pipeline_ms,
                  speedup,
                  worker_efficiency,
                  throughput |
    Format-Table -AutoSize

$best |
    Export-Csv "$root/pipeline-best-configurations.csv" `
        -NoTypeInformation -Encoding UTF8