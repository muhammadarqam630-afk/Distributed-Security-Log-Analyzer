param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("localhost", "lan")]
    [string]$Topology,

    [Parameter(Mandatory = $true)]
    [string]$Role
)

$ErrorActionPreference = "Stop"

$outputDir = "results/phase-06/environment/$Topology"

New-Item -ItemType Directory -Force $outputDir | Out-Null

$outputFile = Join-Path $outputDir "$Role.txt"

# Capture Java and Maven output safely
$javaVersion = cmd.exe /c "java -version 2>&1"

if ($LASTEXITCODE -ne 0) {
    throw "Java version verification failed"
}

$mavenVersion = cmd.exe /c "mvn -version 2>&1"

if ($LASTEXITCODE -ne 0) {
    throw "Maven version verification failed"
}

$report = & {

    Write-Output "===== DSLA PHASE 6 EXPERIMENTAL ENVIRONMENT ====="

    Write-Output "Topology: $Topology"
    Write-Output "Role: $Role"
    Write-Output "Recorded: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')"

    Write-Output "`n===== COMPUTER INFORMATION ====="

    Get-CimInstance Win32_ComputerSystem |
        Select-Object Manufacturer, Model,
        NumberOfProcessors, NumberOfLogicalProcessors,
        @{Name="RAM_GB";Expression={
            [math]::Round($_.TotalPhysicalMemory / 1GB, 2)
        }} | Format-List | Out-String

    Write-Output "`n===== PROCESSOR ====="

    Get-CimInstance Win32_Processor |
        Select-Object Name, NumberOfCores,
        NumberOfLogicalProcessors, MaxClockSpeed |
        Format-List | Out-String

    Write-Output "`n===== OPERATING SYSTEM ====="

    Get-CimInstance Win32_OperatingSystem |
        Select-Object Caption, Version, OSArchitecture |
        Format-List | Out-String

    Write-Output "`n===== JAVA VERSION ====="

    $javaVersion

    Write-Output "`n===== MAVEN VERSION ====="

    $mavenVersion

    Write-Output "`n===== NETWORK PROFILE ====="

    Get-NetConnectionProfile |
        Select-Object InterfaceAlias, NetworkCategory,
        IPv4Connectivity, IPv6Connectivity |
        Format-List | Out-String

    Write-Output "`n===== ACTIVE NETWORK ADAPTERS ====="

    Get-NetAdapter |
        Where-Object { $_.Status -eq "Up" } |
        Select-Object Name, InterfaceDescription,
        Status, LinkSpeed |
        Format-Table -AutoSize | Out-String

    Write-Output "`n===== GIT BRANCH ====="

    git branch --show-current

    Write-Output "`n===== GIT COMMIT HASH ====="

    git rev-parse HEAD

    Write-Output "`n===== END OF ENVIRONMENT REPORT ====="
}

$report | Set-Content -Path $outputFile -Encoding UTF8

Write-Host "`nEnvironment report generated successfully." -ForegroundColor Green

Write-Host "File: $outputFile"

Get-Item $outputFile |
    Select-Object Name, Length, LastWriteTime