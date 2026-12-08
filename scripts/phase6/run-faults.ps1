param([Parameter(Mandatory=$true)][string]$Adapter,[Parameter(Mandatory=$true)][string]$WorkersFile,[ValidateSet('localhost','lan')][string]$Topology='localhost')
$ErrorActionPreference='Stop'
if(-not (Test-Path $WorkersFile -PathType Leaf)){throw "Missing workers file: $WorkersFile"}
$workers=@(Get-Content $WorkersFile | Where-Object { $_.Trim() -and !$_.Trim().StartsWith('#') })
if($workers.Count -lt 2){throw 'Recovery experiments need at least two distinct workers'}
Write-Host 'Use the real worker IDs/ports in this file:'
Get-Content $WorkersFile
foreach($fault in @('DISCONNECT','TIMEOUT','MALFORMED','DUPLICATE','ALL_UNAVAILABLE')){
    $out="results/phase-06/faults/$Topology/$fault"
    if(Test-Path $out){throw "Archive old evidence first: $out"}
    Write-Host "`n===== $fault =====" -ForegroundColor Cyan
    if($fault -in @('DISCONNECT','TIMEOUT','MALFORMED')){
        Write-Host 'Stop ONE configured production worker and replace it at the SAME bind IP and port with:'
        Write-Host "java -cp java/target/classes com.dsla.benchmark.phase6.FaultWorker <bind-ip> <port> $fault"
        Write-Host 'Leave at least one other production worker healthy. For LAN, perform this on the remote PC to exercise a real remote fault.'
    } elseif($fault -eq 'DUPLICATE'){
        Write-Host 'Stop the fault peer and restart ALL configured production workers. The coordinator will replay one real received response at the production ledger boundary; this is not a duplicate wire frame.'
    } else {
        Write-Host 'Stop ALL configured worker processes/peers on BOTH computers. This validates actual bounded retry exhaustion.'
    }
    $answer=Read-Host 'Type READY after completing the deployment for this scenario, or anything else to stop'
    if($answer -ne 'READY'){throw 'Fault experiment aborted by operator'}
    & java -cp java/target/classes com.dsla.benchmark.phase6.Phase6Cli distributed-fault $Adapter datasets/sample/auth_sample.csv $WorkersFile SEQUENTIAL 128 $fault $out
    if($LASTEXITCODE -ne 0){throw "Fault validation failed: $fault"}
    Get-Content "$out/validation.txt"
}
Write-Host 'All five fault validations completed. Restart healthy workers only if further experiments require them.'
