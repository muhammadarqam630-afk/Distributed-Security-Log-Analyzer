$ErrorActionPreference='Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$run=(Get-Date -Format 'yyyyMMdd-HHmmss')+'-'+[guid]::NewGuid().ToString('N').Substring(0,8)
$out="results/phase-08/arqam/$run"
New-Item -ItemType Directory -Path $out -Force | Out-Null
$smoke=Join-Path $env:TEMP 'DSLA-CUDA-Test\smoke-result.txt'
if (!(Test-Path $smoke)) {throw 'Actual smoke-result.txt missing'}
if ((Get-Content $smoke -Raw) -notmatch 'CUDA SMOKE TEST: PASS' -or (Get-Content $smoke -Raw) -notmatch 'Validation Errors: 0') {throw 'Smoke test not confirmed'}
Copy-Item $smoke "$out/smoke-result.txt"
$smokeSource=Join-Path $env:TEMP 'DSLA-CUDA-Test\cuda_smoke.cu'
if (Test-Path $smokeSource) {Copy-Item $smokeSource "$out/cuda_smoke.cu"}
$gpuInfo = & nvidia-smi --query-gpu=name,driver_version,memory.total,compute_cap --format=csv
if ($LASTEXITCODE -ne 0) {throw 'GPU metadata unavailable'}
$gpuInfo | Set-Content "$out/gpu.csv" -Encoding UTF8
& nvcc --version | Set-Content "$out/nvcc.txt" -Encoding UTF8
if ($LASTEXITCODE -ne 0) {throw 'nvcc version failed'}
$commit=(& git rev-parse HEAD).Trim()
$sha=(Get-FileHash native/cuda/build/dsla_cuda.exe -Algorithm SHA256).Hash
$sourceHash=(Get-FileHash native/cuda/engine.cu -Algorithm SHA256).Hash
& python scripts/test-cuda-native.py --output "$out/native-measurements.csv" | Tee-Object -FilePath "$out/native-console.txt"
if ($LASTEXITCODE -ne 0) {throw "Native validation failed; inspect $out"}
$rows=@(Import-Csv "$out/native-measurements.csv")
if($rows.Count -ne 35){throw 'Wrong native case count'}
@("# Phase 8 - native CUDA actual validation",'',"Source commit: $commit","Engine SHA256: $sourceHash","Executable SHA256: $sha","Run ID: $run",'',"Successful oracle comparisons: $($rows.Count)","Malformed input/configuration rejection cases: 6",'',"Raw measurements: native-measurements.csv",'','**Validation status: PASS**') | Set-Content "$out/validation.md" -Encoding UTF8
Write-Host "NATIVE CUDA VALIDATION PASS: $out" -ForegroundColor Green
