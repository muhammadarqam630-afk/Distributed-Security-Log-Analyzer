$ErrorActionPreference='Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$run=(Get-Date -Format 'yyyyMMdd-HHmmss')+'-'+[guid]::NewGuid().ToString('N').Substring(0,8)
$out="results/phase-09/arqam/$run"
New-Item -ItemType Directory -Path $out -Force | Out-Null
$exe='native/cuda/build/dsla_cuda.exe'
if (!(Test-Path $exe)) {throw 'Build native CUDA engine first'}
$datasets=@('datasets/sample/auth_sample.csv')+@(Get-ChildItem datasets/testing -Filter '*.csv' | ForEach-Object {$_.FullName})
$passed=0
foreach ($dataset in $datasets) {
    $name=[IO.Path]::GetFileNameWithoutExtension($dataset)
    foreach ($block in @(128,256)) {
        $id="$name-b$block"
        $lines=& java -cp java/target/classes com.dsla.cuda.CudaCli $dataset $exe $block 0 5 120000 "$out/$id-report.txt"
        $exit=$LASTEXITCODE
        $lines | Set-Content "$out/$id-console.txt" -Encoding UTF8
        if($exit -ne 0 -or ($lines -join "`n") -notmatch 'Structured security equivalence: true' -or !(Test-Path "$out/$id-report.txt")){throw "CUDA validation failed: $id"}
        $passed++
        Write-Host "PASS $id" -ForegroundColor Green
    }
}
@('# Phase 9 - actual Java CUDA validation',"Source commit: $((& git rev-parse HEAD).Trim())","Executable SHA256: $((Get-FileHash $exe).Hash)","Successful verified configurations: $passed",'**Validation status: PASS**') | Set-Content "$out/validation.md" -Encoding UTF8
Write-Host "JAVA CUDA VALIDATION PASS: $passed cases; $out" -ForegroundColor Green
