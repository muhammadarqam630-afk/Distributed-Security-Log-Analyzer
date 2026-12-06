$ErrorActionPreference = "Stop"

$root = "results/phase-05"

$sizes = @(1000, 10000, 100000, 1000000)

$modes = @(
    "SEQUENTIAL",
    "MULTITHREADED",
    "PRODUCER_CONSUMER",
    "FORK_JOIN"
)

$summary = @()
$raw = @()
$best = @()

foreach ($size in $sizes) {

    $dir = "$root/tuning/$size"

    $s = @(Import-Csv "$dir/phase5-summary.csv")

    $r = @(Import-Csv "$dir/phase5-raw.csv")

    $b = @(Import-Csv "$dir/best-thresholds.csv")

    if ($s.Count -ne 80) {
        throw "Incorrect summary count: $size"
    }

    if ($r.Count -ne 400) {
        throw "Incorrect raw count: $size"
    }

    if ($b.Count -ne 4) {
        throw "Incorrect recommendation count: $size"
    }

    foreach ($p in @(1,2,4,8)) {

        foreach ($threshold in @(64,256,1024,4096,16384)) {

            foreach ($mode in $modes) {

                $rows = @($s | Where-Object {
                    [int]$_.records -eq $size -and
                    [int]$_.parallelism -eq $p -and
                    [int]$_.threshold -eq $threshold -and
                    $_.mode -eq $mode
                })

                if ($rows.Count -ne 1) {
                    throw "Missing or duplicate configuration"
                }

                if ($rows[0].results_match -ne "true") {
                    throw "Security result mismatch"
                }

                if ([double]$rows[0].median_ms -le 0) {
                    throw "Invalid measured time"
                }

                $trials = @($r | Where-Object {
                    [int]$_.records -eq $size -and
                    [int]$_.parallelism -eq $p -and
                    [int]$_.threshold -eq $threshold -and
                    $_.mode -eq $mode
                })

                if ($trials.Count -ne 5) {
                    throw "Missing measured trials"
                }

                if (@($trials.run | Sort-Object -Unique).Count -ne 5) {
                    throw "Duplicate measured trials"
                }

                foreach ($trial in $trials) {

                    if ([double]$trial.time_ms -le 0) {
                        throw "Nonpositive raw measurement"
                    }

                    if ($mode -eq "FORK_JOIN") {

                        if ($trial.steals -eq "NA" -or $trial.leaf_tasks -eq "NA") {
                            throw "Missing actual ForkJoin telemetry"
                        }

                        if ([long]$trial.steals -lt 0 -or [long]$trial.leaf_tasks -lt 1) {
                            throw "Invalid ForkJoin telemetry"
                        }
                    }
                }
            }
        }
    }

    foreach ($p in @(1,2,4,8)) {

        $recommendation = @($b | Where-Object {
            [int]$_.parallelism -eq $p -and
            [int]$_.records -eq $size
        })

        if ($recommendation.Count -ne 1) {
            throw "Missing threshold recommendation"
        }

        $observedBest = $s | Where-Object {
            $_.mode -eq "FORK_JOIN" -and
            [int]$_.parallelism -eq $p
        } | Sort-Object @{Expression={[double]$_.median_ms}}, @{Expression={[int]$_.threshold}} | Select-Object -First 1

        if ([double]$recommendation[0].median_ms -gt ([double]$observedBest.median_ms + 0.000001)) {
            throw "Threshold recommendation is not the observed minimum"
        }
    }

    $summary += $s
    $raw += $r
    $best += $b

    Write-Host "PASS: $size records"
}

if ($summary.Count -ne 320 -or $raw.Count -ne 1600 -or $best.Count -ne 16) {
    throw "Incorrect combined experiment counts"
}

$summary | Export-Csv "$root/phase5-summary.csv" -NoTypeInformation -Encoding UTF8

$raw | Export-Csv "$root/phase5-raw.csv" -NoTypeInformation -Encoding UTF8

$best | Export-Csv "$root/best-thresholds.csv" -NoTypeInformation -Encoding UTF8

Write-Host "`nFINAL TUNING VALIDATION PASSED"

Write-Host "Configurations: 80"
Write-Host "Summary rows: $($summary.Count)"
Write-Host "Measured executions: $($raw.Count)"
Write-Host "Threshold recommendations: $($best.Count)"

$best | Format-Table records,parallelism,threshold,median_ms,speedup -AutoSize