34param(
    [Parameter(Mandatory=$true)]
    [ValidateSet('Healthy','Offline','Rejected','Exhausted','Finalize')]
    [string]$Scenario,
    [Parameter(Mandatory=$true)]
    [ValidatePattern('^[A-Za-z0-9_-]{1,60}$')]
    [string]$RunId
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$registry = 'arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003'
$ports = @(5001,5002,5003)
$sample = 'datasets/sample/auth_sample.csv'
$cross = 'datasets/testing/phase6_cross_worker.csv'
$empty = 'datasets/testing/phase6_empty.csv'
$legacy = @('brute_force','distributed_attack','invalid_records','normal_logins','password_spraying','threshold_boundary')
$datasets = @($sample,$cross,$empty) + @($legacy | ForEach-Object { "datasets/testing/$_.csv" })
$evidence = "results/phase-06/arqam/integration/$RunId"
$reportPath = 'docs/phase-6-arqam-integration-validation.md'
$encoding = New-Object System.Text.UTF8Encoding($false)
$testTargets = [ordered]@{
    DistributedResultAggregatorTest = 18
    DistributedConfigurationTest = 6
    DistributedAnalyzerTest = 9
    DistributedAnalyzerNetworkTest = 6
    CoordinatorMainTest = 9
}
function Write-Utf8([string]$relative, [string]$content) {
    $absolute = Join-Path $root $relative
    [IO.File]::WriteAllText($absolute, $content, $encoding)
}
function Require([bool]$condition, [string]$message) {
    if (-not $condition) { throw $message }
}
function Get-Metric([string[]]$lines, [string]$name) {
    $pattern = '^' + [regex]::Escape($name) + ':\s*(.+)$'
    $found = @($lines | Where-Object { $_ -cmatch $pattern })
    if ($found.Count -ne 1) { throw "Expected one metric: $name; found $($found.Count)" }
    return ([regex]::Match($found[0], $pattern)).Groups[1].Value.Trim()
}
function Hash-Text([string]$text) {
    $sha = [Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($text))).Replace('-','') }
    finally { $sha.Dispose() }
}
function Get-Listeners {
    return @(Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue |
        Where-Object { $_.LocalPort -in $ports } | Sort-Object LocalPort)
}
function Verify-Listeners([int[]]$expectedPorts) {
    $listeners = @(Get-Listeners)
    Require ($listeners.Count -eq $expectedPorts.Count) "Wrong listener count for $Scenario"
    if ($expectedPorts.Count -eq 0) { return }
    Require ((@($listeners.LocalPort | Sort-Object) -join ',') -eq ($expectedPorts -join ',')) "Unexpected listening ports"
    Require (@($listeners.OwningProcess | Sort-Object -Unique).Count -eq $listeners.Count) 'Expected distinct worker process IDs'
    foreach ($listener in $listeners) {
        Require ($listener.LocalAddress -eq '127.0.0.1') 'Workers must bind explicit IPv4 loopback for this experiment'
        $process = Get-Process -Id $listener.OwningProcess
        Require ($process.ProcessName -in @('java','javaw')) "Non-Java process occupies $($listener.LocalPort)"
    }
    return $listeners
}
function Invoke-Coordinator([string[]]$arguments) {
    # Arguments are fixed relative fixture/report paths, numeric values and a literal registry.
    # Reject whitespace and quotes rather than trying to build ambiguous native command strings.
    foreach ($arg in $arguments) {
        if ($arg -match '[\s"]') { throw "Unsafe native argument in validation fixture: $arg" }
    }
    $info = New-Object System.Diagnostics.ProcessStartInfo
    $info.FileName = (Get-Command java.exe -ErrorAction Stop).Source
    $info.Arguments = (@('-cp','java/target/classes','com.dsla.distributed.cli.CoordinatorMain') + $arguments) -join ' '
    $info.WorkingDirectory = $root
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $info
    try {
        Require ($process.Start()) 'Failed to start coordinator'
        $stdout = $process.StandardOutput.ReadToEndAsync()
        $stderr = $process.StandardError.ReadToEndAsync()
        if (-not $process.WaitForExit(120000)) {
            $process.Kill()
            $process.WaitForExit()
            throw 'Coordinator validation process exceeded 120 seconds'
        }
        $process.WaitForExit()
        return [pscustomobject]@{ ExitCode = $process.ExitCode; Stdout = $stdout.GetAwaiter().GetResult(); Stderr = $stderr.GetAwaiter().GetResult() }
    } finally { $process.Dispose() }
}

# Verify the committed sources and full clean package results before collecting evidence.
$commit = (git rev-parse HEAD).Trim()
Require ($LASTEXITCODE -eq 0 -and $commit.Length -eq 40) 'Unable to read source commit'
$branch = (git branch --show-current).Trim()
Require ($branch -eq 'arqam/phase-6-distributed') 'Wrong contributor branch'
git diff --quiet -- java/src scripts datasets/testing
Require ($LASTEXITCODE -eq 0) 'Commit source and validation changes before running'
git diff --cached --quiet -- java/src scripts datasets/testing
Require ($LASTEXITCODE -eq 0) 'Commit staged source and validation changes before running'
$untracked = @(git ls-files --others --exclude-standard -- java/src scripts datasets/testing)
Require ($untracked.Count -eq 0) 'Untracked source, test, script or fixture files must be committed first'
Require (Test-Path 'java/target/classes/com/dsla/distributed/cli/CoordinatorMain.class') 'Run clean package before starting workers'
$xmlFiles = @(Get-ChildItem 'java/target/surefire-reports' -Filter 'TEST-*.xml' | Sort-Object Name)
Require ($xmlFiles.Count -gt 0) 'Maven XML reports missing'
$rows = foreach ($file in $xmlFiles) {
    [xml]$xml = Get-Content $file.FullName -Raw
    [pscustomobject]@{ Class = [string]$xml.testsuite.name; Tests = [int]$xml.testsuite.tests;
        Failures = [int]$xml.testsuite.failures; Errors = [int]$xml.testsuite.errors;
        Skipped = [int]$xml.testsuite.skipped; Time = [string]$xml.testsuite.time }
}
$total = ($rows | Measure-Object Tests -Sum).Sum
$phase6 = @($rows | Where-Object { $_.Class -like 'com.dsla.distributed.*' })
$phase6Total = ($phase6 | Measure-Object Tests -Sum).Sum
Require ($total -eq 662 -and $phase6Total -eq 284) 'Expected 662 combined and 284 distributed tests; run full clean package'
Require ((($rows | Measure-Object Failures -Sum).Sum -eq 0) -and
    (($rows | Measure-Object Errors -Sum).Sum -eq 0) -and (($rows | Measure-Object Skipped -Sum).Sum -eq 0)) 'Automated tests contain failures/errors/skips'
$targetRows = foreach ($name in $testTargets.Keys) {
    $matchesForClass = @($rows | Where-Object { ($_.Class -split '\.')[-1] -ceq $name })
    Require ($matchesForClass.Count -eq 1 -and $matchesForClass[0].Tests -eq $testTargets[$name]) "Wrong test count for $name"
    $matchesForClass[0]
}
$manifest = New-Object 'System.Collections.Generic.List[string]'
$manifest.Add("Commit: $commit")
foreach ($dataset in $datasets) {
    Require (Test-Path $dataset) "Missing fixture: $dataset"
    $manifest.Add("$dataset SHA256: $((Get-FileHash $dataset -Algorithm SHA256).Hash)")
}
foreach ($file in $xmlFiles) {
    $manifest.Add("$($file.Name) SHA256: $((Get-FileHash $file.FullName -Algorithm SHA256).Hash)")
}
# Include built classes so recompilation between scenarios cannot silently change the run.
$classesRoot = (Resolve-Path 'java/target/classes').Path
foreach ($file in (Get-ChildItem $classesRoot -Recurse -Filter '*.class' | Sort-Object FullName)) {
    $relative = $file.FullName.Substring($classesRoot.Length)
    $manifest.Add("$relative SHA256: $((Get-FileHash $file.FullName -Algorithm SHA256).Hash)")
}
$fingerprint = Hash-Text ($manifest -join "`n")
$nl = "`r`n"

if ($Scenario -eq 'Finalize') {
    $null = Verify-Listeners -expectedPorts @()
    $doc = New-Object 'System.Collections.Generic.List[string]'
    $doc.Add('# Phase 6 - Full Distributed Integration Validation')
    $doc.Add('')
    $doc.Add('**Contributor:** Muhammad Arqam')
    $doc.Add("**Date:** $(Get-Date -Format o)")
    $doc.Add("**Run ID:** $RunId")
    $doc.Add("**Source commit:** $commit")
    $doc.Add("**Build and evidence fingerprint:** $fingerprint")
    $doc.Add('')
    $doc.Add('## Actual automated test summary')
    $doc.Add('')
    $doc.Add('| Test class | Tests | Failures | Errors | Skipped | Time (s) |')
    $doc.Add('|---|---:|---:|---:|---:|---:|')
    foreach ($row in $targetRows) { $doc.Add("| $($row.Class) | $($row.Tests) | $($row.Failures) | $($row.Errors) | $($row.Skipped) | $($row.Time) |") }
    $doc.Add('')
    $doc.Add('- New integration tests: 48')
    $doc.Add("- Total Phase 6 tests: $phase6Total")
    $doc.Add("- Combined tests: $total")
    $doc.Add('- Failures: 0; errors: 0; skipped: 0')
    $doc.Add('')
    $doc.Add('## Actual fixture hashes')
    foreach ($line in $manifest | Where-Object { $_ -like 'datasets/*' }) { $doc.Add("- $line") }
    $doc.Add('')
    foreach ($name in @('healthy','offline','rejected','exhausted')) {
        $path = "$evidence/$name.md"
        Require (Test-Path $path) "Missing scenario evidence: $path"
        $text = Get-Content $path -Raw -Encoding UTF8
        Require ($text.Contains("Run ID: $RunId") -and $text.Contains("Source commit: $commit") -and
            $text.Contains("Fingerprint: $fingerprint") -and $text.TrimEnd().EndsWith('**Scenario status: PASS**')) "Stale or failed scenario evidence: $name"
        $expectedCompleted = if ($name -eq 'healthy') { 13 } else { 1 }
        Require ($text.Contains("Completed configurations: $expectedCompleted")) "Wrong completed count for $name"
        $exportMatches = [regex]::Matches($text, '(?m)^Exported report: ([^\r\n]+)\r?\nExported report SHA256: ([A-Fa-f0-9]{64})\r?$')
        $expectedExports = if ($name -eq 'exhausted') { 0 } else { $expectedCompleted }
        Require ($exportMatches.Count -eq $expectedExports) "Wrong exported-report count for $name"
        foreach ($match in $exportMatches) {
            $exportPath = $match.Groups[1].Value
            Require ($exportPath.StartsWith("$evidence/") -and (Test-Path -LiteralPath $exportPath)) "Missing exported report: $exportPath"
            Require ((Get-FileHash -LiteralPath $exportPath -Algorithm SHA256).Hash -eq $match.Groups[2].Value) "Exported report changed: $exportPath"
        }
        $doc.Add("## Scenario: $name")
        $doc.Add('')
        $doc.Add($text.Trim())
        $doc.Add('')
    }
    $doc.Add('## Validation scope')
    $doc.Add('')
    $doc.Add('- 13 healthy CLI configurations (sample and cross-worker fixture in all modes, six legacy datasets, and an empty dataset).')
    $doc.Add('- One unavailable-worker recovery, one explicit remote rejection recovery, and one expected retry-exhaustion failure.')
    $doc.Add('- 15 successful complete analyses with full structured sequential comparison; one expected failure.')
    $doc.Add('- Independent worker JVMs on localhost only; real LAN validation and 100,000-record remote benchmarking remain pending.')
    $doc.Add('- Total analysis timing excludes CSV reading, optional sequential verification and report I/O. No performance speedup is asserted.')
    $doc.Add('- Remaining worker listeners: 0')
    $doc.Add('')
    $doc.Add('**Validation status: PASS**')
    Write-Utf8 $reportPath (($doc -join $nl) + $nl)
    Write-Host 'PHASE 6 DISTRIBUTED INTEGRATION VALIDATION SUCCESSFUL' -ForegroundColor Green
    Write-Host "New tests: 48; Phase 6 tests: $phase6Total; Combined tests: $total"
    Write-Host 'Successful complete analyses: 15; Expected failure experiments: 1'
    Write-Host 'Remaining worker listeners: 0'
    Write-Host "Actual report: $reportPath"
    exit 0
}

$expectedPorts = @()
switch ($Scenario) {
    'Healthy' { $expectedPorts = @(5001,5002,5003) }
    'Offline' { $expectedPorts = @(5002,5003) }
    'Rejected' { $expectedPorts = @(5001,5002,5003) }
    'Exhausted' { $expectedPorts = @() }
}
$listeners = @(Verify-Listeners -expectedPorts $expectedPorts)
New-Item -ItemType Directory -Force -Path $evidence | Out-Null
$name = $Scenario.ToLowerInvariant()
$scenarioPath = "$evidence/$name.md"
Require (-not (Test-Path $scenarioPath)) "Scenario evidence already exists; use a new RunId for a fresh complete run: $scenarioPath"
$lines = New-Object 'System.Collections.Generic.List[string]'
$lines.Add("### $Scenario independent-JVM experiment")
$lines.Add('')
$lines.Add("Date: $(Get-Date -Format o)")
$lines.Add("Run ID: $RunId")
$lines.Add("Source commit: $commit")
$lines.Add("Fingerprint: $fingerprint")
$lines.Add("Registry: $registry")
$lines.Add('')
$lines.Add('| Listening address | Port | PID |')
$lines.Add('|---|---:|---:|')
foreach ($listener in $listeners) { $lines.Add("| $($listener.LocalAddress) | $($listener.LocalPort) | $($listener.OwningProcess) |") }
if ($listeners.Count -eq 0) { $lines.Add('No listening workers on the selected ports.') }
$lines.Add('')
$cases = New-Object 'System.Collections.Generic.List[object]'
if ($Scenario -eq 'Healthy') {
    foreach ($mode in @('SEQUENTIAL','MULTITHREADED','FORK_JOIN')) {
        $cases.Add([pscustomobject]@{ Id="sample-$($mode.ToLowerInvariant())"; Dataset=$sample; Mode=$mode; Size=16; Threshold=5 })
        $cases.Add([pscustomobject]@{ Id="cross-$($mode.ToLowerInvariant())"; Dataset=$cross; Mode=$mode; Size=1; Threshold=5 })
    }
    foreach ($fixture in $legacy) {
        $cases.Add([pscustomobject]@{ Id=$fixture; Dataset="datasets/testing/$fixture.csv"; Mode='FORK_JOIN'; Size=2; Threshold=5 })
    }
    $cases.Add([pscustomobject]@{ Id='empty'; Dataset=$empty; Mode='FORK_JOIN'; Size=16; Threshold=5 })
} else {
    $cases.Add([pscustomobject]@{ Id='cross-fork_join'; Dataset=$cross; Mode='FORK_JOIN'; Size=1; Threshold=5 })
}
$completed = 0
try {
    foreach ($case in $cases) {
        $outputReport = "$evidence/$name-$($case.Id).txt"
        Require (-not (Test-Path $outputReport)) "Stale security report: $outputReport"
        $parallelism = if ($case.Mode -eq 'SEQUENTIAL') { 1 } else { 4 }
        $arguments = @('--dataset',$case.Dataset,'--workers',$registry,'--mode',$case.Mode,
            '--partition-size',"$($case.Size)",'--parallelism',"$parallelism",'--task-threshold','16',
            '--failure-threshold',"$($case.Threshold)",'--concurrency','3','--max-attempts','3',
            '--retry-delay-ms','50','--connect-timeout-ms','2000','--read-timeout-ms','15000',
            '--operation-timeout-ms','30000','--verify','--attempts','--report',$outputReport)
        Write-Host "Running $Scenario / $($case.Id)" -ForegroundColor Cyan
        $run = Invoke-Coordinator $arguments
        $out = @($run.Stdout -split '\r?\n')
        $lines.Add("#### $($case.Id)")
        $lines.Add('')
        $lines.Add("Exit code: $($run.ExitCode)")
        $lines.Add('```text')
        $lines.Add($run.Stdout.TrimEnd())
        $lines.Add('```')
        if (-not [string]::IsNullOrWhiteSpace($run.Stderr)) {
            $lines.Add('Standard error:')
            $lines.Add('```text')
            $lines.Add($run.Stderr.TrimEnd())
            $lines.Add('```')
        }
        if ($Scenario -eq 'Exhausted') {
            Require ($run.ExitCode -ne 0) 'Exhaustion must return a nonzero exit code'
            Require ($out -ccontains 'DISTRIBUTED ANALYSIS FAILED: retry budget exhausted') 'Expected exhaustion marker absent'
            Require ($out -cnotcontains 'DISTRIBUTED ANALYSIS COMPLETE') 'Unexpected successful schedule'
            Require (@($out | Where-Object { $_ -cmatch '^Task=.* Outcome=IO_ERROR ' }).Count -eq 3) 'Expected three failed attempts for exhausted task'
            Require (-not (Test-Path $outputReport)) 'Exhausted execution unexpectedly created a report'
            Write-Host 'Retry exhaustion verified: 3 attempts; nonzero exit; no successful report' -ForegroundColor Green
        } else {
            Require ($run.ExitCode -eq 0) "Coordinator failed: $($run.Stderr)"
            Require ($out -ccontains 'Structured security equivalence: true') 'Missing full structured comparison'
            Require ($out -ccontains 'DISTRIBUTED ANALYSIS COMPLETE') 'Missing completion marker'
            Require (Test-Path $outputReport) 'Security report not created'
            $tasks = [int](Get-Metric $out 'Generated tasks')
            $accepted = [int](Get-Metric $out 'Accepted responses')
            $unique = [int](Get-Metric $out 'Accepted unique task identifiers')
            $covered = [int](Get-Metric $out 'Records covered by worker results')
            $readerInvalid = [int](Get-Metric $out 'Reader invalid records')
            $totalLogs = [int](Get-Metric $out 'Total Logs')
            $success = [int](Get-Metric $out 'Successful Logins')
            $failed = [int](Get-Metric $out 'Failed Logins')
            $invalid = [int](Get-Metric $out 'Invalid Logs')
            $alerts = [int](Get-Metric $out 'Total Alerts')
            $retries = [int](Get-Metric $out 'Retry attempts')
            $failedAttempts = [int](Get-Metric $out 'Failed attempts')
            $reassignments = [int](Get-Metric $out 'Worker reassignments')
            $participating = [int](Get-Metric $out 'Participating workers')
            Require ($tasks -eq $accepted -and $tasks -eq $unique -and $tasks -eq [int][Math]::Ceiling($covered / $case.Size)) 'Task acceptance accounting mismatch'
            Require ($totalLogs -eq ($covered + $readerInvalid) -and $totalLogs -eq ($success + $failed + $invalid)) 'Record accounting mismatch'
            Require ([int](Get-Metric $out 'Ignored duplicate responses') -eq 0) 'Unexpected duplicate scheduler completions'
            if ($case.Dataset -eq $sample) {
                Require ($totalLogs -eq 112 -and $success -eq 77 -and $failed -eq 35 -and $invalid -eq 0 -and $alerts -eq 9) 'Unexpected sample dataset results'
            }
            if ($case.Dataset -eq $empty) {
                Require ($totalLogs -eq 0 -and $tasks -eq 0 -and $participating -eq 0 -and $alerts -eq 0) 'Empty dataset should not contact workers'
            }
            if ($case.Dataset -eq $cross) {
                Require ($covered -eq 18 -and $readerInvalid -eq 1 -and $totalLogs -eq 19 -and $success -eq 2 -and $failed -eq 15 -and $invalid -eq 2 -and $alerts -eq 5) 'Unexpected cross-worker fixture results'
                $saved = Get-Content $outputReport -Raw -Encoding UTF8
                foreach ($alert in @('BRUTE_FORCE_BURST','SUSPICIOUS_IP','TARGETED_ACCOUNT','burst-user','target-account','203.0.113.10')) {
                    Require ($saved.Contains($alert)) "Cross-worker report missing: $alert"
                }
                # The fixture groups the three attack patterns at task indices 0-4, 5-9, 10-14.
                # Verify the ACTUAL successful attempts for each group span more than one worker.
                $acceptedAssignments = @{}
                foreach ($line in $out) {
                    if ($line -cmatch '^Task=\S+ Index=(\d+) Attempt=\d+ Worker=(\S+) Outcome=SUCCESS ') {
                        $acceptedAssignments[[int]$Matches[1]] = $Matches[2]
                    }
                }
                Require ($acceptedAssignments.Count -eq 18) 'Cross-worker fixture successful assignment history incomplete'
                foreach ($start in @(0,5,10)) {
                    $groupWorkers = @($start..($start + 4) | ForEach-Object { $acceptedAssignments[$_] } | Sort-Object -Unique)
                    Require ($groupWorkers.Count -ge 2) "Attack group $start did not span multiple workers"
                    $lines.Add("Attack group starting at task $start successful workers: $($groupWorkers -join ', ')")
                }
            }
            if ($Scenario -eq 'Healthy') {
                Require ($failedAttempts -eq 0 -and $retries -eq 0 -and $reassignments -eq 0 -and $participating -eq [Math]::Min($tasks,3)) 'Healthy run unexpectedly retried or omitted a worker'
            } else {
                $failureKind = if ($Scenario -eq 'Offline') { 'IO_ERROR' } else { 'REMOTE_FAILURE' }
                Require ($retries -eq 6 -and $failedAttempts -eq 6 -and $reassignments -eq 6 -and $participating -eq 2) 'Expected six failed Worker A attempts followed by successful reassignment'
                Require (@($out | Where-Object { $_ -cmatch " Worker=arqam-worker-a Outcome=$failureKind " }).Count -eq 6) 'Expected Worker A failure category absent'
                Require ((Get-Metric $out 'Successful worker IDs') -eq '[arqam-worker-b, arqam-worker-c]') 'Unexpected successful worker identities'
            }
            Require ((Get-Item $outputReport).Length -gt 0) 'Empty exported security report'
            $lines.Add("Exported report: $outputReport")
            $lines.Add("Exported report SHA256: $((Get-FileHash $outputReport -Algorithm SHA256).Hash)")
            Write-Host "PASS: $($case.Id) | records=$totalLogs | alerts=$alerts | tasks=$tasks | retries=$retries | structured equivalence=true" -ForegroundColor Green
        }
        $lines.Add('')
        $completed++
    }
    $expectedCases = if ($Scenario -eq 'Healthy') { 13 } else { 1 }
    Require ($completed -eq $expectedCases) 'Wrong number of completed experiments'
    $lines.Add("Completed configurations: $completed")
    $lines.Add('**Scenario status: PASS**')
    Write-Utf8 $scenarioPath (($lines -join $nl) + $nl)
    Write-Host "SCENARIO PASSED: $Scenario ($completed configuration(s))" -ForegroundColor Green
    Write-Host "Actual evidence: $scenarioPath"
} catch {
    $lines.Add("Failure: $($_.Exception.Message)")
    $lines.Add('**Scenario status: FAIL**')
    Write-Utf8 "$evidence/$name-failed.md" (($lines -join $nl) + $nl)
    throw
}
