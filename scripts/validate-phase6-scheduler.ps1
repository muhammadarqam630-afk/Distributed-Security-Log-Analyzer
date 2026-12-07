param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('Healthy','Offline','Rejected','Exhausted','Finalize')]
    [string]$Scenario
)
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$root = (Get-Location).Path
$encoding = New-Object System.Text.UTF8Encoding($false)
$dataset = 'datasets/sample/auth_sample.csv'
$registry = 'arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003'
$cp = 'java/target/classes;java/target/test-classes'
$evidence = 'results/phase-06/arqam/scheduler'
New-Item -ItemType Directory -Force $evidence | Out-Null
$head = (git rev-parse HEAD).Trim()
if ($LASTEXITCODE -ne 0) { throw 'Cannot determine source commit' }
$hash = (Get-FileHash $dataset -Algorithm SHA256).Hash
$sourceChanges = @(git status --porcelain -- java/src scripts/validate-phase6-scheduler.ps1)
if ($LASTEXITCODE -ne 0 -or $sourceChanges.Count -ne 0) {
    throw 'Commit all Java source and validation script changes before running scenarios'
}
function Write-Utf8([string]$relative, [string]$text) {
    [System.IO.File]::WriteAllText((Join-Path $root $relative), $text, $encoding)
}
function Metric([string[]]$lines, [string]$name) {
    $pattern = '^' + [regex]::Escape($name) + ':\s*(.+)$'
    foreach ($line in $lines) { if ($line -match $pattern) { return $Matches[1].Trim() } }
    throw "Missing metric: $name"
}
function Require([bool]$condition, [string]$message) {
    if (-not $condition) { throw $message }
}
function Read-Tests {
    $rows = @(Get-ChildItem java/target/surefire-reports -Filter 'TEST-*.xml' | ForEach-Object {
        [xml]$x = Get-Content $_.FullName -Raw
        [pscustomobject]@{ Class=[string]$x.testsuite.name; Tests=[int]$x.testsuite.tests;
            Failures=[int]$x.testsuite.failures; Errors=[int]$x.testsuite.errors;
            Skipped=[int]$x.testsuite.skipped; Time=[string]$x.testsuite.time }
    })
    $names = @{ RetryPolicyTest=4; DistributedSchedulerTest=17; TaskResultLedgerTest=12; DistributedSchedulerNetworkTest=5 }
    foreach ($name in $names.Keys) {
        $found = @($rows | Where-Object { $_.Class -eq "com.dsla.distributed.scheduler.$name" })
        Require ($found.Count -eq 1 -and $found[0].Tests -eq $names[$name]) "Unexpected test count: $name"
    }
    $total = ($rows | Measure-Object Tests -Sum).Sum
    $phase6 = ($rows | Where-Object { $_.Class -like 'com.dsla.distributed.*' } | Measure-Object Tests -Sum).Sum
    Require ($total -eq 614 -and $phase6 -eq 236) 'Expected 614 combined and 236 distributed tests. Run clean package before workers start.'
    foreach ($key in @('Failures','Errors','Skipped')) {
        Require (($rows | Measure-Object $key -Sum).Sum -eq 0) "Nonzero $key"
    }
    return $rows
}
# A rerun must not leave a stale PASS report available after failure.
$finalReport = 'docs/phase-6-arqam-scheduler-validation.md'
if (Test-Path $finalReport) { Remove-Item -LiteralPath $finalReport }
if ($Scenario -ne 'Finalize') {
    $previousEvidence = "$evidence/$($Scenario.ToLowerInvariant()).md"
    if (Test-Path $previousEvidence) { Remove-Item -LiteralPath $previousEvidence }
}
$rows = @(Read-Tests)
$listeners = @(Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue |
    Where-Object { $_.LocalPort -in @(5001,5002,5003) } | Sort-Object LocalPort)
if ($Scenario -eq 'Finalize') {
    Require ($listeners.Count -eq 0) 'Stop all workers before finalization'
    $report = [System.Collections.Generic.List[string]]::new()
    $report.Add('# Phase 6 - Actual scheduler validation results')
    $report.Add('')
    $report.Add('**Contributor:** Muhammad Arqam')
    $report.Add("**Source commit:** $head")
    $report.Add("**Dataset SHA-256:** $hash")
    $report.Add("**Finalized:** $(Get-Date -Format o)")
    $report.Add('')
    $report.Add('## Actual automated tests')
    $report.Add('')
    $report.Add('| Class | Tests | Failures | Errors | Skipped | Time (s) |')
    $report.Add('|---|---:|---:|---:|---:|---:|')
    foreach ($row in $rows | Where-Object { $_.Class -like 'com.dsla.distributed.scheduler.*' }) {
        $report.Add("| $($row.Class) | $($row.Tests) | $($row.Failures) | $($row.Errors) | $($row.Skipped) | $($row.Time) |")
    }
    $report.Add('')
    $report.Add('- New scheduler tests: 38')
    $report.Add('- Total Phase 6 tests: 236')
    $report.Add('- Combined regression tests: 614')
    $report.Add('- Failures, errors and skipped: 0 each')
    $report.Add('')
    $report.Add('## Actual independent-process experiments')
    foreach ($name in @('Healthy','Offline','Rejected','Exhausted')) {
        $file = "$evidence/$($name.ToLowerInvariant()).md"
        Require (Test-Path $file) "Missing evidence: $file"
        $content = Get-Content $file -Raw -Encoding UTF8
        Require ($content.Contains("**Source commit:** $head") -and $content.Contains("**Dataset SHA-256:** $hash") -and
            $content.Contains('**Scenario status: PASS**')) "Stale or unsuccessful evidence: $file"
        $report.Add('')
        $report.Add($content.TrimEnd())
    }
    $report.Add('')
    $report.Add('## Scope and limitations')
    $report.Add('- Six probe executions: three healthy modes, one offline worker, one processing rejection and all workers unavailable.')
    $report.Add('- Exhaustion is an expected failure, not successful analysis. No partial schedule is returned.')
    $report.Add('- Duplicate acceptance races are covered by the ledger tests, not artificially injected into the independent-worker probe.')
    $report.Add('- Offline scenario stops a worker before dispatch. Connection loss after task receipt is covered by a real-socket automated test.')
    $report.Add('- Complete partial statistical equivalence is tested; global security-alert equivalence remains pending.')
    $report.Add('- Remaining worker listeners: 0 (observed during finalization).')
    $report.Add('')
    $report.Add('**Validation status: PASS**')
    Write-Utf8 'docs/phase-6-arqam-scheduler-validation.md' ($report -join "`r`n")
    Write-Host 'PHASE 6 SCHEDULER VALIDATION SUCCESSFUL' -ForegroundColor Green
    Write-Host 'New tests: 38; Phase 6 tests: 236; Combined tests: 614'
    Write-Host 'Practical scenarios: 4; Probe executions: 6'
    Write-Host 'Remaining worker listeners: 0'
    Write-Host 'Actual report: docs/phase-6-arqam-scheduler-validation.md'
    exit 0
}
$expectedPorts = switch ($Scenario) {
    'Healthy' { @(5001,5002,5003) }
    'Offline' { @(5002,5003) }
    'Rejected' { @(5001,5002,5003) }
    'Exhausted' { @() }
}
$expectedPorts = @($expectedPorts)
Require ($listeners.Count -eq $expectedPorts.Count) 'Unexpected number of listeners on selected ports'
$unique = @($listeners | ForEach-Object { $_.OwningProcess } | Sort-Object -Unique)
Require ($unique.Count -eq $expectedPorts.Count) 'Expected separate Java worker processes'
foreach ($listener in $listeners) {
    Require ($listener.LocalAddress -eq '127.0.0.1' -and $listener.LocalPort -in $expectedPorts) 'Unexpected listener address or port'
    $process = Get-Process -Id $listener.OwningProcess
    Require ($process.ProcessName -in @('java','javaw')) 'Unexpected listener process'
}
foreach ($port in $expectedPorts) {
    Require (@($listeners | Where-Object { $_.LocalPort -eq $port }).Count -eq 1) "Missing port $port"
}
$report = [System.Collections.Generic.List[string]]::new()
$report.Add("### Scenario: $Scenario")
$report.Add('')
$report.Add("**Source commit:** $head")
$report.Add("**Dataset SHA-256:** $hash")
$report.Add("**Executed:** $(Get-Date -Format o)")
$report.Add('')
$report.Add('| Address | Port | PID | Process |')
$report.Add('|---|---:|---:|---|')
foreach ($listener in $listeners) {
    $process = Get-Process -Id $listener.OwningProcess
    $report.Add("| $($listener.LocalAddress) | $($listener.LocalPort) | $($process.Id) | $($process.ProcessName) |")
}
if ($listeners.Count -eq 0) { $report.Add('No worker listeners observed.') }
$report.Add('')
$modes = if ($Scenario -eq 'Healthy') { @('SEQUENTIAL','MULTITHREADED','FORK_JOIN') } else { @('FORK_JOIN') }
$file = "$evidence/$($Scenario.ToLowerInvariant()).md"
try {
    foreach ($mode in $modes) {
        $report.Add("#### $mode")
        $report.Add('')
        $previous = $ErrorActionPreference
        try {
            $ErrorActionPreference = 'Continue'
            $lines = @(& java -cp $cp com.dsla.distributed.scheduler.SchedulerProbe $dataset $registry $mode 16 $Scenario 2>&1 |
                ForEach-Object { $_.ToString() })
            $exitCode = $LASTEXITCODE
        } finally { $ErrorActionPreference = $previous }
        $report.Add('```text')
        foreach ($line in $lines) { $report.Add($line); Write-Host $line }
        $report.Add('```')
        $report.Add('')
        Require ($exitCode -eq 0) "Probe failed: $Scenario / $mode"
        if ($Scenario -eq 'Exhausted') {
            Require ($lines -contains 'SCHEDULER EXHAUSTION PROBE PASSED') 'Exhaustion not verified'
            Require ((Metric $lines 'Exhausted attempts') -eq '3') 'Retry budget not verified'
            Require ((Metric $lines 'Successful schedule returned') -eq 'false') 'Unexpected successful schedule'
        } else {
            foreach ($marker in @('SCHEDULER PROBE PASSED','Complete task coverage: true',
                'All partition statistics match: true','Combined statistics match sequential: true')) {
                Require ($lines -contains $marker) "Missing marker: $marker"
            }
            Require ((Metric $lines 'Combined records') -eq '112' -and (Metric $lines 'Successful logins') -eq '77' -and
                (Metric $lines 'Failed logins') -eq '35' -and (Metric $lines 'Total invalid records') -eq '0') 'Unexpected sample dataset counts'
            Require ((Metric $lines 'Accepted unique responses') -eq '7' -and (Metric $lines 'Duplicate accepted results') -eq '0') 'Result acceptance failed'
            $peak = [int](Metric $lines 'Peak concurrent exchanges')
            Require ($peak -ge 1 -and $peak -le 3) 'Concurrency exceeded configured limit'
            if ($Scenario -eq 'Healthy') {
                Require ((Metric $lines 'Failed attempts') -eq '0' -and (Metric $lines 'Retry attempts') -eq '0' -and
                    (Metric $lines 'Participating workers') -eq '3') 'Unexpected healthy scenario behavior'
            } else {
                Require ((Metric $lines 'Participating workers') -eq '2' -and
                    (Metric $lines 'Failed attempts') -eq '3' -and (Metric $lines 'Retry attempts') -eq '3' -and
                    (Metric $lines 'Worker reassignments') -eq '3') 'Expected three recovered tasks and two successful workers'
            }
        }
    }
    $report.Add('**Scenario status: PASS**')
    Write-Utf8 $file ($report -join "`r`n")
    Write-Host "SCENARIO PASSED: $Scenario" -ForegroundColor Green
    Write-Host "Actual evidence: $file"
} catch {
    $report.Add("**Scenario status: FAIL** $($_.Exception.Message)")
    Write-Utf8 "$evidence/$($Scenario.ToLowerInvariant())-failed.md" ($report -join "`r`n")
    throw
}
