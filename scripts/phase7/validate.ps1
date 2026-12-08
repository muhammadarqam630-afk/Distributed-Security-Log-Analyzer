param([int]$Ranks=4,[string]$OutputRoot='results/phase-07/validation')
$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    & "$PSScriptRoot/build.ps1"
    & java -cp java/target/classes com.dsla.mpi.MpiCoreCheck datasets/testing
    if ($LASTEXITCODE -ne 0) { throw 'MPI core check failed' }
    foreach ($file in Get-ChildItem datasets/testing -Filter '*.csv') {
        & python "$PSScriptRoot/launch.py" --dataset $file.FullName --output "$OutputRoot/$($file.BaseName)" --ranks $Ranks --chunk 2 --warmups 0 --runs 1
        if ($LASTEXITCODE -ne 0) { throw "MPI validation failed: $($file.Name)" }
    }
    Write-Host 'MPI SECURITY VALIDATION PASS' -ForegroundColor Green
} finally { Pop-Location }
