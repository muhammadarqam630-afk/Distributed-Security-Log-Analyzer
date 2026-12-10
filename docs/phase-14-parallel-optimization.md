# Phase 14 parallel threat analysis

Run the parallel variant of the advanced detector with an upper bound on worker threads and a decoding batch size.

~~~powershell
mvn -f java/pom.xml compile
java -cp java/target/classes com.dsla.app.Main advanced-detection-parallel datasets/sample/auth_sample.csv 5 60 60 60 4 256 09:00 17:00
~~~

The analyzer limits worker count to the requested thread ceiling, available logical processors, and the number of batches. With at most one selected worker, it decodes the input on the calling thread. With multiple workers, it uses one pool for batched decoding and rule evaluation. The decoder submits at most twice the selected worker count in batches and accepts completions as workers finish.

The coordinator applies decoded records in their original input order. This gives each rule the complete dataset across batch boundaries and preserves the tie-break order for equal timestamps. Independent rules collect findings in private lists, then the coordinator appends them in the same order as the sequential detector. The detector reuses the result's failure totals and releases correlation histories after successful aggregation.

## Measured results

The [42 raw trials](../results/phase-14/arqam/advanced-detection-raw.csv) used existing matched datasets, threshold 5, 60-second windows, expected login hours from 09:00 to 17:00, and a four-thread ceiling. This was a Windows run on an Intel Core i5-12450H with 12 logical processors and Temurin 17.0.21.1. Each configuration ran three warmups and seven measured pairs, with sequential-first and parallel-first order alternating. Timings cover already parsed records through completed analysis, including pool startup where used. Each pair passed structural result comparison and SHA-256 fingerprint comparison.

| Records | Batch | Selected workers | Sequential median | Parallel median |
| ---: | ---: | ---: | ---: | ---: |
| 1,000 | 256 | 4 | 2.669 ms | 3.424 ms |
| 1,000 | 1,024 | 1 | 2.573 ms | 2.712 ms |
| 10,000 | 256 | 4 | 15.145 ms | 9.272 ms |
| 10,000 | 1,024 | 4 | 12.045 ms | 7.761 ms |
| 100,000 | 256 | 4 | 72.072 ms | 41.839 ms |
| 100,000 | 1,024 | 4 | 68.267 ms | 38.820 ms |

The 1,000-record inputs did not benefit from the parallel pipeline in this run. At 100,000 records, the 1,024-record batches gave a median speedup of about 1.76× on this host. Batch size and the distribution of login events can change the result.

~~~powershell
$datasets = 'results/phase-10/arqam/matched-20261208T155622-6ab0054c'
python scripts/quality/arqam/measure_parallel_detection.py --dataset "$datasets/n1000/input.csv" "$datasets/n10000/input.csv" "$datasets/n100000/input.csv" --output java/target/phase14-benchmark.csv
~~~

## Regression validation

The Java regression suite passed 816 tests with zero failures, errors, or skips. The cross-batch tests include unsorted timestamps, tied timestamps, malformed input, and skewed account and source distributions. A separate [seven-engine compatibility run](../results/phase-14/arqam/seven-engine-compatibility.csv) verified identical standard-mode findings on the same 1,000-record dataset, including actual CUDA, MPJ, and local TCP worker executions.

Codex assisted with implementation, tests, measurements, and documentation. Muhammad Arqam is the Git author and committer.
