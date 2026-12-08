$ErrorActionPreference='Stop'
$root='results/phase-06/preflight'
New-Item -ItemType Directory -Force $root | Out-Null
git rev-parse HEAD | Set-Content "$root/commit.txt"
git ls-files java/src/main/java java/src/test/java | Set-Content "$root/source-tree.txt"
$files=@('app/Main.java','model/LogEntry.java','model/AnalysisResult.java','reader/LogReader.java','sequential/SequentialAnalyzer.java','parallel/MultithreadedAnalyzer.java','producerconsumer/ProducerConsumerAnalyzer.java','forkjoin/ForkJoinAnalyzer.java','benchmark/ResultValidator.java','benchmark/phase5/ForkJoinAdapter.java','benchmark/phase5/ScalingMetrics.java','benchmark/phase5/Phase5Cli.java')
foreach($file in $files){ Write-Output "===== $file ====="; Get-Content "java/src/main/java/com/dsla/$file" }
Get-ChildItem java/src/main/java/com/dsla -Recurse -Filter '*.java' | Where-Object {$_.FullName -match 'distributed|socket|protocol|worker|coordinator'} | ForEach-Object { Write-Output "===== $($_.Name) ====="; Get-Content $_.FullName }
