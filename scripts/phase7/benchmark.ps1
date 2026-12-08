param([int[]]$Sizes=@(1000,10000,100000),[int[]]$Ranks=@(1,2,4),[int]$Warmups=2,[int]$Runs=5,[string]$OutputRoot='results/phase-07/benchmark')
$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    & "$PSScriptRoot/build.ps1"
    foreach ($size in $Sizes) {
        $dataset="datasets/generated/mpi-$size-seed42.csv"
        if (!(Test-Path $dataset)) {
            & java -cp java/target/classes com.dsla.app.Main generate $dataset $size 42
            if ($LASTEXITCODE -ne 0 -or !(Test-Path $dataset)) { throw 'Dataset generation failed' }
        }
        foreach ($rank in $Ranks) {
            foreach ($strategy in @('equal','weighted')) {
                if ($strategy -eq 'weighted' -and $rank -eq 1) { continue }
                $weights=if ($strategy -eq 'equal') {'equal'} else { ((1..$rank | ForEach-Object { $_ }) -join ',') }
                $out="$OutputRoot/n$size-r$rank-$strategy"
                & python "$PSScriptRoot/launch.py" --dataset $dataset --output $out --ranks $rank --warmups $Warmups --runs $Runs --weights $weights
                if ($LASTEXITCODE -ne 0) { throw "MPI benchmark failed: $out" }
            }
        }
    }
    & python "$PSScriptRoot/summarize.py" $OutputRoot
    if ($LASTEXITCODE -ne 0) { throw 'Summary failed' }
} finally { Pop-Location }
