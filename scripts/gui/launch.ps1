param([switch]$Rebuild,[switch]$WithMpi,[switch]$Jar)
$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    if ($Rebuild -or $WithMpi -or ($Jar -and !(Test-Path 'java/target/dsla-desktop.jar')) -or !(Test-Path 'java/target/classes/com/dsla/desktop/ui/DslaDesktop.class')) {
        $arguments=@('-NoProfile','-ExecutionPolicy','Bypass','-File','scripts/gui/build.ps1')
        if ($WithMpi) { $arguments+= '-WithMpi' }
        & powershell @arguments
        if ($LASTEXITCODE -ne 0) { throw 'Desktop build failed' }
    }
    if ($Jar) { & java '-Xmx512m' '-Dfile.encoding=UTF-8' -jar java/target/dsla-desktop.jar $repo }
    else { & java '-Xmx512m' '-Dfile.encoding=UTF-8' -cp java/target/classes com.dsla.desktop.ui.DslaDesktop $repo }
    if ($LASTEXITCODE -ne 0) { throw 'Desktop application exited with an error' }
} finally { Pop-Location }
