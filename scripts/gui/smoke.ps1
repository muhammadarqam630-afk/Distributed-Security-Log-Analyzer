param([string]$OutputDir)
$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    if (!$OutputDir) { $OutputDir='results/gui/visible-smoke-' + (Get-Date -Format 'yyyyMMdd-HHmmss') }
    if (Test-Path $OutputDir) { throw 'Choose a new screenshot directory' }
    if (!(Test-Path 'java/target/test-classes/com/dsla/desktop/ui/DesktopUiCheck.class')) {
        & mvn -f java/pom.xml test-compile
        if ($LASTEXITCODE -ne 0) { throw 'Maven test compilation failed' }
    }
    New-Item -ItemType Directory -Path $OutputDir -Force | Out-Null
    Write-Host 'The smoke check opens DSLA, runs sample analysis and benchmark, captures only the app window, then closes it.'
    Write-Host 'Keep the app visible; do not overlap or interact with the window.'
    & java '-Dfile.encoding=UTF-8' -cp 'java/target/classes;java/target/test-classes' com.dsla.desktop.ui.DesktopUiCheck $OutputDir | Tee-Object (Join-Path $OutputDir 'smoke-console.txt')
    if ($LASTEXITCODE -ne 0) { throw 'GUI smoke test failed; inspect console' }
    if (!(Select-String -Path (Join-Path $OutputDir 'smoke-console.txt') -SimpleMatch 'DSLA_DESKTOP_UI_PASS' -Quiet)) { throw 'GUI validation marker missing' }
    Write-Host "GUI SMOKE PASS: $OutputDir" -ForegroundColor Green
} finally { Pop-Location }
