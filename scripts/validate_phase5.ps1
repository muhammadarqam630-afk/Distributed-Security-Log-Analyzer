$ErrorActionPreference = "Stop"

$root = "results/phase-05"

$summary = @(Import-Csv "$root/phase5-summary.csv")

$raw = @(Import-Csv "$root/phase5-raw.csv")

$best = @(Import-Csv "$root/best-thresholds.csv")

$confirmation = @(Import-Csv "$root/threshold-confirmation.csv")

$confirmationSummary = @(Import-Csv "$root/confirmation-summary.csv")

$work = @(Import-Csv "$root/work-stealing/work-stealing-raw.csv")

$graphs = @(Get-ChildItem "$root/graphs" -Filter "*.png")

$screenshots = @(Get-ChildItem docs/screenshots/phase-05 -Filter "mahnoor-*.png")

$failed = @($summary | Where-Object {
    $_.results_match -ne "true"
})

$confirmationFailed = @($confirmationSummary | Where-Object {
    $_.results_match -ne "true"
})

$fork = @($summary | Where-Object {
    $_.mode -eq "FORK_JOIN"
})

$missingTelemetry = @($fork | Where-Object {
    $_.mean_steals -eq "NA" -or
    $_.actual_leaf_tasks_mean -eq "NA"
})

if ($summary.Count -ne 320) {
    throw "Incorrect tuning summary count"
}

if ($raw.Count -ne 1600) {
    throw "Incorrect measured execution count"
}

if ($fork.Count -ne 80) {
    throw "Incorrect ForkJoin configuration count"
}

if ($best.Count -ne 16) {
    throw "Incorrect threshold recommendation count"
}

if ($confirmation.Count -ne 16) {
    throw "Incorrect confirmation group count"
}

if ($work.Count -ne 120) {
    throw "Incorrect work-stealing measurement count"
}

if ($graphs.Count -ne 60) {
    throw "Incorrect performance graph count"
}

if ($screenshots.Count -lt 14) {
    throw "Required execution screenshots missing"
}

if ($failed.Count -ne 0 -or $confirmationFailed.Count -ne 0) {
    throw "Security result inconsistency"
}

if ($missingTelemetry.Count -ne 0) {
    throw "Actual ForkJoin telemetry missing"
}

$doc = "docs/phase-05-optimization.md"

if (-not (Test-Path $doc)) {
    throw "Phase 5 documentation missing"
}

$content = Get-Content $doc -Raw

if ($content -notmatch "PHASE5-ACTUAL-START") {
    throw "Actual documentation results missing"
}

if ($content -notmatch "PHASE5-SCREENSHOTS-START") {
    throw "Screenshot documentation missing"
}

$imageReferences = @(Select-String -Path $doc -Pattern "^!\[.*\]\(screenshots/phase-05/mahnoor-")

if ($imageReferences.Count -lt 14) {
    throw "Screenshot references missing"
}

$tests = Get-Content "$root/test-results.txt" -Raw

if ($tests -notmatch "BUILD SUCCESS") {
    throw "Successful test evidence missing"
}

Write-Host "`n===== PHASE 5 FINAL VALIDATION ====="

Write-Host "Tuning configurations: $($fork.Count)"

Write-Host "Summary rows: $($summary.Count)"

Write-Host "Measured executions: $($raw.Count)"

Write-Host "Threshold recommendations: $($best.Count)"

Write-Host "Confirmation groups: $($confirmation.Count)"

Write-Host "Work-stealing measurements: $($work.Count)"

Write-Host "Performance graphs: $($graphs.Count)"

Write-Host "Execution screenshots: $($screenshots.Count)"

Write-Host "Tuning mismatches: $($failed.Count)"

Write-Host "Confirmation mismatches: $($confirmationFailed.Count)"

Write-Host "Missing telemetry: $($missingTelemetry.Count)"

Write-Host "ALL DELIVERABLE CHECKS PASSED" -ForegroundColor Green