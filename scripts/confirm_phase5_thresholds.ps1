$ErrorActionPreference = "Stop"

$root = "results/phase-05"

$best = @(Import-Csv "$root/best-thresholds.csv")

if ($best.Count -ne 16) {
    throw "Expected 16 tuning recommendations"
}

$confirmation = @()
$summary = @()
$raw = @()

foreach ($selected in $best) {

    $size = [int]$selected.records

    $p = [int]$selected.parallelism

    $threshold = [int]$selected.threshold

    $dataset = "datasets/generated/auth_confirm_$size.csv"

    $output = "$root/confirmation/$size-$p"

    Write-Host "`nCONFIRMING: records=$size p=$p threshold=$threshold"

    java -Xms512m -Xmx2g -cp java/target/classes com.dsla.app.Main forkjoin-confirm $output 2 5 $p $threshold 128 $dataset

    if ($LASTEXITCODE -ne 0) {
        throw "Threshold confirmation failed"
    }

    $rows = @(Import-Csv "$output/phase5-summary.csv")

    $trials = @(Import-Csv "$output/phase5-raw.csv")

    $expectedThresholds = @(@($threshold,1024,8192) | Sort-Object -Unique)

    if ($rows.Count -ne ($expectedThresholds.Count * 4)) {
        throw "Confirmation summary row count mismatch"
    }

    if ($trials.Count -ne ($expectedThresholds.Count * 20)) {
        throw "Confirmation raw row count mismatch"
    }

    if (@($rows | Where-Object {$_.results_match -ne "true"}).Count -ne 0) {
        throw "Confirmation security mismatch"
    }

    $fork = @($rows | Where-Object {
        $_.mode -eq "FORK_JOIN"
    })

    $chosen = @($fork | Where-Object {
        [int]$_.threshold -eq $threshold
    })

    if ($chosen.Count -ne 1) {
        throw "Selected threshold missing from confirmation"
    }

    $winner = $fork | Sort-Object {
        [double]$_.median_ms
    } | Select-Object -First 1

    $ratio = [double]$chosen[0].median_ms / [double]$winner.median_ms

    $confirmation += [pscustomobject]@{
        records = $size
        parallelism = $p
        tuning_threshold = $threshold
        tuning_median_ms = $selected.median_ms
        confirmation_selected_ms = $chosen[0].median_ms
        confirmation_best_threshold = $winner.threshold
        confirmation_best_ms = $winner.median_ms
        selected_to_best_ratio = $ratio
        within_5_percent = ($ratio -le 1.05)
        results_match = $true
    }

    $summary += $rows
    $raw += $trials
}

$confirmation | Export-Csv "$root/threshold-confirmation.csv" -NoTypeInformation -Encoding UTF8

$summary | Export-Csv "$root/confirmation-summary.csv" -NoTypeInformation -Encoding UTF8

$raw | Export-Csv "$root/confirmation-raw.csv" -NoTypeInformation -Encoding UTF8

Write-Host "`nCONFIRMATION COMPLETED"

Write-Host "Confirmation groups: $($confirmation.Count)"
Write-Host "Summary rows: $($summary.Count)"
Write-Host "Raw measurements: $($raw.Count)"

$confirmation | Format-Table -AutoSize