$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $root
try {
    if ((git branch --show-current) -ne 'main') { throw 'Switch to merged main first' }
    git fetch origin
    if ($LASTEXITCODE -ne 0) { throw 'Fetch failed' }
    $local=(git rev-parse HEAD).Trim();$remote=(git rev-parse origin/main).Trim()
    if ($local -ne $remote) { throw 'Local main differs from origin/main. Synchronize without losing work.' }
    if (@(git status --porcelain).Count -ne 0) { throw 'Working tree not clean' }
    $log=Join-Path $HOME ('DSLA-final-main-verification-'+(Get-Date -Format yyyyMMdd-HHmmss)+'.txt')
    & cmd.exe /d /c 'mvn -f java/pom.xml clean test 2>&1' | Tee-Object -FilePath $log
    if ($LASTEXITCODE -ne 0) { throw 'Merged regression tests failed' }
    $count=[int](git rev-list --count HEAD)
    @("Main revision: $local","Total commits: $count","Java production files: $(@(Get-ChildItem java/src/main/java -Recurse -Filter *.java).Count)","Java test files: $(@(Get-ChildItem java/src/test/java -Recurse -Filter *.java).Count)") | Tee-Object -FilePath $log -Append
    git shortlog -sne HEAD | Tee-Object -FilePath $log -Append
    if($count -lt 1001){Write-Host "COMMIT TARGET NOT MET: $($count) / 1001; shortfall $([math]::Max(0,1001-$count))" -ForegroundColor Yellow}else{Write-Host 'Commit count target met (review actual contribution quality).' -ForegroundColor Green}
    git status
    Write-Host "MAIN VERIFICATION PASS; report saved outside repository: $log" -ForegroundColor Green
} finally { Pop-Location }
