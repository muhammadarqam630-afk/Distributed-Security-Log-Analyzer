param([string]$NativeRun='', [string]$JavaRun='', [string]$BenchmarkRun='')
$ErrorActionPreference='Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
function Resolve-PassedRun([string]$base,[string]$requested) {
    if ($requested) {$item=Get-Item -LiteralPath $requested} else {
        $item=Get-ChildItem $base -Directory | Sort-Object LastWriteTime -Descending | Where-Object {
            $f=Join-Path $_.FullName 'validation.md'; (Test-Path $f) -and ((Get-Content $f -Raw) -match '\*\*Validation status: PASS\*\*')
        } | Select-Object -First 1
    }
    if (!$item -or !$item.PSIsContainer) {throw "No passed run in $base"}
    $root=(Resolve-Path $base).Path.TrimEnd('\')+'\'
    if (!$item.FullName.StartsWith($root,[StringComparison]::OrdinalIgnoreCase)) {throw "Run outside expected evidence root: $base"}
    $report=Join-Path $item.FullName 'validation.md'
    if (!(Test-Path $report) -or (Get-Content $report -Raw) -notmatch '\*\*Validation status: PASS\*\*'){throw "Unverified evidence: $report"}
    return $item
}
$n=Resolve-PassedRun 'results/phase-08/arqam' $NativeRun
$j=Resolve-PassedRun 'results/phase-09/arqam' $JavaRun
$b=Resolve-PassedRun 'results/phase-10/arqam' $BenchmarkRun
$native=@(Import-Csv (Join-Path $n.FullName 'native-measurements.csv'))
$raw=@(Import-Csv (Join-Path $b.FullName 'raw.csv'))
$summary=@(Import-Csv (Join-Path $b.FullName 'median.csv'))
if ($native.Count -ne 35 -or $summary.Count -notin @(18,60) -or $raw.Count -ne 5*$summary.Count -or @($raw|Where-Object {$_.equivalent -ne 'true'}).Count) {throw 'Validation evidence inconsistent'}
$inv=[Globalization.CultureInfo]::InvariantCulture
$best=$summary | Sort-Object {[double]::Parse($_.speedup,$inv)} -Descending | Select-Object -First 1
$lines=@('# Arqam CUDA technical results','', '## Implementation','', '- [Native architecture and CUDA concepts](phase-08-arqam-cuda.md)','- [Java integration and protocol](phase-09-cuda-interface.md)','- [Benchmark method and limitations](phase-10-cuda-benchmark.md)','- [MPI handoff](phase-07-arqam-mpi-handoff.md)','','## Actual evidence','',"- [Native GPU validation](../results/phase-08/arqam/$($n.Name)/validation.md)","- [Java CUDA equivalence](../results/phase-09/arqam/$($j.Name)/validation.md)","- [CPU/GPU benchmark](../results/phase-10/arqam/$($b.Name)/validation.md)","- [Raw CSV](../results/phase-10/arqam/$($b.Name)/raw.csv)","- [Median CSV](../results/phase-10/arqam/$($b.Name)/median.csv)",'',"Native oracle comparisons: $($native.Count)","Measured CPU/GPU pairs: $($raw.Count)","Benchmark configurations: $($summary.Count)","Highest observed end-to-end speedup: $($best.speedup) for $($best.records) records, block $($best.block), requested grid $($best.requested_grid). A value below 1 means the CPU was faster.",'','## Actual median results','','| Records | Block | Grid | CPU ms | CUDA end-to-end ms | Speedup | Records/sec |','|---:|---:|---:|---:|---:|---:|---:|')
foreach ($r in $summary){$lines+="| $($r.records) | $($r.block) | $($r.requested_grid) | $($r.cpu_median_ms) | $($r.gpu_median_ms) | $($r.speedup) | $($r.gpu_records_per_second) |"}
$lines+=@('','## Execution screenshots','')
$shots=@('phase-08/arqam/01-cuda-smoke-test.png','phase-08/arqam/02-cuda-native-validation.png','phase-09/arqam/01-cuda-java-validation.png','phase-10/arqam/01-cuda-benchmark.png')
foreach($s in $shots){if(!(Test-Path "docs/screenshots/$s")){throw "Missing actual screenshot: $s"};$lines+="![$([IO.Path]::GetFileNameWithoutExtension($s))](screenshots/$s)";$lines+=''}
$lines+=@('## Limitations','','GPU preprocessing and global threat detection retain CPU work. Each native invocation starts a new process; CUDA is not guaranteed to outperform the CPU. The supported device is selected explicitly as GPU 0. MPJ Express validation and shared Main/README integration are separate team gates.','')
$file='docs/phase-11-arqam-cuda-results.md'
$enc=New-Object System.Text.UTF8Encoding($false)
[IO.File]::WriteAllLines((Join-Path (Get-Location).Path $file),[string[]]$lines,$enc)
Write-Host "ACTUAL CUDA DOCUMENTATION GENERATED: $file"
