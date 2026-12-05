$ErrorActionPreference = "Stop"

$doc = "docs/phase-04-synchronization.md"

$root = "results/phase-04"

$sync = @(
    Import-Csv "$root/synchronization/synchronization-summary.csv"
)

$pipeline = @(
    Import-Csv "$root/pipeline-summary.csv"
)

$raw = @(
    Import-Csv "$root/pipeline-raw.csv"
)

$testSummary = Get-Content "$root/test-results.txt" |
    Select-String "Tests run:" |
    Select-Object -Last 1

if (-not $testSummary) {

    throw "Maven test summary not found"
}

if ($testSummary.Line -notmatch
    "Failures:\s*0,\s*Errors:\s*0,\s*Skipped:\s*0") {

    throw "The final tests have not all passed"
}

if ($sync.Count -ne 20) {

    throw "Expected 20 synchronization configurations"
}

if ($pipeline.Count -ne 64) {

    throw "Expected 64 pipeline configurations"
}

if ($raw.Count -ne 320) {

    throw "Expected 320 measured triplets"
}

$incorrect = @(
    $pipeline |
        Where-Object {
            $_.results_match -ne "true"
        }
)

if ($incorrect.Count -ne 0) {

    throw "Pipeline result mismatch detected"
}

$protected = @(
    $sync |
        Where-Object {
            $_.mode -ne "UNSAFE"
        }
)

$incorrectProtected = @(
    $protected |
        Where-Object {
            [int]$_.correct_runs -ne [int]$_.runs
        }
)

if ($incorrectProtected.Count -ne 0) {

    throw "A protected counter experiment failed"
}

$faster = @(
    $pipeline |
        Where-Object {
            [double]$_.speedup -gt 1
        }
)

$slower = @(
    $pipeline |
        Where-Object {
            [double]$_.speedup -lt 1
        }
)

$equal = @(
    $pipeline |
        Where-Object {
            [double]$_.speedup -eq 1
        }
)

$bestSpeedup = $pipeline |
    Sort-Object {
        [double]$_.speedup
    } -Descending |
    Select-Object -First 1

$bestThroughput = $pipeline |
    Sort-Object {
        [double]$_.throughput
    } -Descending |
    Select-Object -First 1

$unsafeLost = (
    $sync |
        Where-Object {
            $_.mode -eq "UNSAFE"
        } |
        Measure-Object `
            -Property lost_updates `
            -Sum
).Sum

$bestProtected = $protected |
    Sort-Object {
        [double]$_.median_ms
    } |
    Select-Object -First 1

$lines = @()

$lines += "<!-- ACTUAL-PHASE4-RESULTS-START -->"

$lines += ""

$lines += "## 19. Verified Automated Testing"

$lines += ""

$lines += ('```text')

$lines += $testSummary.Line

$lines += ('```')

$lines += ""

$lines += "## 20. Actual Synchronization Results"

$lines += ""

$lines += "| Mode | Threads | Median ms | Mean ms | Correct runs | Lost updates | Attempted ops/s | Speedup | Efficiency % |"

$lines += "|---|---:|---:|---:|---:|---:|---:|---:|---:|"

foreach ($row in $sync) {

    $lines += "| $($row.mode) | $($row.threads) | $($row.median_ms) | $($row.mean_ms) | $($row.correct_runs)/$($row.runs) | $($row.lost_updates) | $($row.attempted_throughput) | $($row.speedup) | $($row.efficiency_percent) |"
}

$lines += ""

$lines += "### Synchronization Observations"

$lines += ""

$lines += "- Total configurations: $($sync.Count)"

$lines += "- Protected configurations: $($protected.Count)"

$lines += "- Incorrect protected configurations: $($incorrectProtected.Count)"

$lines += "- Total observed unsafe lost updates: $unsafeLost"

$lines += "- Lowest protected median time: $($bestProtected.median_ms) ms"

$lines += "- Technique: $($bestProtected.mode)"

$lines += "- Threads: $($bestProtected.threads)"

$lines += ""

$lines += "Unsafe counter timing is not treated as correctness-qualified speedup."

$lines += ""

$lines += "## 21. Actual Producer-Consumer Results"

$lines += ""

$lines += "| Records | Consumers | Capacity | Sequential ms | Phase 3 ms | Pipeline ms | Speedup | Consumer efficiency % | Worker efficiency % | Throughput | Match |"

$lines += "|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|"

foreach ($row in $pipeline) {

    $lines += "| $($row.records) | $($row.consumers) | $($row.queue_capacity) | $($row.sequential_ms) | $($row.parallel_ms) | $($row.pipeline_ms) | $($row.speedup) | $($row.consumer_efficiency) | $($row.worker_efficiency) | $($row.throughput) | $($row.results_match) |"
}

$lines += ""

$lines += "## 22. Fastest Configuration Per Dataset"

$lines += ""

$lines += "| Records | Consumers | Queue capacity | Pipeline ms | Speedup | Worker efficiency % |"

$lines += "|---:|---:|---:|---:|---:|---:|"

$groups = $pipeline | Group-Object records

foreach ($group in $groups) {

    $best = $group.Group |
        Sort-Object {
            [double]$_.pipeline_ms
        } |
        Select-Object -First 1

    $lines += "| $($best.records) | $($best.consumers) | $($best.queue_capacity) | $($best.pipeline_ms) | $($best.speedup) | $($best.worker_efficiency) |"
}

$lines += ""

$lines += "## 23. Actual Performance Conclusions"

$lines += ""

$lines += "- Pipeline configurations completed: $($pipeline.Count)"

$lines += "- Raw measured triplets: $($raw.Count)"

$lines += "- Correctness mismatches: $($incorrect.Count)"

$lines += "- Faster than sequential: $($faster.Count)"

$lines += "- Slower than sequential: $($slower.Count)"

$lines += "- Equal at exported precision: $($equal.Count)"

$lines += ""

$lines += "### Highest Measured Speedup"

$lines += ""

$lines += "- Speedup: $($bestSpeedup.speedup)"

$lines += "- Dataset: $($bestSpeedup.records) records"

$lines += "- Consumers: $($bestSpeedup.consumers)"

$lines += "- Queue capacity: $($bestSpeedup.queue_capacity)"

$lines += "- Worker efficiency: $($bestSpeedup.worker_efficiency)%"

$lines += ""

$lines += "### Highest Measured Throughput"

$lines += ""

$lines += "- Throughput: $($bestThroughput.throughput) records per second"

$lines += "- Dataset: $($bestThroughput.records) records"

$lines += "- Consumers: $($bestThroughput.consumers)"

$lines += "- Queue capacity: $($bestThroughput.queue_capacity)"

$lines += ""

if ($faster.Count -eq 0) {

    $lines += "No measured producer-consumer configuration outperformed sequential analysis."

    $lines += ""

    $lines += "Synchronization, queue operations, snapshot creation and the retained sequential detection stage are possible contributors. Further profiling would be needed to quantify their individual effects."

} else {

    $lines += "Producer-consumer processing outperformed sequential analysis in $($faster.Count) measured configurations."

    $lines += ""

    $lines += "The observed benefit depends on dataset size, consumer count and queue capacity."

}

$lines += ""

$lines += "## 24. Actual Security Validation Reports"

$lines += ""

$cases = @(
    "normal_logins",
    "brute_force",
    "distributed_attack",
    "password_spraying",
    "invalid_records",
    "threshold_boundary"
)

foreach ($case in $cases) {

    $file = "$root/$case-report.txt"

    if (-not (Test-Path $file)) {

        throw "Missing validation report: $file"
    }

    $lines += "### $case"

    $lines += ""

    $lines += ('```text')

    $lines += Get-Content $file

    $lines += ('```')

    $lines += ""
}

$lines += "## 25. Actual Race Condition Demonstration"

$lines += ""

$lines += ('```text')

$lines += Get-Content "$root/race-demonstration.txt"

$lines += ('```')

$lines += ""

$lines += "## 26. Experimental Environment"

$lines += ""

$lines += ('```text')

$lines += Get-Content "$root/environment.txt"

$lines += ('```')

$lines += ""

$lines += "## 27. Performance Graphs"

$lines += ""

$graphs = @(
    Get-ChildItem "$root/graphs" -Filter "*.png"
)

if ($graphs.Count -ne 21) {

    throw "Expected 21 actual performance graphs"
}

foreach ($graph in $graphs) {

    $caption = $graph.BaseName.Replace("-", " ")

    $lines += "### $caption"

    $lines += ""

    $lines += "![$caption](../results/phase-04/graphs/$($graph.Name))"

    $lines += ""

    $lines += "Figure: $caption, generated from actual benchmark measurements."

    $lines += ""
}

$lines += "<!-- ACTUAL-PHASE4-RESULTS-END -->"

$content = Get-Content $doc -Raw

$content = [regex]::Replace(

    $content,

    "(?s)<!-- ACTUAL-PHASE4-RESULTS-START -->.*?<!-- ACTUAL-PHASE4-RESULTS-END -->",

    ""
)

$newContent = $content.TrimEnd() +
    "`r`n`r`n" +
    ($lines -join "`r`n")

$newContent |
    Set-Content $doc -Encoding UTF8

Write-Host "`nPHASE 4 DOCUMENTATION UPDATED"

Write-Host "Synchronization configurations: $($sync.Count)"

Write-Host "Pipeline configurations: $($pipeline.Count)"

Write-Host "Raw measured triplets: $($raw.Count)"

Write-Host "Performance graphs: $($graphs.Count)"

Write-Host "Actual regression summary included"

Write-Host "Actual security reports included"