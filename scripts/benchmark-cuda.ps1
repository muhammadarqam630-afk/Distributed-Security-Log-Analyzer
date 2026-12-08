param([ValidateSet('quick','full')][string]$Profile='quick')
$ErrorActionPreference='Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$run=(Get-Date -Format 'yyyyMMdd-HHmmss')+'-'+[guid]::NewGuid().ToString('N').Substring(0,8)
$out="results/phase-10/arqam/$run"
& java -Xmx6g -cp java/target/classes com.dsla.cuda.CudaBenchmark native/cuda/build/dsla_cuda.exe $out $Profile
if ($LASTEXITCODE -ne 0 -or !(Test-Path "$out/PASS.txt")) {throw 'CUDA benchmark incomplete'}
$raw=@(Import-Csv "$out/raw.csv");$summary=@(Import-Csv "$out/median.csv")
$expected=if($Profile -eq 'quick'){18}else{60}
if($summary.Count -ne $expected -or $raw.Count -ne 5*$expected -or @($raw | Where-Object {$_.equivalent -ne 'true'}).Count){throw 'Benchmark coverage mismatch'}
@('# Phase 10 - measured CUDA benchmark',"Source commit: $((& git rev-parse HEAD).Trim())","Executable SHA256: $((Get-FileHash native/cuda/build/dsla_cuda.exe).Hash)","Profile: $Profile","Configurations: $expected","Measured runs: $($raw.Count)",'Two warm-ups and five measured CPU/GPU pairs per configuration. Each GPU invocation starts a fresh native process.','**Validation status: PASS**') | Set-Content "$out/validation.md" -Encoding UTF8
Write-Host "CUDA BENCHMARK PASS: $out" -ForegroundColor Green
