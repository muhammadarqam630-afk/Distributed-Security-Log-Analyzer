# Phase 3 — Java Multithreading Performance Analysis

**Contributor:** Mahnoor Fatima (`mahnuorf`)  
**Branch:** `mahnoor/phase-3-benchmarking`  
**Project:** Distributed Security Log Analyzer (DSLA)

## 1. Problem and objectives
Evaluate the correctness and performance of the existing Java multithreading core against the sequential baseline. Generate reproducible datasets, measure elapsed time, calculate performance metrics, export results, and preserve the original application interface.

## 2. Implementation and division of work
Arqam developed partitioning, worker execution, lifecycle management and result merging. Mahnoor developed the following benchmarking components and integration tests.

| Component | Responsibility |
|---|---|
| DatasetGenerator | Reproducible synthetic CSV generation |
| PerformanceMetrics | Speedup, efficiency, overhead, throughput and timing statistics |
| BenchmarkResult | Store timings and derived metrics |
| ResultValidator | Compare counts, failure maps, suspicious targets and complete alert multiplicities |
| BenchmarkRunner | Repeated paired measurements with correctness checks |
| BenchmarkReportExporter | Summary CSV, raw CSV and Markdown export |
| BenchmarkCli | Generate, parallel and benchmark commands |
| Main | Dispatch new commands and preserve legacy sequential behavior |

## 3. Architecture
```mermaid
flowchart TD
    A[CSV dataset] --> B[LogReader]
    B --> C[BenchmarkRunner]
    C --> D[SequentialAnalyzer]
    C --> E[MultithreadedAnalyzer]
    E --> F[Workers and ResultMerger]
    F --> G[Final sequential detection]
    D --> H[ResultValidator]
    G --> H
    H --> I[PerformanceMetrics]
    I --> J[BenchmarkReportExporter]
```

## 4. Dataset and methodology
Four synthetic datasets contain 1,000, 10,000, 100,000 and 1,000,000 records, generated with seed 42 and an intended 80:20 success/failure mix. The supplied summary confirms the sizes, two warm-ups, five measured runs, both worker modes, and actual worker counts 1, 2, 4 and 8. The planned methodology excludes input reading, validation and export from analysis timing, includes worker lifecycle and merging, and alternates measured execution order. Median timings are used for speedup. The hardware/JVM record is in [environment.txt](../results/phase-03/environment.txt) if committed.

## 5. Formulas
- Speedup = Ts / Tp
- Efficiency (%) = 100 × speedup / actual workers
- Time reduction (%) = 100 × (1 − Tp / Ts)
- Estimated aggregate worker-time overhead = p × Tp − Ts
- Throughput = records / elapsed seconds

## 6. Actual measured results
The supplied benchmark summary contains 32 configurations; all 32 report `results_match=true`. All speedups are below one. Five paired measurements per configuration imply 160 raw rows; raw measurements have not been independently inspected.

| Records | Mode | Workers | Sequential median (ms) | Parallel median (ms) | Speedup | Efficiency (%) |
|---:|---|---:|---:|---:|---:|---:|
| 1,000 | RUNNABLE | 1 | 3.3628 | 4.1477 | 0.810763 | 81.08 |
| 1,000 | RUNNABLE | 2 | 2.3993 | 3.6966 | 0.649056 | 32.45 |
| 1,000 | RUNNABLE | 4 | 3.1462 | 5.1757 | 0.607879 | 15.20 |
| 1,000 | RUNNABLE | 8 | 1.4990 | 4.6673 | 0.321171 | 4.01 |
| 1,000 | THREAD | 1 | 2.2202 | 3.8861 | 0.571318 | 57.13 |
| 1,000 | THREAD | 2 | 1.8757 | 2.9627 | 0.633105 | 31.66 |
| 1,000 | THREAD | 4 | 1.2861 | 3.3483 | 0.384105 | 9.60 |
| 1,000 | THREAD | 8 | 1.8124 | 3.2396 | 0.559452 | 6.99 |
| 10,000 | RUNNABLE | 1 | 10.8210 | 13.7075 | 0.789422 | 78.94 |
| 10,000 | RUNNABLE | 2 | 11.8388 | 17.6932 | 0.669116 | 33.46 |
| 10,000 | RUNNABLE | 4 | 8.3856 | 9.9577 | 0.842122 | 21.05 |
| 10,000 | RUNNABLE | 8 | 6.7230 | 8.1076 | 0.829222 | 10.37 |
| 10,000 | THREAD | 1 | 6.9130 | 8.4454 | 0.818552 | 81.86 |
| 10,000 | THREAD | 2 | 6.8616 | 8.4964 | 0.807589 | 40.38 |
| 10,000 | THREAD | 4 | 6.7287 | 8.0366 | 0.837257 | 20.93 |
| 10,000 | THREAD | 8 | 6.6981 | 8.1807 | 0.818769 | 10.23 |
| 100,000 | RUNNABLE | 1 | 73.0818 | 83.5110 | 0.875116 | 87.51 |
| 100,000 | RUNNABLE | 2 | 73.2307 | 80.6592 | 0.907903 | 45.40 |
| 100,000 | RUNNABLE | 4 | 73.0937 | 78.7360 | 0.928339 | 23.21 |
| 100,000 | RUNNABLE | 8 | 72.8925 | 79.0947 | 0.921585 | 11.52 |
| 100,000 | THREAD | 1 | 73.0303 | 82.8473 | 0.881505 | 88.15 |
| 100,000 | THREAD | 2 | 87.8883 | 96.1086 | 0.914469 | 45.72 |
| 100,000 | THREAD | 4 | 74.2006 | 78.6333 | 0.943628 | 23.59 |
| 100,000 | THREAD | 8 | 72.6749 | 78.0245 | 0.931437 | 11.64 |
| 1,000,000 | RUNNABLE | 1 | 819.8858 | 928.1690 | 0.883337 | 88.33 |
| 1,000,000 | RUNNABLE | 2 | 800.3175 | 889.6748 | 0.899562 | 44.98 |
| 1,000,000 | RUNNABLE | 4 | 800.6243 | 870.7940 | 0.919419 | 22.99 |
| 1,000,000 | RUNNABLE | 8 | 796.1737 | 857.2265 | 0.928779 | 11.61 |
| 1,000,000 | THREAD | 1 | 797.9283 | 912.3218 | 0.874613 | 87.46 |
| 1,000,000 | THREAD | 2 | 827.5015 | 911.1168 | 0.908228 | 45.41 |
| 1,000,000 | THREAD | 4 | 844.0187 | 890.6749 | 0.947617 | 23.69 |
| 1,000,000 | THREAD | 8 | 898.8197 | 1006.9996 | 0.892572 | 11.16 |

## 7. Performance graphs
These figures are derived from the supplied summary CSV, not terminal screenshots.

### 1,000 records

![execution-time for 1,000 records](figures/phase-03/execution-time-1000.png)

![speedup for 1,000 records](figures/phase-03/speedup-1000.png)

![efficiency for 1,000 records](figures/phase-03/efficiency-1000.png)

![throughput for 1,000 records](figures/phase-03/throughput-1000.png)

### 10,000 records

![execution-time for 10,000 records](figures/phase-03/execution-time-10000.png)

![speedup for 10,000 records](figures/phase-03/speedup-10000.png)

![efficiency for 10,000 records](figures/phase-03/efficiency-10000.png)

![throughput for 10,000 records](figures/phase-03/throughput-10000.png)

### 100,000 records

![execution-time for 100,000 records](figures/phase-03/execution-time-100000.png)

![speedup for 100,000 records](figures/phase-03/speedup-100000.png)

![efficiency for 100,000 records](figures/phase-03/efficiency-100000.png)

![throughput for 100,000 records](figures/phase-03/throughput-100000.png)

### 1,000,000 records

![execution-time for 1,000,000 records](figures/phase-03/execution-time-1000000.png)

![speedup for 1,000,000 records](figures/phase-03/speedup-1000000.png)

![efficiency for 1,000,000 records](figures/phase-03/efficiency-1000000.png)

![throughput for 1,000,000 records](figures/phase-03/throughput-1000000.png)

## 8. Comparative analysis
| Records | Highest speedup | Mode / workers | Lowest parallel median (ms) | Mode / workers |
|---:|---:|---|---:|---|
| 1,000 | 0.810763 | RUNNABLE / 1 | 2.9627 | THREAD / 2 |
| 10,000 | 0.842122 | RUNNABLE / 4 | 8.0366 | THREAD / 4 |
| 100,000 | 0.943628 | THREAD / 4 | 78.0245 | THREAD / 8 |
| 1,000,000 | 0.947617 | THREAD / 4 | 857.2265 | RUNNABLE / 8 |

The best relative speedup was 0.947617 with four THREAD workers on one million records (844.0187 ms sequential, 890.6749 ms parallel; 5.53% slowdown). The highest efficiency was 88.333676% with one RUNNABLE worker on one million records. The fastest parallel execution for one million records used eight RUNNABLE workers (857.2265 ms, about 1,166,553 records/s). These are different optimization criteria because sequential baselines are paired with each configuration. Neither worker implementation dominates all configurations.

The best speedup approaches parity as workload size increases. Thread creation, scheduling, joining, merging, memory allocation and the retained serial detection stage may contribute to the slowdown; the benchmark does not isolate their individual costs. The 100,000-record THREAD/2 configuration has sequential and parallel population standard deviations of 42.393867 and 14.946299 ms, indicating considerable variability. At one million records THREAD/2 also shows substantial variability (87.419532 and 100.310536 ms). Small differences should not be treated as conclusive without more repetitions and randomized or independent JVM trials.

## 9. Testing and regression evidence
The planned test suite contains 43 Phase 2 tests, 49 Arqam Phase 3 tests and 36 Mahnoor Phase 3 tests (128 total). A prior screenshot showed 127 passing and one custom-threshold failure; a later package build succeeded and the smoke benchmark passed all eight configurations. Confirm the final Maven test summary locally before recording 128/128 as verified. The full benchmark summary reports all 32 correctness checks passed.

## 10. Execution instructions
Run from the repository root:
```powershell
mvn -f java/pom.xml clean test
mvn -f java/pom.xml clean package
java -cp java/target/classes com.dsla.app.Main generate datasets/generated/auth_100000.csv 100000 42
java -cp java/target/classes com.dsla.app.Main parallel datasets/sample/auth_sample.csv 4 RUNNABLE
java -Xms512m -Xmx2g -cp java/target/classes com.dsla.app.Main benchmark results/phase-03/full 2 5 "1,2,4,8" "RUNNABLE,THREAD" datasets/generated/auth_1000.csv datasets/generated/auth_10000.csv datasets/generated/auth_100000.csv datasets/generated/auth_1000000.csv
```

## 11. Evidence and reproducibility
- [Benchmark summary](../results/phase-03/full/benchmark-summary.csv)
- [Raw paired measurements](../results/phase-03/full/benchmark-raw.csv)
- [Generated benchmark report](../results/phase-03/full/benchmark-report.md)
- [Dataset instructions](../datasets/generated/README.md)

Actual execution screenshots remain pending unless captured separately. Add only genuine screenshots and verify linked files exist. Generated large CSVs should remain excluded from Git.

## 12. Conclusion
The benchmarking framework evaluated 32 configurations and preserved sequential/parallel result equivalence in every reported configuration. Multithreading did not provide a net speedup in this experiment. Larger workloads approached sequential parity, but the current serial detection stage and parallel management costs limit the measured benefit. Future work should profile the implementation, reduce redundant serial work, and compare repeated measurements using the same workload and timing boundaries.
