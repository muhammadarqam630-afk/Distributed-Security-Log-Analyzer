param([string]$MpjHome=$env:MPJ_HOME)
$ErrorActionPreference='Stop'
if (!$MpjHome) { $MpjHome='C:\mpj' }
$env:MPJ_HOME=$MpjHome
$jar=Join-Path $MpjHome 'lib\mpj.jar'
if (!(Test-Path $jar)) { throw "Missing MPJ JAR: $jar" }
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    & mvn -f java/pom.xml compile
    if ($LASTEXITCODE -ne 0) { throw 'Maven compile failed' }
    $target='java/target/mpi-classes'
    if (Test-Path $target) { Remove-Item $target -Recurse -Force }
    New-Item -ItemType Directory -Force $target | Out-Null
    Copy-Item java/target/classes/* $target -Recurse -Force
    & javac --release 17 -encoding UTF-8 -cp "$jar;java/target/classes" -d $target java/src/mpi/java/com/dsla/mpi/MpiMain.java
    if ($LASTEXITCODE -ne 0) { throw 'MPJ compilation failed' }
    Write-Host 'MPJ BUILD PASS' -ForegroundColor Green
} finally { Pop-Location }
