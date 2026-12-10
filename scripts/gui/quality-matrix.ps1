param([string]$OutputDir = 'java/target/gui-quality')
$ErrorActionPreference = 'Stop'
$repository = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
Push-Location $repository
try {
    if (Test-Path -LiteralPath $OutputDir) { throw 'Choose a fresh output directory.' }
    New-Item -ItemType Directory -Path $OutputDir | Out-Null
    $classes = 'java/target/classes;java/target/test-classes'
    $scenarios = [ordered]@{
        standard = @('', 'DSLA_DESKTOP_UI_PASS')
        advanced = @('--advanced', 'DSLA_PHASE13_DESKTOP_PASS')
        workers = @('--workers', 'DSLA_PHASE15_DESKTOP_PASS')
        live = @('--live', 'DSLA_PHASE18_DESKTOP_PASS')
    }
    foreach ($entry in $scenarios.GetEnumerator()) {
        $directory = Join-Path $OutputDir $entry.Key
        New-Item -ItemType Directory -Path $directory | Out-Null
        $arguments = @('-cp', $classes, 'com.dsla.desktop.ui.DesktopUiCheck', $directory)
        if ($entry.Value[0]) { $arguments += $entry.Value[0] }
        $lines = & java @arguments
        if ($LASTEXITCODE -ne 0 -or !($lines -match "^$($entry.Value[1])")) {
            throw "Desktop scenario failed: $($entry.Key)"
        }
        $lines | Set-Content -Encoding ascii (Join-Path $directory 'validation.txt')
        $lines
    }
} finally {
    Pop-Location
}
