param(
    [Parameter(Mandatory)]
    [string[]]$Dataset,

    [Parameter(Mandatory)]
    [string]$Output,

    [int[]]$BatchSize = @(256, 1024),
    [int]$ThreadLimit = 4,
    [int]$Threshold = 5,
    [int]$Warmups = 3,
    [int]$Runs = 7
)

$ErrorActionPreference = 'Stop'
if ($ThreadLimit -lt 1 -or $Threshold -lt 1 -or $Warmups -lt 0 -or $Warmups -gt 100 -or
        $Runs -lt 1 -or $Runs -gt 100 -or !$Dataset.Count -or !$BatchSize.Count -or
        @($BatchSize | Where-Object { $_ -lt 1 }).Count) {
    throw 'Invalid benchmark matrix or trial settings'
}
if (Test-Path -LiteralPath $Output) {
    throw "Output already exists: $Output"
}

$classes = Join-Path $PSScriptRoot '../../../java/target/classes'
$mainClass = 'com.dsla.benchmark.ParallelDetectionBenchmark'
if (!(Test-Path -LiteralPath (Join-Path $classes ($mainClass.Replace('.', '/') + '.class')))) {
    throw 'Compile the Java project before running this benchmark'
}

$rows = [System.Collections.Generic.List[object]]::new()
foreach ($inputFile in $Dataset) {
    foreach ($batch in $BatchSize) {
        $console = & java -Xmx1024m -cp $classes $mainClass $inputFile $Threshold $ThreadLimit $batch $Warmups $Runs
        if ($LASTEXITCODE -ne 0) {
            throw "Benchmark failed for $inputFile with batch size $batch"
        }
        $trialRows = @($console | ConvertFrom-Csv)
        if ($trialRows.Count -ne $Runs -or @($trialRows.security_sha256 | Sort-Object -Unique).Count -ne 1) {
            throw "Unexpected measurements or fingerprints for $inputFile with batch size $batch"
        }
        $rows.AddRange($trialRows)
    }
}
$rows | Export-Csv -LiteralPath $Output -NoTypeInformation -Encoding UTF8
