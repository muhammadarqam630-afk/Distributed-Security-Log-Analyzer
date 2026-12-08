param([switch]$Test,[switch]$WithMpi)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    if ($Test) { & mvn -f java/pom.xml test }
    else { & mvn -f java/pom.xml compile }
    if ($LASTEXITCODE -ne 0) { throw 'Maven build failed' }
    if (!(Test-Path 'java/target/classes/com/dsla/desktop/ui/DslaDesktop.class')) {
        throw 'GUI source is missing. Merge Mahnoor desktop GUI first.'
    }
    if ($WithMpi) {
        & powershell -NoProfile -ExecutionPolicy Bypass -File scripts/phase7/build.ps1
        if ($LASTEXITCODE -ne 0) { throw 'Optional MPI build failed' }
    }
    & jar --create --file java/target/dsla-desktop.jar --main-class com.dsla.desktop.ui.DslaDesktop -C java/target/classes .
    if ($LASTEXITCODE -ne 0) { throw 'Desktop JAR creation failed' }
    Write-Host 'DSLA DESKTOP BUILD PASS: java/target/dsla-desktop.jar' -ForegroundColor Green
    Write-Host 'Launch from repository root. Optional runtimes and sample datasets remain in repository.'
} finally { Pop-Location }
