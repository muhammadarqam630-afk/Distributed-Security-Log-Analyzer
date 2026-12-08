param([string]$Output='results/phase-07/environment.txt')
$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    $parent=Split-Path $Output -Parent
    if ($parent) { New-Item -ItemType Directory -Force $parent | Out-Null }
    $cpu=Get-CimInstance Win32_Processor | Select-Object Name,NumberOfCores,NumberOfLogicalProcessors
    $computer=Get-CimInstance Win32_ComputerSystem | Select-Object Manufacturer,Model,TotalPhysicalMemory
    $os=Get-CimInstance Win32_OperatingSystem | Select-Object Caption,Version,OSArchitecture
    $report=@('Phase 7 environment evidence',"Recorded: $(Get-Date -Format o)","Computer: $env:COMPUTERNAME","MPJ_HOME: $env:MPJ_HOME",($cpu | Format-List | Out-String),($computer | Format-List | Out-String),($os | Format-List | Out-String),(cmd.exe /c 'java -version 2>&1' | Out-String),(cmd.exe /c 'mvn -version 2>&1' | Out-String),"Git: $(git rev-parse HEAD)")
    $report | Set-Content $Output -Encoding UTF8
    Write-Host "Environment saved: $Output"
} finally { Pop-Location }
