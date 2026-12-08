param([Parameter(Mandatory=$true)][string]$Adapter,[Parameter(Mandatory=$true)][ValidateSet('localhost','lan')][string]$Topology,[Parameter(Mandatory=$true)][string]$WorkersFile,[int[]]$Sizes=@(1000,10000,100000),[int[]]$WorkerCounts=@(1,2),[int[]]$ThreadCounts=@(1,2,4),[int]$Warmups=2,[int]$Runs=5,[int]$Threshold=1024,[int]$LocalThreads=4)
$ErrorActionPreference='Stop'
$root="results/phase-06/$Topology"
if(Test-Path "$root/matrix.csv"){throw 'Matrix already exists. Archive prior results before a fresh run.'}
New-Item -ItemType Directory -Force $root | Out-Null
$base=@(Get-Content $WorkersFile | Where-Object { $_.Trim() -and !$_.StartsWith('#') })
$manifest=@()
function Invoke-Cli([string[]]$Arguments){ & java -Xms512m -Xmx2g -cp java/target/classes com.dsla.benchmark.phase6.Phase6Cli @Arguments; if($LASTEXITCODE -ne 0){throw "Java failed: $Arguments"} }
foreach($n in $WorkerCounts){
 if($n -lt 1 -or $n -gt $base.Count){throw 'Worker count exceeds configured endpoints'}
 foreach($mode in @('SEQUENTIAL','MULTITHREADED','FORK_JOIN')){
  $threadsToUse=if($mode -eq 'SEQUENTIAL'){@(1)}else{$ThreadCounts}
  foreach($threads in $threadsToUse){
   $label="w$n-$mode-t$threads"
   $config="$root/$label-workers.tsv"
   $base | Select-Object -First $n | ForEach-Object { $p=$_ -split "`t"; if($p.Count -ne 4){throw 'Bad worker TSV'}; "$($p[0])`t$($p[1])`t$($p[2])`t$threads" } | Set-Content -Encoding UTF8 $config
   $weights="$root/$label-capacity.tsv"
   Invoke-Cli @('distributed-calibrate',$Adapter,'datasets/generated/auth_calibration_10000.csv',$config,$mode,"$Threshold",$weights,"$Warmups","$Runs")
   foreach($size in $Sizes){foreach($strategy in @('EQUAL','WEIGHTED')){
    $dir="$root/$label/$size/$strategy"; if(Test-Path $dir){throw "Existing run directory: $dir"}
    $capacity=if($strategy -eq 'EQUAL'){'-'}else{$weights}
    Invoke-Cli @('distributed-benchmark',$Adapter,"datasets/generated/auth_$size.csv",$config,$mode,"$Threshold",$strategy,$capacity,"$LocalThreads","$Warmups","$Runs",$dir)
    $manifest += [pscustomobject]@{topology=$Topology;workers=$n;local_mode=$mode;local_threads=$threads;baseline_threads=$LocalThreads;threshold=$Threshold;records=$size;strategy=$strategy;warmups=$Warmups;runs=$Runs;directory=$dir}
    $manifest | Export-Csv "$root/matrix-progress.csv" -NoTypeInformation -Encoding UTF8
   }}
  }
 }
}
$manifest | Export-Csv "$root/matrix.csv" -NoTypeInformation -Encoding UTF8
Write-Host "Completed configurations: $($manifest.Count)"
