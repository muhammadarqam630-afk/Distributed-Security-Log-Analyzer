$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    if (!(Test-Path 'java/target/classes/com/dsla/desktop/backend/BackendCheck.class')) {
        & mvn -f java/pom.xml compile
        if ($LASTEXITCODE -ne 0) { throw 'Maven compile failed' }
    }
    & java '-Dfile.encoding=UTF-8' -cp java/target/classes com.dsla.desktop.backend.BackendCheck
    if ($LASTEXITCODE -ne 0) { throw 'Desktop backend checks failed' }
} finally { Pop-Location }
