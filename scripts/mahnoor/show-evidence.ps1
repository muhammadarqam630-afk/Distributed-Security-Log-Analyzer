$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $root
try {
    $marker=Get-ChildItem results/phase-12/mahnoor -Recurse -File -Filter RUN-COMPLETE.txt | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if(!$marker){throw 'No completed evidence session'}
    $run=$marker.Directory.FullName
    Clear-Host
    Write-Host '===== DSLA MAHNOOR FINALIZATION EVIDENCE =====' -ForegroundColor Cyan
    $rows=@(Import-Csv (Join-Path $run 'comparison/summary.csv'))
    Write-Host "Normalized configurations: $($rows.Count)"
    $rows | Group-Object engine | Select-Object Name,Count | Format-Table -AutoSize
    Write-Host "Normalized measured rows: $(@(Import-Csv (Join-Path $run 'comparison/normalized-raw.csv')).Count)"
    Write-Host "Original CUDA source CSVs: $(@(Import-Csv (Join-Path $run 'cuda/cuda-inventory.csv')).Count)"
    Write-Host "Graphs: $(@(Get-ChildItem (Join-Path $run 'graphs') -Filter *.png).Count)"
    Write-Host "Individual presentation exists: $(Test-Path (Join-Path $run 'documentation/mahnoor-final-presentation.pptx'))"
    Write-Host "Revision: $(git rev-parse --short HEAD)"
    Write-Host "Total commits: $(git rev-list --count HEAD)"
    Select-String -Path results/phase-12/mahnoor-install-tests.txt -Pattern 'Tests run:.*Failures: 0, Errors: 0','BUILD SUCCESS','EVIDENCE UNIT TESTS PASS' | Select-Object -Last 3 | ForEach-Object {$_.Line}
    Write-Host 'See documentation/traceability.md for outstanding requirements.' -ForegroundColor Yellow
    Write-Host "Evidence directory: $run"
} finally { Pop-Location }
