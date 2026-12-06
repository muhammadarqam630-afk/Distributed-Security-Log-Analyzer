$ErrorActionPreference = "Stop"

$sizes = @(1000, 10000, 100000, 1000000)

foreach ($size in $sizes) {

    $dataset = "datasets/generated/auth_$size.csv"

    if (-not (Test-Path $dataset)) {
        throw "Dataset missing: $dataset"
    }

    $output = "results/phase-05/tuning/$size"

    Write-Host "`n======================================"
    Write-Host "PHASE 5 BENCHMARK: $size RECORDS"
    Write-Host "======================================"

    java -Xms512m -Xmx2g -cp java/target/classes com.dsla.app.Main forkjoin-benchmark $output 2 5 "1,2,4,8" "64,256,1024,4096,16384" 128 $dataset

    if ($LASTEXITCODE -ne 0) {
        throw "Benchmark failed for $size records"
    }

    Write-Host "COMPLETED: $size records"
}

Write-Host "`nALL TUNING EXPERIMENTS COMPLETED"