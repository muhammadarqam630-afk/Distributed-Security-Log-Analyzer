$ErrorActionPreference='Stop'
$repo=(Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location $repo
try {
    if ((git branch --show-current) -ne 'mahnoor/phase-7-mpi') { throw 'Wrong branch' }
    if (@(git diff --cached --name-only).Count -gt 0) { throw 'Unrelated staged files exist' }
    $groups=@(
        @{Path='results/phase-07/preflight';Message='test(mpi): preserve actual four-rank MPJ preflight evidence'},
        @{Path='results/phase-07/environment.txt';Message='docs(mpi): record benchmark machine environment'},
        @{Path='results/phase-07/validation';Message='test(mpi): preserve actual MPI security equivalence runs'},
        @{Path='results/phase-07/benchmark';Message='perf(mpi): publish measured rank scaling and allocation comparisons'},
        @{Path='results/phase-07/lan-r4';Message='test(mpi): preserve verified two-host MPI deployment evidence'},
        @{Path='results/phase-07/lan-r4.launcher.txt';Message='docs(mpi): preserve actual LAN launcher output'},
        @{Path='docs/screenshots/phase-07';Message='docs(mpi): capture actual execution evidence'}
    )
    foreach ($group in $groups) {
        if (!(Test-Path $group.Path)) { continue }
        # Only add verified run trees; reject incomplete run directories.
        if ($group.Path -match 'results/phase-07/(validation|benchmark|lan-r4)$') {
            $markers=@(Get-ChildItem $group.Path -Recurse -Filter validation.txt)
            if ($markers.Count -eq 0) { throw "No verified execution markers in $($group.Path)" }
            foreach ($marker in $markers) {
                if (!(Test-Path (Join-Path $marker.DirectoryName 'run-metadata.csv'))) { throw "Unverified launcher evidence: $($marker.DirectoryName)" }
            }
            foreach ($raw in Get-ChildItem $group.Path -Recurse -Filter raw.csv) {
                if (!(Test-Path (Join-Path $raw.DirectoryName 'run-metadata.csv'))) { throw "Incomplete run: $($raw.DirectoryName)" }
            }
        }
        if ($group.Path -match 'preflight$') {
            $smoke=Join-Path $group.Path 'mpi-smoke.txt'
            if (!(Test-Path $smoke) -or !(Select-String -Path $smoke -SimpleMatch 'DSLA_MPI_SMOKE_PASS ranks=4 sum=10')) { throw 'No passing smoke marker' }
        }
        git add -- $group.Path
        if ($LASTEXITCODE -ne 0) { throw 'git add failed' }
        git diff --cached --quiet
        if ($LASTEXITCODE -eq 0) { continue }
        if ($LASTEXITCODE -ne 1) { throw 'git diff failed' }
        git commit -m $group.Message
        if ($LASTEXITCODE -ne 0) { throw 'git commit failed' }
    }
    git status --short
} finally { Pop-Location }
