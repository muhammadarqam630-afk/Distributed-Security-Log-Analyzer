param([string]$MpjHome = $env:MPJ_HOME)

$ErrorActionPreference = 'Stop'
if (!$MpjHome) { $MpjHome = 'C:\mpj' }
$jar = Join-Path $MpjHome 'lib/mpj.jar'
if (!(Test-Path -LiteralPath $jar -PathType Leaf)) { throw "MPJ library missing at $jar" }
$repo = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$target = Join-Path $repo 'java/target/mpi-operations'
$source = Join-Path $repo 'java/src/mpi/java/com/dsla/mpi/MpiOperationBenchmark.java'
New-Item -ItemType Directory -Force -Path $target | Out-Null
& javac --release 17 -encoding UTF-8 -cp $jar -d $target $source
if ($LASTEXITCODE -ne 0) { throw 'MPI operation benchmark compilation failed' }
Write-Output $target
