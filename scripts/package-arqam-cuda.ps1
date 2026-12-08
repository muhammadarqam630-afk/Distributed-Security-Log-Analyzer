param([string]$Output='')
$ErrorActionPreference='Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
if (!$Output) {$Output=Join-Path $env:TEMP "DSLA-Release/dsla-arqam-cuda-$(Get-Date -Format yyyyMMdd-HHmmss)"}
if(Test-Path $Output){throw 'Use a fresh output directory'}
& mvn -f java/pom.xml clean package
if ($LASTEXITCODE -ne 0){throw 'Full regression/package failed'}
$reports=@(Get-ChildItem java/target/surefire-reports -Filter 'TEST-*.xml')
$tests=0;$bad=0
foreach($r in $reports){[xml]$xml=Get-Content $r.FullName -Raw;$tests += [int]$xml.testsuite.tests;$bad += [int]$xml.testsuite.failures+[int]$xml.testsuite.errors+[int]$xml.testsuite.skipped}
if ($tests -lt 722 -or $bad -ne 0){throw "Expected at least 722 executed tests, no failures/errors/skips; got $tests / $bad"}
$jar=@(Get-ChildItem java/target -Filter '*.jar' | Where-Object {$_.Name -notmatch 'sources|javadoc|original'})
if($jar.Count -ne 1){throw 'Expected one application JAR'}
$exe='native/cuda/build/dsla_cuda.exe'
if(!(Test-Path $exe)){throw 'Build CUDA using x64 native tools first'}
New-Item -ItemType Directory -Path $Output -Force | Out-Null
Copy-Item $jar[0].FullName "$Output/dsla.jar"
Copy-Item $exe "$Output/dsla_cuda.exe"
Copy-Item 'datasets/sample/auth_sample.csv' "$Output/auth_sample.csv"
@('# CUDA deployment demonstration','Requires Java 17, compatible NVIDIA driver and MSVC runtime. No claim is made that this partial release includes MPJ Express.','', 'java -cp dsla.jar com.dsla.cuda.CudaCli auth_sample.csv dsla_cuda.exe 256 0 5 120000','',"Actual packaged Java tests: $tests", "Source commit: $((& git rev-parse HEAD).Trim())") | Set-Content "$Output/README.txt" -Encoding UTF8
Get-ChildItem $Output -File | Get-FileHash -Algorithm SHA256 | Select-Object Algorithm,Hash,@{Name='File';Expression={[IO.Path]::GetFileName($_.Path)}} | Export-Csv "$Output/SHA256.csv" -NoTypeInformation
Compress-Archive -Path "$Output/*" -DestinationPath "$Output.zip"
Write-Host "CUDA DEPLOYMENT PACKAGE CREATED: $Output.zip (MPI final release pending)"
