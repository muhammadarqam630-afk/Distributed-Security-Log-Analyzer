param([Parameter(Mandatory=$true)][string]$WorkerMain,[string[]]$WorkerArgs=@())
$ErrorActionPreference='Stop'
if(!(Test-Path 'java/target/classes')){throw 'Build the project first'}
# Arguments must come from the verified production worker help/source.
& java -Xms256m -Xmx1g -cp java/target/classes $WorkerMain @WorkerArgs
if($LASTEXITCODE -ne 0){throw "Worker exited with $LASTEXITCODE"}
