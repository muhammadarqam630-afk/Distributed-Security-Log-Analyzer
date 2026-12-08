param([string]$MpjHome = $env:MPJ_HOME)
$ErrorActionPreference = 'Stop'
if (-not $MpjHome) { $MpjHome = 'C:\mpj' }
$env:MPJ_HOME = $MpjHome
$jar = Join-Path $MpjHome 'lib\mpj.jar'
$launcher = Join-Path $MpjHome 'bin\mpjrun.bat'
foreach ($p in @($jar,$launcher)) { if (!(Test-Path $p)) { throw "Missing: $p" } }
Get-Command java,javac | Select-Object Name,Source
cmd.exe /c 'java -version 2>&1'
if ($LASTEXITCODE -ne 0) { throw 'Java failed' }
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    New-Item -ItemType Directory -Force java/target/mpi-smoke,results/phase-07/preflight | Out-Null
    & javac -encoding UTF-8 -cp $jar -d java/target/mpi-smoke scripts/phase7/DslaMpiSmoke.java
    if ($LASTEXITCODE -ne 0) { throw 'MPI smoke compilation failed' }
    # cmd combines stderr with stdout without PowerShell 5.1 NativeCommandError.
    $cmd = '""' + $launcher + '" -np 4 -dev multicore -cp java/target/mpi-smoke DslaMpiSmoke 2>&1"'
    $output = @(& cmd.exe /d /s /c $cmd)
    $exitCode = $LASTEXITCODE
    $output | Tee-Object -FilePath results/phase-07/preflight/mpi-smoke.txt
    if ($exitCode -ne 0) { throw "MPI launcher exit code: $exitCode" }
    foreach ($rank in 0..3) {
        if (@($output | Where-Object { $_ -match "^DSLA_RANK_PASS rank=$rank size=4\s*$" }).Count -ne 1) { throw "Missing or duplicate rank $rank" }
    }
    if (@($output | Where-Object { $_ -match '^DSLA_MPI_SMOKE_PASS ranks=4 sum=10\s*$' }).Count -ne 1) { throw 'Collective validation marker missing' }
    Write-Host 'MPI SMOKE TEST PASSED' -ForegroundColor Green
} finally { Pop-Location }
