$ErrorActionPreference = "Stop"

$doc = "docs/phase-04-synchronization.md"

$directory = "docs/screenshots/phase-04"

if (-not (Test-Path $doc)) {
    throw "Phase 4 documentation not found"
}

if (-not (Test-Path $directory)) {
    throw "Screenshot directory not found"
}

$screenshots = [ordered]@{
    "mahnoor-forced-race.png" = "Forced Race Condition Demonstration"
    "mahnoor-counter-results.png" = "Synchronization Counter Comparison"
    "mahnoor-concurrent-tests.png" = "Concurrent Result Automated Testing"
    "mahnoor-all-tests.png" = "Complete Regression Testing"
    "mahnoor-sync-benchmark.png" = "Synchronization Benchmark Results"
    "mahnoor-pipeline-execution.png" = "Producer-Consumer Execution"
    "mahnoor-queue-benchmark.png" = "Queue Capacity Experiments"
    "mahnoor-validation.png" = "Complete Benchmark Consistency Validation"
    "mahnoor-performance-report.png" = "Best Performance Configurations"
    "mahnoor-performance-graphs.png" = "Actual Performance Graphs"
    "mahnoor-github-commits.png" = "Individual GitHub Contributions"
}

$captions = @{

    "mahnoor-forced-race.png" = "Demonstrates a deterministic race condition in which two attempted increments produce only one retained update."

    "mahnoor-counter-results.png" = "Compares unsafe counters, synchronized methods, synchronized blocks, ReentrantLock and AtomicInteger."

    "mahnoor-concurrent-tests.png" = "Shows automated testing of concurrent result collection and synchronization techniques."

    "mahnoor-all-tests.png" = "Records the complete Maven regression testing results for the integrated application."

    "mahnoor-sync-benchmark.png" = "Displays actual synchronization benchmark measurements, execution times and lost updates."

    "mahnoor-pipeline-execution.png" = "Shows actual security log analysis using the producer-consumer implementation."

    "mahnoor-queue-benchmark.png" = "Compares measured performance across different consumer counts and bounded queue capacities."

    "mahnoor-validation.png" = "Shows benchmark aggregation and security result consistency verification."

    "mahnoor-performance-report.png" = "Displays the best measured pipeline configurations, speedup, efficiency and throughput."

    "mahnoor-performance-graphs.png" = "Shows a performance visualization generated from actual benchmark measurements."

    "mahnoor-github-commits.png" = "Records Mahnoor's individual development branch and meaningful Git contributions."
}

$section = @()

$section += "<!-- PHASE4-SCREENSHOTS-START -->"

$section += ""

$section += "## 28. Execution Screenshot Evidence"

$section += ""

$number = 1

$missing = @()

foreach ($name in $screenshots.Keys) {

    $path = Join-Path $directory $name

    if (-not (Test-Path $path)) {

        $missing += $name

        continue
    }

    $title = $screenshots[$name]

    $caption = $captions[$name]

    $section += "### Screenshot ${number}: $title"

    $section += ""

    $section += "![$title](screenshots/phase-04/$name)"

    $section += ""

    $section += "**Explanation:** $caption"

    $section += ""

    Write-Host "ADDED: $name" -ForegroundColor Green

    $number++
}

if ($missing.Count -gt 0) {

    Write-Host "`nMissing screenshots:" -ForegroundColor Red

    $missing | ForEach-Object {
        Write-Host $_
    }

    throw "Collect all required screenshots before continuing"
}

$section += "<!-- PHASE4-SCREENSHOTS-END -->"

$content = Get-Content $doc -Raw -Encoding UTF8

$pattern = "(?s)<!-- PHASE4-SCREENSHOTS-START -->.*?<!-- PHASE4-SCREENSHOTS-END -->"

$content = [regex]::Replace($content, $pattern, "")

$newContent = $content.TrimEnd() + "`r`n`r`n" + ($section -join "`r`n")

Set-Content -Path $doc -Value $newContent -Encoding UTF8

Write-Host "`n======================================" -ForegroundColor Green

Write-Host "SCREENSHOT DOCUMENTATION UPDATED" -ForegroundColor Green

Write-Host "Screenshots added: $($number - 1)"

Write-Host "Missing screenshots: $($missing.Count)"

Write-Host "Documentation: $doc"

Write-Host "======================================" -ForegroundColor Green