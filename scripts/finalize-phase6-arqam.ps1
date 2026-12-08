param([switch]$Apply)
$ErrorActionPreference = 'Stop'
Set-Location (git rev-parse --show-toplevel).Trim()
function Require($condition,[string]$message) { if (-not $condition) { throw $message } }
function Metric([string]$text,[string]$name) {
    $m = [regex]::Match($text, '(?m)^' + [regex]::Escape($name) + ':\s*([^\r\n]+)')
    Require $m.Success "Missing metric: $name"
    $m.Groups[1].Value.Trim()
}
function Read-Required([string]$path) { Require (Test-Path -LiteralPath $path -PathType Leaf) "Missing $path"; Get-Content -LiteralPath $path -Raw -Encoding UTF8 }
function Write-Utf8([string]$path,[string]$text) { [IO.File]::WriteAllText((Join-Path (Get-Location).Path $path),$text.TrimEnd()+"`r`n",(New-Object System.Text.UTF8Encoding($false))) }
function Upsert([string]$text,[string]$key,[string]$body) {
    $start = "<!-- BEGIN $key -->"; $end = "<!-- END $key -->"
    $block = "$start`r`n$body`r`n$end"
    $pattern = '(?s)' + [regex]::Escape($start) + '.*?' + [regex]::Escape($end)
    if ($text.Contains($start) -or $text.Contains($end)) {
        Require ([regex]::Matches($text,$pattern).Count -eq 1) "Invalid managed block: $key"
        return [regex]::Replace($text,$pattern,[System.Text.RegularExpressions.MatchEvaluator]{ param($m) $block })
    }
    return $text.TrimEnd()+"`r`n`r`n"+$block
}
Require ((git branch --show-current).Trim() -eq 'arqam/phase-6-distributed') 'Wrong branch'
$commit = (git rev-parse HEAD).Trim()
$lan = 'results/phase-06/arqam/lan'
$rows = @(Import-Csv "$lan/healthy-measurements.csv")
Require ($rows.Count -eq 9) 'Expected nine healthy LAN rows'
$lines = @('# Phase 6 - Physical LAN validation','',"**Evidence review commit:** $commit",'', 'The following results are reconstructed from the saved coordinator outputs. The review commit identifies the evidence checkout, not necessarily the original build commit.','', '| Dataset | Mode | Total records | Workers | Retries | Alerts | Structured equivalence | Output SHA-256 |','|---|---|---:|---:|---:|---:|---|---|')
$total = 0
foreach ($d in @('sample','cross-worker','large')) {
    $expected = @{sample=112;'cross-worker'=19;large=100000}[$d]
    foreach ($mode in @('SEQUENTIAL','MULTITHREADED','FORK_JOIN')) {
        $row = @($rows | Where-Object { $_.Dataset -eq $d -and $_.Mode -eq $mode })
        Require ($row.Count -eq 1) "Missing or duplicate CSV row: $d $mode"
        Require ($row[0].Records -eq "$expected" -and $row[0].Workers -eq '2' -and $row[0].Equivalent -eq 'True' -and $row[0].Retries -eq '0') "CSV mismatch: $d $mode"
        $name = "$d-$mode"; $path = "$lan/$name-output.txt"; $text = Read-Required $path
        $report = Read-Required "$lan/$name-report.txt"
        Require ($text -match 'Structured security equivalence: true' -and $text -match 'DISTRIBUTED ANALYSIS COMPLETE') "Unverified run: $name"
        Require ((Metric $text 'Total Logs') -eq "$expected" -and (Metric $report 'Total Logs') -eq "$expected") "Incorrect records: $name"
        Require ((Metric $text 'Participating workers') -eq '2' -and (Metric $text 'Failed attempts') -eq '0' -and (Metric $text 'Retry attempts') -eq '0') "Unexpected worker outcome: $name"
        $alerts = Metric $report 'Total Alerts'
        if ($d -eq 'cross-worker') { Require ($alerts -eq '5') "Unexpected cross-worker alerts: $name" }
        $hash = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
        $lines += "| $d | $mode | $expected | 2 | 0 | $alerts | True | $hash |"
        $total += $expected
    }
}
$recovery = Read-Required "$lan/lan-recovery-output.txt"
$recoveryReport = Read-Required "$lan/lan-recovery-report.txt"
Require ($recovery -match 'Structured security equivalence: true' -and $recovery -match 'DISTRIBUTED ANALYSIS COMPLETE') 'Recovery not verified'
Require ((Metric $recovery 'Participating workers') -eq '1' -and (Metric $recovery 'Total Logs') -eq '19' -and (Metric $recoveryReport 'Total Logs') -eq '19' -and (Metric $recoveryReport 'Total Alerts') -eq '5') 'Recovery accounting mismatch'
$retry = [int](Metric $recovery 'Retry attempts'); Require ($retry -gt 0) 'No retry observed'
$failed = Metric $recovery 'Failed attempts'
$lines += @('', '## Remote worker outage recovery','', "- Accepted final records: $(Metric $recovery 'Total Logs')", "- Security alerts: $(Metric $recoveryReport 'Total Alerts')", "- Participating workers: $(Metric $recovery 'Participating workers')", "- Retry attempts: $retry", "- Failed attempts: $failed", '- Structured security equivalence: true','',"Healthy executions: $($rows.Count); total records across healthy executions: $total.", '', '## Raw evidence','', '[LAN CSV and raw outputs](../results/phase-06/arqam/lan/)','')
$shots = @(Get-ChildItem 'docs/screenshots/phase-06/arqam' -Filter '*.png' -File)
foreach ($i in 1..52) { $prefix = '{0:D2}-' -f $i; Require (@($shots | Where-Object Name -like "$prefix*").Count -eq 1) "Expected exactly one screenshot starting $prefix" }
foreach ($i in 49..52) { $prefix = '{0:D2}-' -f $i; $shot = $shots | Where-Object Name -like "$prefix*"; $lines += @("![$($shot.BaseName)](screenshots/phase-06/arqam/$($shot.Name))",'') }
$lines += @('Physical topology and firewall cleanup are participant-reported and supported by screenshots; this script checks file presence and recorded outputs, not live network state.','', '**Validation status: PASS**')
$lanDoc = $lines -join "`r`n"
$docs = @('phase-6-arqam-coordinator-validation.md','phase-6-arqam-scheduler-validation.md','phase-6-arqam-integration-validation.md','phase-6-arqam-large-validation.md')
foreach ($doc in $docs) { $text = Read-Required "docs/$doc"; Require ($text -match '\*\*Validation status: PASS\*\*') "Report not marked PASS: $doc" }
$readme = Read-Required 'README.md'; $interface = Read-Required 'docs/phase-6-distributed-interface.md'
$summary = @'
# Phase 6 - Distributed Security Log Analyzer (Arqam)

## Objective and implementation

The Java implementation distributes authentication-log partitions across independent TCP worker JVMs. It supports sequential, multithreaded and Fork/Join processing inside workers, bounded coordinator concurrency, timeout handling, retry rotation, task reassignment and at-most-once result acceptance within one scheduling operation.

```mermaid
flowchart TD
    A[CSV and LogReader] --> B[TaskPartitioner]
    B --> C[DistributedScheduler]
    C --> D[Local worker JVM]
    C --> E[Remote worker JVM]
    D --> F[TaskResultLedger]
    E --> F
    F --> G[DistributedResultAggregator]
    A --> H[Global failed-event history]
    H --> G
    G --> I[AnalysisResult and security report]
```

Remote statistics are merged and global threat detection retains the original failed-login timestamps. Reader-invalid rows are counted once. Reference verification compares structured security fields, not execution time. The protocol is not TLS-protected or cryptographically authenticated; use synthetic data on authorized private networks only. Retries can repeat remote computation; only accepted results are deduplicated. Fixed rotation is not adaptive load balancing. Global detection introduces serial coordinator work.

## Validation evidence

- [Coordinator validation](phase-6-arqam-coordinator-validation.md)
- [Scheduler and fault recovery](phase-6-arqam-scheduler-validation.md)
- [Full structured security equivalence](phase-6-arqam-integration-validation.md)
- [100,000-record localhost experiments](phase-6-arqam-large-validation.md)
- [Physical LAN experiments and recovery](phase-6-arqam-lan-validation.md)
- [Shared Java interfaces and execution instructions](phase-6-distributed-interface.md)
- [Screenshot evidence](screenshots/phase-06/arqam/)

The linked reports contain actual measurements and execution evidence. Localhost timings are exploratory and should not be represented as controlled speedup benchmarks. MPI and CUDA are outside this TCP implementation stage. Mahnoor's optimization and benchmark integration remain separate contributions.
'@
$readmeBody = @'
## Phase 6 - Distributed execution (Arqam)

The production TCP coordinator supports bounded concurrent task scheduling, worker-local sequential/multithreaded/Fork/Join processing, retry and reassignment, duplicate-result prevention, global threat detection and optional structured sequential verification.

Build with `mvn -f java/pom.xml clean package`. In separate terminals from the repository root, start a local worker and run the coordinator:

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5001 arqam-worker-a
```

```powershell
java -cp java/target/classes com.dsla.distributed.cli.CoordinatorMain --dataset datasets/sample/auth_sample.csv --workers arqam-worker-a@127.0.0.1:5001 --mode FORK_JOIN --partition-size 16 --parallelism 4 --concurrency 1 --verify
```

Stop the worker with Ctrl+C. Use only synthetic datasets and authorized private networks. Protocol v1 has no TLS or cryptographic authentication.

See the [Phase 6 implementation and validation index](docs/phase-6-arqam-final.md), [physical LAN report](docs/phase-6-arqam-lan-validation.md), and [shared API contract](docs/phase-6-distributed-interface.md). This section describes Arqam's contribution, not completion of Mahnoor's independent benchmarking work or later MPI/CUDA stages.
'@
$interfaceBody = @'
## 36. Physical LAN validation and integration handoff

The existing configuration, scheduler, analyzer and coordinator APIs in Sections 19-35 remain unchanged. The Arqam implementation has recorded localhost large-dataset validation and two-computer LAN execution and recovery evidence. See [final implementation index](phase-6-arqam-final.md) and [LAN validation report](phase-6-arqam-lan-validation.md).

Mahnoor can use DistributedAnalyzer.execute(logs, readerInvalidRecords) and DistributedExecutionResult for controlled benchmarking. Compare equivalent timing boundaries, exclude optional reference verification from measured analyzer time, and retain the global detection cost. Fixed retry rotation and one exchange per endpoint are current scheduler constraints; adaptive allocation is not implied. Existing worker IDs must match the registry. Do not expose the unauthenticated protocol publicly.
'@
Require ($interface -match '(?m)^## 35\.') 'Expected existing interface section 35'
if ($interface -match '(?m)^## 36\.' -and -not $interface.Contains('<!-- BEGIN DSLA-ARQAM-LAN -->')) { throw 'Section 36 already exists outside managed block; review manually' }
$pattern = '(?ms)^## 2\.[^\r\n]*\r?\n.*?(?=^## 3\.)'
Require ([regex]::Matches($interface,$pattern).Count -eq 1) 'Cannot identify interface section 2'
$status = "## 2. Current implementation status`r`n`r`nArqam's TCP protocol, worker server, coordinator client, partitioner, scheduler, retry and result ledger, global aggregation, production analyzer and CLI are implemented. Saved validation covers localhost integration, large datasets and physical LAN execution and recovery. Existing public API sections are retained. Mahnoor's separate optimization and benchmarking integration remains subject to her own development and validation.`r`n`r`n"
$interface = [regex]::Replace($interface,$pattern,$status)
$readme = Upsert $readme 'DSLA-ARQAM-PHASE6' $readmeBody
$interface = Upsert $interface 'DSLA-ARQAM-LAN' $interfaceBody
if ($Apply) {
    Write-Utf8 'docs/phase-6-arqam-lan-validation.md' $lanDoc
    Write-Utf8 'docs/phase-6-arqam-final.md' $summary
    Write-Utf8 'README.md' $readme
    Write-Utf8 'docs/phase-6-distributed-interface.md' $interface
    Write-Host 'DOCUMENTATION GENERATED' -ForegroundColor Green
} else { Write-Host 'PREFLIGHT PASSED - no files changed. Use -Apply to generate documentation.' -ForegroundColor Green }
Write-Host "Healthy LAN runs: $($rows.Count); records: $total; recovery retries: $retry; screenshot files: $($shots.Count)"
