# Phase 5 — Fork/Join Optimization and Performance Analysis

## Contributor Information

- Contributor: Mahnoor Fatima
- GitHub: mahnuorf
- Branch: mahnoor/phase-5-optimization
- Project: Distributed Security Log Analyzer (DSLA)
- Language: Java 17

## 1. Introduction

Phase 5 introduces recursive parallel processing and evaluates the performance of the Fork/Join framework relative to the sequential, multithreaded and producer-consumer implementations.

The objective is to improve understanding of task decomposition, granularity, scheduling, scaling and performance limitations while preserving security detection correctness.

## 2. Problem Statement

Recursive decomposition can expose parallel work, but excessively small tasks increase scheduling and task-management overhead.

Excessively large tasks may leave workers idle.

The suitable task threshold must therefore be evaluated experimentally rather than assumed.

## 3. Objectives

- Integrate the production Fork/Join analyzer.
- Compare all four security analysis modes.
- Evaluate task thresholds and parallelism levels.
- Investigate task granularity and work stealing.
- Calculate execution time, speedup and efficiency.
- Calculate throughput and aggregate parallel overhead.
- Apply Amdahl's Law and the Karp-Flatt metric.
- Select the best observed threshold per workload.
- Confirm selected thresholds on independent datasets.
- Validate identical security findings.
- Export raw measurements, summaries and graphs.
- Preserve previous project functionality.

## 4. Individual Responsibilities

Muhammad Arqam implements the production Fork/Join analyzer, recursive tasks, parallel result aggregation, pool lifecycle management and core tests.

Mahnoor Fatima implements advanced performance metrics, granularity analysis, independent scheduling experiments, four-mode benchmarks, threshold optimization, result validation, report exports, graphs and application integration.

## 5. Architecture

```mermaid
flowchart TD
    A[Authentication CSV] --> B[LogReader]
    B --> C[Immutable Benchmark Input]
    C --> D[Sequential Analyzer]
    C --> E[Multithreaded Analyzer]
    C --> F[Producer Consumer Analyzer]
    C --> G[ForkJoin Analyzer]
    G --> H[Recursive Tasks]
    H --> I[Task Execution and Joining]
    I --> J[Final Security Result]
    D --> K[ResultValidator]
    E --> K
    F --> K
    J --> K
    K --> L[FourModeBenchmark]
    L --> M[ScalingMetrics]
    L --> N[ThresholdOptimizer]
    M --> O[Report Export]
    N --> O
    O --> P[Performance Graphs]
```

## 6. Implemented Components

| Component | Responsibility |
|---|---|
| ScalingMetrics | Speedup, efficiency, overhead, throughput, Amdahl and Karp-Flatt |
| GranularityAnalyzer | Predicted binary task decomposition statistics |
| WorkStealingExperiment | Instrumented uniform and skewed synthetic workloads |
| ForkJoinEngine | Explicit benchmark integration contract |
| ForkJoinAdapter | Connection to the production Fork/Join analyzer |
| FourModeBenchmark | Controlled four-mode timing and correctness validation |
| ThresholdOptimizer | Best observed threshold selection |
| ForkJoinReportExporter | CSV and Markdown exports |
| Phase5Cli | Application command integration |

## 7. Experimental Methodology

The same preloaded authentication records are supplied to all four processing modes.

The external timing boundary includes analyzer construction, worker and pool startup, processing, merging, final security detection and analyzer-managed shutdown.

CSV reading, correctness comparison and report generation are excluded from the timed intervals.

The execution order rotates between measured trials.

Warm-up runs are excluded from the exported timing statistics.

Median execution time is used as the primary statistic.

## 8. Threshold Tuning

- Dataset sizes: 1,000; 10,000; 100,000; 1,000,000.
- Dataset seed: 42.
- Parallelism: 1, 2, 4 and 8.
- Task thresholds: 64, 256, 1024, 4096 and 16384.
- Producer-consumer queue capacity: 128.
- Failure detection threshold: 5.
- Warm-up runs: 2 per analyzer.
- Measured runs: 5 per analyzer.
- Expected configurations: 80.
- Expected summary rows: 320.
- Expected measured executions: 1600.

## 9. Threshold Confirmation

The lowest measured Fork/Join median time is selected for each dataset size and parallelism level.

The selected threshold is evaluated again using independent synthetic datasets generated with seed 99.

Fixed thresholds of 1024 and 8192 are used as confirmation comparisons.

The 5% tolerance is a descriptive performance comparison, not a statistical confidence interval.

## 10. Work-Stealing Experiments

Uniform and skewed computational workloads are executed using dedicated ForkJoinPool instances.

Actual steal counts, leaf-task counts, participating workers and execution times are recorded.

A sequential checksum validates workload equivalence.

These are independent scheduling micro-experiments rather than security analysis benchmarks.

The production analyzer's runtime telemetry is recorded separately.

## 11. Performance Metrics

Speedup = Ts / Tp.

Efficiency = Speedup / p × 100.

Aggregate parallel overhead = p × Tp - Ts.

Throughput = Records / execution time in seconds.

Amdahl predicted speedup = 1 / (f + (1 - f) / p).

Karp-Flatt = (1 / Speedup - 1 / p) / (1 - 1 / p).

Amdahl serial fractions of 10%, 20% and 30% are hypothetical comparison scenarios.

Karp-Flatt is undefined for p = 1. Undefined values are exported as NA.

Producer-consumer worker counts include one producer. Fork/Join metrics use configured pool parallelism.

Efficiency is not measured processor utilization.

Aggregate overhead is an analytical metric, not directly measured scheduling time.

## 12. Task Granularity

Balanced binary decomposition statistics predict leaf tasks, tree nodes, maximum depth and average leaf size.

Actual analyzer leaf-task counts are exported independently.

The predicted and measured values should not be assumed equivalent unless the production analyzer uses the same splitting algorithm.

## 13. Correctness Validation

Every warm-up and measured security analysis is compared with a sequential reference.

The comparison includes login counts, invalid records, failure maps, suspicious IP addresses, suspicious usernames and complete security alert contents.

Any detected mismatch stops the experiment.

Failure detection thresholds and task splitting thresholds remain separate parameters.

## 14. Execution Instructions

Build:

```powershell
mvn -f java/pom.xml clean package
```

Fork/Join analysis:

```powershell
java -cp java/target/classes com.dsla.app.Main forkjoin datasets/sample/auth_sample.csv 4 16
```

Run tuning experiments:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/run_phase5_benchmarks.ps1
```

Validate and combine results:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/combine_phase5_results.ps1
```

Confirm selected thresholds:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/confirm_phase5_thresholds.ps1
```

Generate graphs:

```powershell
python scripts/plot_phase5.py
```

Run automated tests:

```powershell
mvn -f java/pom.xml clean test
```

## 15. Experimental Limitations

- Performance depends on hardware, JVM behavior and input distribution.
- Smaller tasks can increase scheduling and allocation costs.
- Larger tasks can restrict available parallel work.
- Additional workers do not guarantee improved speedup.
- Work-stealing counts are estimated scheduler statistics.
- Configured pool parallelism is not actual CPU utilization.
- Existing analyzers may perform different amounts of work internally.
- Serial final detection or result aggregation can limit scaling.
- The actual serial fraction is not directly measured by this experiment.
- The best observed threshold is specific to the tested candidate set.
- Synthetic work-stealing workloads do not directly predict security-analysis performance.
- JVM warm-ups and repeated measurements reduce but do not eliminate measurement noise.

## 16. Actual Result Files

- [Tuning Summary](../results/phase-05/phase5-summary.csv)
- [Raw Measurements](../results/phase-05/phase5-raw.csv)
- [Selected Thresholds](../results/phase-05/best-thresholds.csv)
- [Threshold Confirmation](../results/phase-05/threshold-confirmation.csv)
- [Confirmation Summary](../results/phase-05/confirmation-summary.csv)
- [Confirmation Raw Measurements](../results/phase-05/confirmation-raw.csv)
- [Work-Stealing Measurements](../results/phase-05/work-stealing/work-stealing-raw.csv)
- [Automated Test Results](../results/phase-05/test-results.txt)
- [Experimental Environment](../results/phase-05/environment.txt)

## 17. Conclusion

Phase 5 evaluates recursive parallel processing through reproducible performance experiments and complete security-result consistency validation.

Actual numerical conclusions are generated from measured results in the following sections.

<!-- PHASE5-ACTUAL-START -->

## 18. Verified Automated Testing

- Tests run: 378
- Failures: 0
- Errors: 0
- Skipped: 0
- Build status: SUCCESS

## 19. Experimental Coverage

- Tuning configurations: 80
- Tuning summary rows: 320
- Tuning measured executions: 1600
- Threshold recommendations: 16
- Confirmation groups: 16
- Confirmation summary rows: 180
- Confirmation measured executions: 900
- Work-stealing measurements: 120
- Performance graphs: 60
- Tuning and confirmation security mismatches: 0

## 20. Complete Four-Mode Measurements

| records | parallelism | threshold | mode | workers | median_ms | stddev_ms | speedup | efficiency_percent | overhead_ms | throughput | karp_flatt | results_match |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1000 | 1 | 64 | SEQUENTIAL | 1 | 2.558300000 | 0.968375715 | 1.000000000 | 100.000000000 | 0.000000000 | 390884.571785952 | NA | true |
| 1000 | 1 | 64 | MULTITHREADED | 1 | 4.120000000 | 0.662852995 | 0.620946602 | 62.094660194 | 1.561700000 | 242718.446601942 | NA | true |
| 1000 | 1 | 64 | PRODUCER_CONSUMER | 2 | 5.230900000 | 0.811637650 | 0.489074538 | 24.453726892 | 7.903500000 | 191171.691295953 | 3.089356213 | true |
| 1000 | 1 | 64 | FORK_JOIN | 1 | 7.392200000 | 2.653650754 | 0.346081004 | 34.608100430 | 4.833900000 | 135277.725169774 | NA | true |
| 1000 | 1 | 256 | SEQUENTIAL | 1 | 1.591600000 | 0.458528475 | 1.000000000 | 100.000000000 | 0.000000000 | 628298.567479266 | NA | true |
| 1000 | 1 | 256 | MULTITHREADED | 1 | 2.642600000 | 1.107502190 | 0.602285628 | 60.228562779 | 1.051000000 | 378415.197154318 | NA | true |
| 1000 | 1 | 256 | PRODUCER_CONSUMER | 2 | 4.675700000 | 0.999674533 | 0.340398229 | 17.019911457 | 7.759800000 | 213871.719742498 | 4.875471224 | true |
| 1000 | 1 | 256 | FORK_JOIN | 1 | 4.674000000 | 0.830218895 | 0.340522037 | 34.052203680 | 3.082400000 | 213949.507916132 | NA | true |
| 1000 | 1 | 1024 | SEQUENTIAL | 1 | 0.862700000 | 0.090276987 | 1.000000000 | 100.000000000 | 0.000000000 | 1159151.501101194 | NA | true |
| 1000 | 1 | 1024 | MULTITHREADED | 1 | 1.922600000 | 0.377062852 | 0.448715281 | 44.871528139 | 1.059900000 | 520128.991990014 | NA | true |
| 1000 | 1 | 1024 | PRODUCER_CONSUMER | 2 | 3.449800000 | 6.777604985 | 0.250072468 | 12.503623398 | 6.036900000 | 289871.876630529 | 6.997681697 | true |
| 1000 | 1 | 1024 | FORK_JOIN | 1 | 2.683700000 | 0.807088512 | 0.321459179 | 32.145917949 | 1.821000000 | 372619.890449752 | NA | true |
| 1000 | 1 | 4096 | SEQUENTIAL | 1 | 0.992800000 | 0.385607798 | 1.000000000 | 100.000000000 | 0.000000000 | 1007252.215954875 | NA | true |
| 1000 | 1 | 4096 | MULTITHREADED | 1 | 2.011800000 | 0.576783110 | 0.493488418 | 49.348841833 | 1.019000000 | 497067.302912814 | NA | true |
| 1000 | 1 | 4096 | PRODUCER_CONSUMER | 2 | 2.843100000 | 0.150958307 | 0.349196300 | 17.459814991 | 4.693400000 | 351728.746790475 | 4.727437550 | true |
| 1000 | 1 | 4096 | FORK_JOIN | 1 | 3.007600000 | 0.507484916 | 0.330097087 | 33.009708738 | 2.014800000 | 332491.022742386 | NA | true |
| 1000 | 1 | 16384 | SEQUENTIAL | 1 | 1.015900000 | 0.106307527 | 1.000000000 | 100.000000000 | 0.000000000 | 984348.853233586 | NA | true |
| 1000 | 1 | 16384 | MULTITHREADED | 1 | 2.235700000 | 0.198412701 | 0.454399070 | 45.439906964 | 1.219800000 | 447287.203113119 | NA | true |
| 1000 | 1 | 16384 | PRODUCER_CONSUMER | 2 | 2.594800000 | 0.505087634 | 0.391513797 | 19.575689841 | 4.173700000 | 385386.156929243 | 4.108376809 | true |
| 1000 | 1 | 16384 | FORK_JOIN | 1 | 2.820200000 | 0.328307959 | 0.360222679 | 36.022267924 | 1.804300000 | 354584.781221190 | NA | true |
| 1000 | 2 | 64 | SEQUENTIAL | 1 | 1.042300000 | 0.214891675 | 1.000000000 | 100.000000000 | 0.000000000 | 959416.674661806 | NA | true |
| 1000 | 2 | 64 | MULTITHREADED | 2 | 1.996400000 | 0.249706215 | 0.522089762 | 26.104488079 | 2.950500000 | 500901.622921258 | 2.830758899 | true |
| 1000 | 2 | 64 | PRODUCER_CONSUMER | 3 | 2.561500000 | 0.356609067 | 0.406910014 | 13.563667122 | 6.642200000 | 390396.252195979 | 3.186318718 | true |
| 1000 | 2 | 64 | FORK_JOIN | 2 | 3.344100000 | 0.468724168 | 0.311683263 | 15.584163153 | 5.645900000 | 299034.119793068 | 5.416770603 | true |
| 1000 | 2 | 256 | SEQUENTIAL | 1 | 0.909800000 | 0.082636868 | 1.000000000 | 100.000000000 | 0.000000000 | 1099142.668718400 | NA | true |
| 1000 | 2 | 256 | MULTITHREADED | 2 | 1.880800000 | 0.039406416 | 0.483730328 | 24.186516376 | 2.851800000 | 531688.643130583 | 3.134535063 | true |
| 1000 | 2 | 256 | PRODUCER_CONSUMER | 3 | 2.429000000 | 0.094720367 | 0.374557431 | 12.485247701 | 6.377200000 | 411692.054343351 | 3.504726313 | true |
| 1000 | 2 | 256 | FORK_JOIN | 2 | 2.931000000 | 0.223831824 | 0.310406005 | 15.520300239 | 4.952200000 | 341180.484476288 | 5.443174324 | true |
| 1000 | 2 | 1024 | SEQUENTIAL | 1 | 0.985500000 | 0.275853834 | 1.000000000 | 100.000000000 | 0.000000000 | 1014713.343480467 | NA | true |
| 1000 | 2 | 1024 | MULTITHREADED | 2 | 1.982100000 | 0.232338098 | 0.497199939 | 24.859996973 | 2.978700000 | 504515.412945866 | 3.022526636 | true |
| 1000 | 2 | 1024 | PRODUCER_CONSUMER | 3 | 2.608300000 | 0.183598209 | 0.377832305 | 12.594410152 | 6.839400000 | 383391.481041291 | 3.470015221 | true |
| 1000 | 2 | 1024 | FORK_JOIN | 2 | 3.040900000 | 0.334329367 | 0.324081686 | 16.204084317 | 5.096300000 | 328850.011509750 | 5.171283612 | true |
| 1000 | 2 | 4096 | SEQUENTIAL | 1 | 1.043900000 | 0.150695420 | 1.000000000 | 100.000000000 | 0.000000000 | 957946.163425615 | NA | true |
| 1000 | 2 | 4096 | MULTITHREADED | 2 | 1.899300000 | 0.277725284 | 0.549623546 | 27.481177276 | 2.754700000 | 526509.766756173 | 2.638854296 | true |
| 1000 | 2 | 4096 | PRODUCER_CONSUMER | 3 | 2.877100000 | 0.432300800 | 0.362830628 | 12.094354269 | 7.587400000 | 347572.208126238 | 3.634160360 | true |
| 1000 | 2 | 4096 | FORK_JOIN | 2 | 2.655900000 | 0.234141467 | 0.393049437 | 19.652471855 | 4.267900000 | 376520.200308747 | 4.088418431 | true |
| 1000 | 2 | 16384 | SEQUENTIAL | 1 | 0.688000000 | 0.593652033 | 1.000000000 | 100.000000000 | 0.000000000 | 1453488.372093023 | NA | true |
| 1000 | 2 | 16384 | MULTITHREADED | 2 | 1.276400000 | 0.523767023 | 0.539015982 | 26.950799123 | 1.864800000 | 783453.462864306 | 2.710465116 | true |
| 1000 | 2 | 16384 | PRODUCER_CONSUMER | 3 | 2.008200000 | 2.200162919 | 0.342595359 | 11.419845301 | 5.336600000 | 497958.370680211 | 3.878343023 | true |
| 1000 | 2 | 16384 | FORK_JOIN | 2 | 2.010300000 | 0.380838130 | 0.342237477 | 17.111873850 | 3.332600000 | 497438.193304482 | 4.843895349 | true |
| 1000 | 4 | 64 | SEQUENTIAL | 1 | 0.785000000 | 0.290268258 | 1.000000000 | 100.000000000 | 0.000000000 | 1273885.350318471 | NA | true |
| 1000 | 4 | 64 | MULTITHREADED | 4 | 1.782700000 | 0.197993764 | 0.440343299 | 11.008582487 | 6.345800000 | 560946.878330622 | 2.694607219 | true |
| 1000 | 4 | 64 | PRODUCER_CONSUMER | 5 | 2.332900000 | 0.484849917 | 0.336491063 | 6.729821253 | 10.879500000 | 428651.035192250 | 3.464808917 | true |
| 1000 | 4 | 64 | FORK_JOIN | 4 | 2.470100000 | 0.492390266 | 0.317800899 | 7.945022469 | 9.095400000 | 404841.909234444 | 3.862165605 | true |
| 1000 | 4 | 256 | SEQUENTIAL | 1 | 0.749700000 | 0.117034412 | 1.000000000 | 100.000000000 | 0.000000000 | 1333866.880085368 | NA | true |
| 1000 | 4 | 256 | MULTITHREADED | 4 | 1.824100000 | 0.292417772 | 0.410997204 | 10.274930103 | 6.546700000 | 548215.558357546 | 2.910808768 | true |
| 1000 | 4 | 256 | PRODUCER_CONSUMER | 5 | 3.272900000 | 0.324644523 | 0.229062911 | 4.581258211 | 15.614800000 | 305539.429863424 | 5.207016140 | true |
| 1000 | 4 | 256 | FORK_JOIN | 4 | 2.848200000 | 0.622652386 | 0.263218875 | 6.580471877 | 10.643100000 | 351098.939681202 | 4.732159530 | true |
| 1000 | 4 | 1024 | SEQUENTIAL | 1 | 0.726200000 | 0.151301677 | 1.000000000 | 100.000000000 | 0.000000000 | 1377031.120903333 | NA | true |
| 1000 | 4 | 1024 | MULTITHREADED | 4 | 1.678400000 | 0.292752849 | 0.432673975 | 10.816849380 | 5.987400000 | 595805.529075310 | 2.748278711 | true |
| 1000 | 4 | 1024 | PRODUCER_CONSUMER | 5 | 2.199000000 | 0.216924387 | 0.330241019 | 6.604820373 | 10.268800000 | 454752.160072760 | 3.535114294 | true |
| 1000 | 4 | 1024 | FORK_JOIN | 4 | 2.314300000 | 0.372953818 | 0.313788186 | 7.844704662 | 8.531000000 | 432096.098172234 | 3.915817497 | true |
| 1000 | 4 | 4096 | SEQUENTIAL | 1 | 0.749000000 | 0.136901153 | 1.000000000 | 100.000000000 | 0.000000000 | 1335113.484646195 | NA | true |
| 1000 | 4 | 4096 | MULTITHREADED | 4 | 1.513600000 | 0.158000448 | 0.494846723 | 12.371168076 | 5.305400000 | 660676.532769556 | 2.361103694 | true |
| 1000 | 4 | 4096 | PRODUCER_CONSUMER | 5 | 2.107900000 | 0.152395021 | 0.355329949 | 7.106598985 | 9.790500000 | 474405.806727074 | 3.267857143 | true |
| 1000 | 4 | 4096 | FORK_JOIN | 4 | 2.005200000 | 0.206558553 | 0.373528825 | 9.338220626 | 7.271800000 | 498703.371234790 | 3.236226079 | true |
| 1000 | 4 | 16384 | SEQUENTIAL | 1 | 0.693500000 | 0.087667978 | 1.000000000 | 100.000000000 | 0.000000000 | 1441961.067051190 | NA | true |
| 1000 | 4 | 16384 | MULTITHREADED | 4 | 1.802900000 | 1.023207196 | 0.384658051 | 9.616451273 | 6.518100000 | 554661.933551500 | 3.132948810 | true |
| 1000 | 4 | 16384 | PRODUCER_CONSUMER | 5 | 2.279200000 | 0.262385000 | 0.304273429 | 6.085468585 | 10.702500000 | 438750.438750439 | 3.858147080 | true |
| 1000 | 4 | 16384 | FORK_JOIN | 4 | 1.983400000 | 0.686534684 | 0.349652113 | 8.741302813 | 7.240100000 | 504184.733286276 | 3.479980774 | true |
| 1000 | 8 | 64 | SEQUENTIAL | 1 | 0.738800000 | 0.073143984 | 1.000000000 | 100.000000000 | 0.000000000 | 1353546.291283162 | NA | true |
| 1000 | 8 | 64 | MULTITHREADED | 8 | 2.196900000 | 0.306442199 | 0.336292048 | 4.203650599 | 16.836400000 | 455186.854203651 | 3.255549540 | true |
| 1000 | 8 | 64 | PRODUCER_CONSUMER | 9 | 3.396800000 | 0.809917276 | 0.217498822 | 2.416653582 | 29.832400000 | 294394.724446538 | 5.047441798 | true |
| 1000 | 8 | 64 | FORK_JOIN | 8 | 2.931000000 | 0.785278021 | 0.252064142 | 3.150801774 | 22.709200000 | 341180.484476288 | 4.391136205 | true |
| 1000 | 8 | 256 | SEQUENTIAL | 1 | 0.779700000 | 0.082088309 | 1.000000000 | 100.000000000 | 0.000000000 | 1282544.568423753 | NA | true |
| 1000 | 8 | 256 | MULTITHREADED | 8 | 2.018300000 | 0.315670153 | 0.386315216 | 4.828940197 | 15.366700000 | 495466.481692514 | 2.815496803 | true |
| 1000 | 8 | 256 | PRODUCER_CONSUMER | 9 | 3.552400000 | 0.143335545 | 0.219485418 | 2.438726870 | 31.191900000 | 281499.831100101 | 5.000625240 | true |
| 1000 | 8 | 256 | FORK_JOIN | 8 | 3.303500000 | 0.857344471 | 0.236022400 | 2.950280006 | 25.648300000 | 302709.247767519 | 4.699298265 | true |
| 1000 | 8 | 1024 | SEQUENTIAL | 1 | 0.786700000 | 0.247989295 | 1.000000000 | 100.000000000 | 0.000000000 | 1271132.579128003 | NA | true |
| 1000 | 8 | 1024 | MULTITHREADED | 8 | 2.489200000 | 0.270233946 | 0.316045316 | 3.950566447 | 19.126900000 | 401735.497348546 | 3.473260818 | true |
| 1000 | 8 | 1024 | PRODUCER_CONSUMER | 9 | 3.265300000 | 0.591673519 | 0.240927327 | 2.676970297 | 28.601000000 | 306250.574219827 | 4.544457862 | true |
| 1000 | 8 | 1024 | FORK_JOIN | 8 | 2.035400000 | 0.188523282 | 0.386508794 | 4.831359929 | 15.496500000 | 491303.920605286 | 2.814015145 | true |
| 1000 | 8 | 4096 | SEQUENTIAL | 1 | 0.883400000 | 0.255410579 | 1.000000000 | 100.000000000 | 0.000000000 | 1131990.038487661 | NA | true |
| 1000 | 8 | 4096 | MULTITHREADED | 8 | 2.079500000 | 0.263986500 | 0.424813657 | 5.310170714 | 15.752600000 | 480884.828083674 | 2.547398040 | true |
| 1000 | 8 | 4096 | PRODUCER_CONSUMER | 9 | 3.704400000 | 0.429648605 | 0.238473167 | 2.649701856 | 32.456200000 | 269949.249541086 | 4.592511886 | true |
| 1000 | 8 | 4096 | FORK_JOIN | 8 | 1.910500000 | 0.186451362 | 0.462392044 | 5.779900550 | 14.400600000 | 523423.187647213 | 2.328762250 | true |
| 1000 | 8 | 16384 | SEQUENTIAL | 1 | 0.676600000 | 0.075979655 | 1.000000000 | 100.000000000 | 0.000000000 | 1477978.125923737 | NA | true |
| 1000 | 8 | 16384 | MULTITHREADED | 8 | 1.853400000 | 0.147186296 | 0.365058811 | 4.563235135 | 14.150600000 | 539548.937088594 | 2.987753896 | true |
| 1000 | 8 | 16384 | PRODUCER_CONSUMER | 9 | 3.454500000 | 0.320060441 | 0.195860472 | 2.176227465 | 30.413900000 | 289477.493124910 | 5.618884866 | true |
| 1000 | 8 | 16384 | FORK_JOIN | 8 | 2.123400000 | 0.323683576 | 0.318639917 | 3.982998964 | 16.310600000 | 470942.827540737 | 3.443815717 | true |
| 10000 | 1 | 64 | SEQUENTIAL | 1 | 22.578600000 | 7.595297410 | 1.000000000 | 100.000000000 | 0.000000000 | 442897.256694392 | NA | true |
| 10000 | 1 | 64 | MULTITHREADED | 1 | 26.703600000 | 2.299738580 | 0.845526446 | 84.552644587 | 4.125000000 | 374481.343339475 | NA | true |
| 10000 | 1 | 64 | PRODUCER_CONSUMER | 2 | 28.784500000 | 10.899205832 | 0.784401327 | 39.220066355 | 34.990400000 | 347409.195921416 | 1.549715217 | true |
| 10000 | 1 | 64 | FORK_JOIN | 1 | 41.805900000 | 41.233819822 | 0.540081663 | 54.008166311 | 19.227300000 | 239200.686984373 | NA | true |
| 10000 | 1 | 256 | SEQUENTIAL | 1 | 10.256200000 | 2.134113407 | 1.000000000 | 100.000000000 | 0.000000000 | 975019.987909752 | NA | true |
| 10000 | 1 | 256 | MULTITHREADED | 1 | 12.180500000 | 2.186631678 | 0.842017980 | 84.201797956 | 1.924300000 | 820984.360247937 | NA | true |
| 10000 | 1 | 256 | PRODUCER_CONSUMER | 2 | 17.081900000 | 2.692521112 | 0.600413303 | 30.020665148 | 23.907600000 | 585414.971402479 | 2.331038786 | true |
| 10000 | 1 | 256 | FORK_JOIN | 1 | 27.180400000 | 4.536194508 | 0.377338082 | 37.733808185 | 16.924200000 | 367912.172006299 | NA | true |
| 10000 | 1 | 1024 | SEQUENTIAL | 1 | 7.247000000 | 0.107575005 | 1.000000000 | 100.000000000 | 0.000000000 | 1379881.330205602 | NA | true |
| 10000 | 1 | 1024 | MULTITHREADED | 1 | 9.087700000 | 0.208678955 | 0.797451500 | 79.745150038 | 1.840700000 | 1100388.437118303 | NA | true |
| 10000 | 1 | 1024 | PRODUCER_CONSUMER | 2 | 11.254500000 | 0.433980539 | 0.643920210 | 32.196010485 | 15.262000000 | 888533.475498690 | 2.105974886 | true |
| 10000 | 1 | 1024 | FORK_JOIN | 1 | 15.085900000 | 1.805598984 | 0.480382344 | 48.038234378 | 7.838900000 | 662870.627539623 | NA | true |
| 10000 | 1 | 4096 | SEQUENTIAL | 1 | 7.039800000 | 0.108506638 | 1.000000000 | 100.000000000 | 0.000000000 | 1420494.900423308 | NA | true |
| 10000 | 1 | 4096 | MULTITHREADED | 1 | 8.507500000 | 0.102607395 | 0.827481634 | 82.748163385 | 1.467700000 | 1175433.441081399 | NA | true |
| 10000 | 1 | 4096 | PRODUCER_CONSUMER | 2 | 10.919000000 | 0.279890314 | 0.644729371 | 32.236468541 | 14.798200000 | 915834.783405074 | 2.102076764 | true |
| 10000 | 1 | 4096 | FORK_JOIN | 1 | 14.129400000 | 0.244341289 | 0.498237717 | 49.823771710 | 7.089600000 | 707744.136339830 | NA | true |
| 10000 | 1 | 16384 | SEQUENTIAL | 1 | 7.240600000 | 0.282377312 | 1.000000000 | 100.000000000 | 0.000000000 | 1381101.013728144 | NA | true |
| 10000 | 1 | 16384 | MULTITHREADED | 1 | 9.167500000 | 0.341698589 | 0.789811835 | 78.981183529 | 1.926900000 | 1090809.926370330 | NA | true |
| 10000 | 1 | 16384 | PRODUCER_CONSUMER | 2 | 11.048300000 | 0.389731077 | 0.655358743 | 32.767937149 | 14.856000000 | 905116.624277038 | 2.051763666 | true |
| 10000 | 1 | 16384 | FORK_JOIN | 1 | 14.118200000 | 0.125749106 | 0.512855746 | 51.285574648 | 6.877600000 | 708305.591364338 | NA | true |
| 10000 | 2 | 64 | SEQUENTIAL | 1 | 7.480100000 | 1.784346643 | 1.000000000 | 100.000000000 | 0.000000000 | 1336880.522987661 | NA | true |
| 10000 | 2 | 64 | MULTITHREADED | 2 | 8.869200000 | 0.575579411 | 0.843379335 | 42.168966761 | 10.258300000 | 1127497.406755965 | 1.371412147 | true |
| 10000 | 2 | 64 | PRODUCER_CONSUMER | 3 | 11.938300000 | 2.243121500 | 0.626563246 | 20.885441534 | 28.334800000 | 837640.200028480 | 1.894012112 | true |
| 10000 | 2 | 64 | FORK_JOIN | 2 | 13.056900000 | 0.438313185 | 0.572884835 | 28.644241742 | 18.633700000 | 765878.577610306 | 2.491103060 | true |
| 10000 | 2 | 256 | SEQUENTIAL | 1 | 7.266600000 | 0.555276647 | 1.000000000 | 100.000000000 | 0.000000000 | 1376159.414306553 | NA | true |
| 10000 | 2 | 256 | MULTITHREADED | 2 | 8.469500000 | 0.094835555 | 0.857972726 | 42.898636283 | 9.672400000 | 1180707.243638940 | 1.331076432 | true |
| 10000 | 2 | 256 | PRODUCER_CONSUMER | 3 | 11.413000000 | 0.208225211 | 0.636694997 | 21.223166564 | 26.972400000 | 876193.814071673 | 1.855916109 | true |
| 10000 | 2 | 256 | FORK_JOIN | 2 | 12.096200000 | 0.329041752 | 0.600734115 | 30.036705742 | 16.925800000 | 826705.907640416 | 2.329259901 | true |
| 10000 | 2 | 1024 | SEQUENTIAL | 1 | 8.118700000 | 1.537909188 | 1.000000000 | 100.000000000 | 0.000000000 | 1231724.290834740 | NA | true |
| 10000 | 2 | 1024 | MULTITHREADED | 2 | 9.418900000 | 0.750310172 | 0.861958403 | 43.097920139 | 10.719100000 | 1061695.102400493 | 1.320297585 | true |
| 10000 | 2 | 1024 | PRODUCER_CONSUMER | 3 | 12.307500000 | 2.971026269 | 0.659654682 | 21.988489403 | 28.803800000 | 812512.695510867 | 1.773917006 | true |
| 10000 | 2 | 1024 | FORK_JOIN | 2 | 12.004700000 | 0.744802204 | 0.676293452 | 33.814672587 | 15.890700000 | 833007.072230043 | 1.957296119 | true |
| 10000 | 2 | 4096 | SEQUENTIAL | 1 | 7.050800000 | 0.239205440 | 1.000000000 | 100.000000000 | 0.000000000 | 1418278.776876383 | NA | true |
| 10000 | 2 | 4096 | MULTITHREADED | 2 | 8.281300000 | 0.089423509 | 0.851412218 | 42.570610894 | 9.511800000 | 1207539.879004504 | 1.349038407 | true |
| 10000 | 2 | 4096 | PRODUCER_CONSUMER | 3 | 11.489300000 | 0.284099384 | 0.613684036 | 20.456134548 | 27.417100000 | 870375.044606721 | 1.944254553 | true |
| 10000 | 2 | 4096 | FORK_JOIN | 2 | 11.310600000 | 0.087700522 | 0.623379838 | 31.168991919 | 15.570400000 | 884126.394709388 | 2.208316787 | true |
| 10000 | 2 | 16384 | SEQUENTIAL | 1 | 7.155800000 | 0.651910323 | 1.000000000 | 100.000000000 | 0.000000000 | 1397467.788367478 | NA | true |
| 10000 | 2 | 16384 | MULTITHREADED | 2 | 8.890800000 | 0.966149211 | 0.804854456 | 40.242722815 | 10.625800000 | 1124758.176991947 | 1.484921323 | true |
| 10000 | 2 | 16384 | PRODUCER_CONSUMER | 3 | 14.905700000 | 1.815864609 | 0.480071382 | 16.002379403 | 37.561300000 | 670884.292586058 | 2.624535342 | true |
| 10000 | 2 | 16384 | FORK_JOIN | 2 | 13.860500000 | 1.596111175 | 0.516272862 | 25.813643086 | 20.565200000 | 721474.694275098 | 2.873920456 | true |
| 10000 | 4 | 64 | SEQUENTIAL | 1 | 7.683600000 | 2.201337838 | 1.000000000 | 100.000000000 | 0.000000000 | 1301473.267739081 | NA | true |
| 10000 | 4 | 64 | MULTITHREADED | 4 | 10.518600000 | 2.025032298 | 0.730477440 | 18.261935999 | 34.390800000 | 950696.860798966 | 1.491956895 | true |
| 10000 | 4 | 64 | PRODUCER_CONSUMER | 5 | 14.063400000 | 0.538232132 | 0.546354367 | 10.927087333 | 62.633400000 | 711065.602912525 | 2.037892394 | true |
| 10000 | 4 | 64 | FORK_JOIN | 4 | 13.127400000 | 2.273392353 | 0.585310115 | 14.632752868 | 44.826000000 | 761765.467647821 | 1.944661357 | true |
| 10000 | 4 | 256 | SEQUENTIAL | 1 | 7.121900000 | 1.312929022 | 1.000000000 | 100.000000000 | 0.000000000 | 1404119.687162134 | NA | true |
| 10000 | 4 | 256 | MULTITHREADED | 4 | 9.458500000 | 1.211676789 | 0.752962943 | 18.824073585 | 30.712100000 | 1057250.092509383 | 1.437448808 | true |
| 10000 | 4 | 256 | PRODUCER_CONSUMER | 5 | 13.608800000 | 1.675587810 | 0.523330492 | 10.466609841 | 60.922100000 | 734818.646757980 | 2.138548000 | true |
| 10000 | 4 | 256 | FORK_JOIN | 4 | 11.358400000 | 2.377674847 | 0.627016129 | 15.675403226 | 38.311700000 | 880405.690942386 | 1.793140407 | true |
| 10000 | 4 | 1024 | SEQUENTIAL | 1 | 6.997800000 | 0.259462942 | 1.000000000 | 100.000000000 | 0.000000000 | 1429020.549315499 | NA | true |
| 10000 | 4 | 1024 | MULTITHREADED | 4 | 8.724100000 | 0.336638231 | 0.802122855 | 20.053071377 | 27.898600000 | 1146250.042984377 | 1.328922423 | true |
| 10000 | 4 | 1024 | PRODUCER_CONSUMER | 5 | 12.894300000 | 2.527545928 | 0.542704916 | 10.854098323 | 57.473700000 | 775536.477358213 | 2.053277459 | true |
| 10000 | 4 | 1024 | FORK_JOIN | 4 | 10.718500000 | 0.602106668 | 0.652871204 | 16.321780100 | 35.876200000 | 932966.366562485 | 1.708927568 | true |
| 10000 | 4 | 4096 | SEQUENTIAL | 1 | 7.139000000 | 2.978661143 | 1.000000000 | 100.000000000 | 0.000000000 | 1400756.408460569 | NA | true |
| 10000 | 4 | 4096 | MULTITHREADED | 4 | 8.403600000 | 0.627608294 | 0.849516874 | 21.237921843 | 26.475400000 | 1189966.204959779 | 1.236186207 | true |
| 10000 | 4 | 4096 | PRODUCER_CONSUMER | 5 | 12.925200000 | 1.974105798 | 0.552331879 | 11.046637576 | 57.487000000 | 773682.418840714 | 2.013132091 | true |
| 10000 | 4 | 4096 | FORK_JOIN | 4 | 11.495900000 | 0.415691665 | 0.621004010 | 15.525100253 | 38.844600000 | 869875.346862795 | 1.813727413 | true |
| 10000 | 4 | 16384 | SEQUENTIAL | 1 | 7.078900000 | 0.189108350 | 1.000000000 | 100.000000000 | 0.000000000 | 1412648.857873398 | NA | true |
| 10000 | 4 | 16384 | MULTITHREADED | 4 | 8.574600000 | 0.317002969 | 0.825566207 | 20.639155179 | 27.219500000 | 1166235.159657593 | 1.281719853 | true |
| 10000 | 4 | 16384 | PRODUCER_CONSUMER | 5 | 12.542600000 | 0.253025227 | 0.564388564 | 11.287771275 | 55.634100000 | 797282.860013075 | 1.964786196 | true |
| 10000 | 4 | 16384 | FORK_JOIN | 4 | 13.672300000 | 0.507600491 | 0.517754877 | 12.943871916 | 47.610300000 | 731405.835155753 | 2.241887864 | true |
| 10000 | 8 | 64 | SEQUENTIAL | 1 | 7.111400000 | 0.296589193 | 1.000000000 | 100.000000000 | 0.000000000 | 1406192.873414518 | NA | true |
| 10000 | 8 | 64 | MULTITHREADED | 8 | 8.578100000 | 0.289902511 | 0.829018081 | 10.362726012 | 61.513400000 | 1165759.317331344 | 1.235710067 | true |
| 10000 | 8 | 64 | PRODUCER_CONSUMER | 9 | 15.923900000 | 0.671563929 | 0.446586577 | 4.962073082 | 136.203700000 | 627986.862514836 | 2.394108403 | true |
| 10000 | 8 | 64 | FORK_JOIN | 8 | 11.516100000 | 0.238223013 | 0.617518083 | 7.718976042 | 85.017400000 | 868349.528052032 | 1.707869457 | true |
| 10000 | 8 | 256 | SEQUENTIAL | 1 | 7.101700000 | 0.093626650 | 1.000000000 | 100.000000000 | 0.000000000 | 1408113.550276694 | NA | true |
| 10000 | 8 | 256 | MULTITHREADED | 8 | 8.562200000 | 0.166740620 | 0.829424681 | 10.367808507 | 61.395900000 | 1167924.131648408 | 1.235034267 | true |
| 10000 | 8 | 256 | PRODUCER_CONSUMER | 9 | 15.679000000 | 0.601638229 | 0.452943428 | 5.032704750 | 134.009300000 | 637795.777791951 | 2.358753890 | true |
| 10000 | 8 | 256 | FORK_JOIN | 8 | 10.718600000 | 0.609835253 | 0.662558543 | 8.281981789 | 78.647100000 | 932957.662381281 | 1.582057817 | true |
| 10000 | 8 | 1024 | SEQUENTIAL | 1 | 7.016400000 | 0.113086781 | 1.000000000 | 100.000000000 | 0.000000000 | 1425232.312866997 | NA | true |
| 10000 | 8 | 1024 | MULTITHREADED | 8 | 8.660000000 | 0.723112944 | 0.810207852 | 10.127598152 | 62.263600000 | 1154734.411085450 | 1.267715638 | true |
| 10000 | 8 | 1024 | PRODUCER_CONSUMER | 9 | 15.588600000 | 0.268776968 | 0.450098149 | 5.001090541 | 133.281000000 | 641494.425413443 | 2.374454849 | true |
| 10000 | 8 | 1024 | FORK_JOIN | 8 | 10.461800000 | 0.218537570 | 0.670668527 | 8.383356593 | 76.678000000 | 955858.456479764 | 1.561199476 | true |
| 10000 | 8 | 4096 | SEQUENTIAL | 1 | 7.000600000 | 0.085953071 | 1.000000000 | 100.000000000 | 0.000000000 | 1428448.990086564 | NA | true |
| 10000 | 8 | 4096 | MULTITHREADED | 8 | 8.243900000 | 0.304869791 | 0.849185458 | 10.614818229 | 58.950600000 | 1213018.110360388 | 1.202970358 | true |
| 10000 | 8 | 4096 | PRODUCER_CONSUMER | 9 | 15.189600000 | 0.226918285 | 0.460881129 | 5.120901435 | 129.705800000 | 658345.183546637 | 2.315976488 | true |
| 10000 | 8 | 4096 | FORK_JOIN | 8 | 10.394300000 | 0.223904932 | 0.673503747 | 8.418796841 | 76.153800000 | 962065.747573189 | 1.554025981 | true |
| 10000 | 8 | 16384 | SEQUENTIAL | 1 | 8.717200000 | 6.183719923 | 1.000000000 | 100.000000000 | 0.000000000 | 1147157.344101317 | NA | true |
| 10000 | 8 | 16384 | MULTITHREADED | 8 | 9.334700000 | 2.356250613 | 0.933848972 | 11.673112151 | 65.960400000 | 1071271.706642956 | 1.080956533 | true |
| 10000 | 8 | 16384 | PRODUCER_CONSUMER | 9 | 15.175300000 | 4.245192460 | 0.574433454 | 6.382593937 | 127.860500000 | 658965.555870395 | 1.833451395 | true |
| 10000 | 8 | 16384 | FORK_JOIN | 8 | 17.504800000 | 3.365430166 | 0.497989123 | 6.224864037 | 131.321200000 | 571271.879712993 | 2.152086843 | true |
| 100000 | 1 | 64 | SEQUENTIAL | 1 | 90.509800000 | 31.946367615 | 1.000000000 | 100.000000000 | 0.000000000 | 1104852.734179061 | NA | true |
| 100000 | 1 | 64 | MULTITHREADED | 1 | 89.145700000 | 62.290753229 | 1.015301916 | 101.530191585 | -1.364100000 | 1121759.097746722 | NA | true |
| 100000 | 1 | 64 | PRODUCER_CONSUMER | 2 | 112.420800000 | 26.054727986 | 0.805098345 | 40.254917240 | 134.331800000 | 889515.107524586 | 1.484168565 | true |
| 100000 | 1 | 64 | FORK_JOIN | 1 | 183.729600000 | 84.159447330 | 0.492625032 | 49.262503157 | 93.219800000 | 544278.113053095 | NA | true |
| 100000 | 1 | 256 | SEQUENTIAL | 1 | 77.449200000 | 5.672956633 | 1.000000000 | 100.000000000 | 0.000000000 | 1291168.921047603 | NA | true |
| 100000 | 1 | 256 | MULTITHREADED | 1 | 86.038900000 | 3.330745590 | 0.900164925 | 90.016492540 | 8.589700000 | 1162264.975493643 | NA | true |
| 100000 | 1 | 256 | PRODUCER_CONSUMER | 2 | 108.972300000 | 10.034714405 | 0.710723734 | 35.536186719 | 140.495400000 | 917664.397282612 | 1.814032940 | true |
| 100000 | 1 | 256 | FORK_JOIN | 1 | 151.985200000 | 7.215579551 | 0.509583828 | 50.958382790 | 74.536000000 | 657958.801251701 | NA | true |
| 100000 | 1 | 1024 | SEQUENTIAL | 1 | 77.427100000 | 2.549738901 | 1.000000000 | 100.000000000 | 0.000000000 | 1291537.459106695 | NA | true |
| 100000 | 1 | 1024 | MULTITHREADED | 1 | 90.395300000 | 5.187427482 | 0.856539001 | 85.653900147 | 12.968200000 | 1106252.205590335 | NA | true |
| 100000 | 1 | 1024 | PRODUCER_CONSUMER | 2 | 108.590100000 | 6.675466089 | 0.713021721 | 35.651086057 | 139.753100000 | 920894.261999943 | 1.804963637 | true |
| 100000 | 1 | 1024 | FORK_JOIN | 1 | 146.481000000 | 5.357169514 | 0.528581181 | 52.858118118 | 69.053900000 | 682682.395669063 | NA | true |
| 100000 | 1 | 4096 | SEQUENTIAL | 1 | 80.785500000 | 28.313281100 | 1.000000000 | 100.000000000 | 0.000000000 | 1237845.900563839 | NA | true |
| 100000 | 1 | 4096 | MULTITHREADED | 1 | 100.378400000 | 8.891111498 | 0.804809600 | 80.480960047 | 19.592900000 | 996230.264678457 | NA | true |
| 100000 | 1 | 4096 | PRODUCER_CONSUMER | 2 | 107.898100000 | 6.154981428 | 0.748720320 | 37.436016019 | 135.010700000 | 926800.379246715 | 1.671224415 | true |
| 100000 | 1 | 4096 | FORK_JOIN | 1 | 163.716000000 | 49.738595343 | 0.493449021 | 49.344902148 | 82.930500000 | 610813.848371570 | NA | true |
| 100000 | 1 | 16384 | SEQUENTIAL | 1 | 75.477900000 | 3.949145579 | 1.000000000 | 100.000000000 | 0.000000000 | 1324891.127071633 | NA | true |
| 100000 | 1 | 16384 | MULTITHREADED | 1 | 88.305700000 | 8.298797872 | 0.854734179 | 85.473417911 | 12.827800000 | 1132429.729904185 | NA | true |
| 100000 | 1 | 16384 | PRODUCER_CONSUMER | 2 | 108.328600000 | 7.465312110 | 0.696749520 | 34.837475976 | 141.179300000 | 923117.256200117 | 1.870472019 | true |
| 100000 | 1 | 16384 | FORK_JOIN | 1 | 139.555500000 | 15.293661783 | 0.540845040 | 54.084504015 | 64.077600000 | 716560.794809234 | NA | true |
| 100000 | 2 | 64 | SEQUENTIAL | 1 | 76.497600000 | 12.893692605 | 1.000000000 | 100.000000000 | 0.000000000 | 1307230.553638284 | NA | true |
| 100000 | 2 | 64 | MULTITHREADED | 2 | 81.703700000 | 7.849843061 | 0.936280731 | 46.814036574 | 86.909800000 | 1223934.778963499 | 1.136111460 | true |
| 100000 | 2 | 64 | PRODUCER_CONSUMER | 3 | 109.738300000 | 16.128572998 | 0.697091171 | 23.236372351 | 252.717300000 | 911258.876800534 | 1.651798880 | true |
| 100000 | 2 | 64 | FORK_JOIN | 2 | 123.327700000 | 22.082028442 | 0.620279142 | 31.013957124 | 170.157800000 | 810847.846834085 | 2.224354751 | true |
| 100000 | 2 | 256 | SEQUENTIAL | 1 | 81.636600000 | 55.540966482 | 1.000000000 | 100.000000000 | 0.000000000 | 1224940.774113572 | NA | true |
| 100000 | 2 | 256 | MULTITHREADED | 2 | 86.179600000 | 24.489978005 | 0.947284508 | 47.364225408 | 90.722600000 | 1160367.418739470 | 1.111298119 | true |
| 100000 | 2 | 256 | PRODUCER_CONSUMER | 3 | 113.696300000 | 14.209738066 | 0.718023366 | 23.934112192 | 259.452300000 | 879536.097480745 | 1.589068506 | true |
| 100000 | 2 | 256 | FORK_JOIN | 2 | 131.698900000 | 8.620789680 | 0.619873059 | 30.993652946 | 181.761200000 | 759307.784651201 | 2.226467050 | true |
| 100000 | 2 | 1024 | SEQUENTIAL | 1 | 76.261300000 | 9.663188119 | 1.000000000 | 100.000000000 | 0.000000000 | 1311281.082278954 | NA | true |
| 100000 | 2 | 1024 | MULTITHREADED | 2 | 101.207700000 | 17.080162763 | 0.753512826 | 37.675641280 | 126.154100000 | 988067.113470615 | 1.654234848 | true |
| 100000 | 2 | 1024 | PRODUCER_CONSUMER | 3 | 133.693400000 | 10.409347057 | 0.570419333 | 19.013977753 | 324.818900000 | 747980.079794515 | 2.129644394 | true |
| 100000 | 2 | 1024 | FORK_JOIN | 2 | 144.881800000 | 25.541674574 | 0.526369082 | 26.318454078 | 213.502300000 | 690217.818939301 | 2.799615270 | true |
| 100000 | 2 | 4096 | SEQUENTIAL | 1 | 73.909400000 | 5.782190149 | 1.000000000 | 100.000000000 | 0.000000000 | 1353007.871799798 | NA | true |
| 100000 | 2 | 4096 | MULTITHREADED | 2 | 81.741500000 | 3.649543431 | 0.904184533 | 45.209226647 | 89.573600000 | 1223368.790638782 | 1.211937859 | true |
| 100000 | 2 | 4096 | PRODUCER_CONSUMER | 3 | 108.946000000 | 3.520332641 | 0.678403980 | 22.613465998 | 252.928600000 | 917885.925137224 | 1.711071934 | true |
| 100000 | 2 | 4096 | FORK_JOIN | 2 | 131.996300000 | 19.452012650 | 0.559935392 | 27.996769606 | 190.083200000 | 757596.993249053 | 2.571840659 | true |
| 100000 | 2 | 16384 | SEQUENTIAL | 1 | 79.078300000 | 7.529594762 | 1.000000000 | 100.000000000 | 0.000000000 | 1264569.420435189 | NA | true |
| 100000 | 2 | 16384 | MULTITHREADED | 2 | 84.233200000 | 5.906704022 | 0.938802040 | 46.940102003 | 89.388100000 | 1187180.351690308 | 1.130374578 | true |
| 100000 | 2 | 16384 | PRODUCER_CONSUMER | 3 | 115.642800000 | 11.328450708 | 0.683815162 | 22.793838729 | 267.850100000 | 864731.742918712 | 1.693575229 | true |
| 100000 | 2 | 16384 | FORK_JOIN | 2 | 129.842700000 | 4.631210447 | 0.609031544 | 30.451577178 | 180.607100000 | 770162.666056698 | 2.283902158 | true |
| 100000 | 4 | 64 | SEQUENTIAL | 1 | 76.066300000 | 2.539202497 | 1.000000000 | 100.000000000 | 0.000000000 | 1314642.620976701 | NA | true |
| 100000 | 4 | 64 | MULTITHREADED | 4 | 82.351600000 | 16.747279559 | 0.923677257 | 23.091931426 | 253.340100000 | 1214305.490117982 | 1.110172310 | true |
| 100000 | 4 | 64 | PRODUCER_CONSUMER | 5 | 128.996900000 | 26.250788912 | 0.589675411 | 11.793508216 | 568.918200000 | 775212.427585469 | 1.869810284 | true |
| 100000 | 4 | 64 | FORK_JOIN | 4 | 107.350000000 | 23.505234049 | 0.708582208 | 17.714555193 | 353.333700000 | 931532.370749884 | 1.548358471 | true |
| 100000 | 4 | 256 | SEQUENTIAL | 1 | 79.270200000 | 3.619601447 | 1.000000000 | 100.000000000 | 0.000000000 | 1261508.107712608 | NA | true |
| 100000 | 4 | 256 | MULTITHREADED | 4 | 82.593700000 | 4.325973284 | 0.959760853 | 23.994021336 | 251.104600000 | 1210746.098068012 | 1.055901629 | true |
| 100000 | 4 | 256 | PRODUCER_CONSUMER | 5 | 129.377000000 | 1.758346503 | 0.612707050 | 12.254140999 | 567.614800000 | 772934.911151132 | 1.790126681 | true |
| 100000 | 4 | 256 | FORK_JOIN | 4 | 107.485600000 | 1.600352464 | 0.737495999 | 18.437399987 | 350.672200000 | 930357.182729594 | 1.474586078 | true |
| 100000 | 4 | 1024 | SEQUENTIAL | 1 | 79.925300000 | 5.553225649 | 1.000000000 | 100.000000000 | 0.000000000 | 1251168.278379937 | NA | true |
| 100000 | 4 | 1024 | MULTITHREADED | 4 | 85.965100000 | 1.555363576 | 0.929741255 | 23.243531387 | 263.935100000 | 1163262.765936409 | 1.100757416 | true |
| 100000 | 4 | 1024 | PRODUCER_CONSUMER | 5 | 130.225300000 | 3.930192285 | 0.613746330 | 12.274926608 | 571.201200000 | 767899.939566275 | 1.786672055 | true |
| 100000 | 4 | 1024 | FORK_JOIN | 4 | 111.183300000 | 10.822395841 | 0.718860656 | 17.971516406 | 364.807900000 | 899415.649652421 | 1.521453574 | true |
| 100000 | 4 | 4096 | SEQUENTIAL | 1 | 76.932000000 | 28.188431002 | 1.000000000 | 100.000000000 | 0.000000000 | 1299849.217490771 | NA | true |
| 100000 | 4 | 4096 | MULTITHREADED | 4 | 83.478200000 | 4.328857671 | 0.921581922 | 23.039548050 | 256.980800000 | 1197917.540148206 | 1.113454306 | true |
| 100000 | 4 | 4096 | PRODUCER_CONSUMER | 5 | 131.461100000 | 25.509499185 | 0.585207335 | 11.704146702 | 580.373500000 | 760681.296596484 | 1.885995100 | true |
| 100000 | 4 | 4096 | FORK_JOIN | 4 | 105.681600000 | 2.762149291 | 0.727960213 | 18.199005314 | 345.794400000 | 946238.512664456 | 1.498268601 | true |
| 100000 | 4 | 16384 | SEQUENTIAL | 1 | 75.665500000 | 9.813611778 | 1.000000000 | 100.000000000 | 0.000000000 | 1321606.280273044 | NA | true |
| 100000 | 4 | 16384 | MULTITHREADED | 4 | 79.586700000 | 3.509194319 | 0.950730461 | 23.768261531 | 242.681300000 | 1256491.348428821 | 1.069097101 | true |
| 100000 | 4 | 16384 | PRODUCER_CONSUMER | 5 | 128.442600000 | 3.198451215 | 0.589099722 | 11.781994447 | 566.547500000 | 778557.892786350 | 1.871881835 | true |
| 100000 | 4 | 16384 | FORK_JOIN | 4 | 102.000500000 | 2.891943011 | 0.741814991 | 18.545374778 | 332.336500000 | 980387.351042397 | 1.464060019 | true |
| 100000 | 8 | 64 | SEQUENTIAL | 1 | 72.797200000 | 0.801124448 | 1.000000000 | 100.000000000 | 0.000000000 | 1373679.207442045 | NA | true |
| 100000 | 8 | 64 | MULTITHREADED | 8 | 77.846800000 | 0.979208571 | 0.935134135 | 11.689176691 | 549.977200000 | 1284574.317762580 | 1.079274635 | true |
| 100000 | 8 | 64 | PRODUCER_CONSUMER | 9 | 158.796200000 | 2.094277173 | 0.458431625 | 5.093684722 | 1356.368600000 | 629737.991211377 | 2.329019179 | true |
| 100000 | 8 | 64 | FORK_JOIN | 8 | 95.867400000 | 0.776499760 | 0.759353023 | 9.491912788 | 694.142000000 | 1043107.458844195 | 1.362183475 | true |
| 100000 | 8 | 256 | SEQUENTIAL | 1 | 73.009200000 | 0.181790044 | 1.000000000 | 100.000000000 | 0.000000000 | 1369690.395183073 | NA | true |
| 100000 | 8 | 256 | MULTITHREADED | 8 | 78.491200000 | 0.658973258 | 0.930157776 | 11.626972196 | 554.920400000 | 1274028.171310924 | 1.085813060 | true |
| 100000 | 8 | 256 | PRODUCER_CONSUMER | 9 | 159.751000000 | 3.115509840 | 0.457018735 | 5.077985949 | 1364.749800000 | 625974.172305651 | 2.336605866 | true |
| 100000 | 8 | 256 | FORK_JOIN | 8 | 94.725000000 | 2.035302941 | 0.770749010 | 9.634362629 | 684.790800000 | 1055687.516495118 | 1.339930545 | true |
| 100000 | 8 | 1024 | SEQUENTIAL | 1 | 75.939100000 | 5.683904394 | 1.000000000 | 100.000000000 | 0.000000000 | 1316844.682120278 | NA | true |
| 100000 | 8 | 1024 | MULTITHREADED | 8 | 81.909200000 | 9.553261049 | 0.927113194 | 11.588914920 | 579.334500000 | 1220864.078760383 | 1.089847936 | true |
| 100000 | 8 | 1024 | PRODUCER_CONSUMER | 9 | 163.488000000 | 2.645527971 | 0.464493418 | 5.161037983 | 1395.452900000 | 611665.688001566 | 2.296993413 | true |
| 100000 | 8 | 1024 | FORK_JOIN | 8 | 98.334600000 | 4.800466368 | 0.772252086 | 9.653151078 | 710.737700000 | 1016936.053027114 | 1.337044515 | true |
| 100000 | 8 | 4096 | SEQUENTIAL | 1 | 75.990400000 | 10.425787023 | 1.000000000 | 100.000000000 | 0.000000000 | 1315955.699667326 | NA | true |
| 100000 | 8 | 4096 | MULTITHREADED | 8 | 83.666800000 | 5.155471762 | 0.908250345 | 11.353129318 | 593.344000000 | 1195217.218777341 | 1.115449170 | true |
| 100000 | 8 | 4096 | PRODUCER_CONSUMER | 9 | 160.716000000 | 1.665158943 | 0.472824112 | 5.253601246 | 1370.453600000 | 622215.585255979 | 2.254320283 | true |
| 100000 | 8 | 4096 | FORK_JOIN | 8 | 99.308900000 | 18.657646314 | 0.765192244 | 9.564903045 | 718.480800000 | 1006959.094300712 | 1.350698434 | true |
| 100000 | 8 | 16384 | SEQUENTIAL | 1 | 73.905700000 | 5.218922908 | 1.000000000 | 100.000000000 | 0.000000000 | 1353075.608511928 | NA | true |
| 100000 | 8 | 16384 | MULTITHREADED | 8 | 78.542600000 | 0.854151358 | 0.940963248 | 11.762040600 | 554.435100000 | 1273194.419334221 | 1.071703729 | true |
| 100000 | 8 | 16384 | PRODUCER_CONSUMER | 9 | 159.065500000 | 3.095855729 | 0.464624321 | 5.162492460 | 1357.683800000 | 628671.836444735 | 2.296311042 | true |
| 100000 | 8 | 16384 | FORK_JOIN | 8 | 92.283800000 | 1.409776021 | 0.800852371 | 10.010654633 | 664.364700000 | 1083613.808707487 | 1.284193815 | true |
| 1000000 | 1 | 64 | SEQUENTIAL | 1 | 851.094200000 | 68.828428108 | 1.000000000 | 100.000000000 | 0.000000000 | 1174958.071621214 | NA | true |
| 1000000 | 1 | 64 | MULTITHREADED | 1 | 943.902100000 | 105.839823820 | 0.901676350 | 90.167634970 | 92.807900000 | 1059431.905067273 | NA | true |
| 1000000 | 1 | 64 | PRODUCER_CONSUMER | 2 | 1035.767200000 | 26.252046129 | 0.821704144 | 41.085207178 | 1220.440200000 | 965467.915956404 | 1.433966064 | true |
| 1000000 | 1 | 64 | FORK_JOIN | 1 | 1675.460100000 | 90.306051089 | 0.507976406 | 50.797640600 | 824.365900000 | 596850.978426762 | NA | true |
| 1000000 | 1 | 256 | SEQUENTIAL | 1 | 828.250100000 | 11.288222542 | 1.000000000 | 100.000000000 | 0.000000000 | 1207364.780275910 | NA | true |
| 1000000 | 1 | 256 | MULTITHREADED | 1 | 942.611000000 | 52.243355648 | 0.878676464 | 87.867646357 | 114.360900000 | 1060883.015369012 | NA | true |
| 1000000 | 1 | 256 | PRODUCER_CONSUMER | 2 | 1061.606100000 | 66.697577188 | 0.780185890 | 39.009294502 | 1294.962100000 | 941968.965702062 | 1.563491631 | true |
| 1000000 | 1 | 256 | FORK_JOIN | 1 | 1556.821300000 | 28.953240666 | 0.532013597 | 53.201359719 | 728.571200000 | 642334.479878969 | NA | true |
| 1000000 | 1 | 1024 | SEQUENTIAL | 1 | 839.712200000 | 23.505276140 | 1.000000000 | 100.000000000 | 0.000000000 | 1190884.210090076 | NA | true |
| 1000000 | 1 | 1024 | MULTITHREADED | 1 | 920.289400000 | 23.252954346 | 0.912443629 | 91.244362915 | 80.577200000 | 1086614.710546487 | NA | true |
| 1000000 | 1 | 1024 | PRODUCER_CONSUMER | 2 | 1073.258000000 | 145.899867650 | 0.782395472 | 39.119773624 | 1306.803800000 | 931742.414219135 | 1.556252011 | true |
| 1000000 | 1 | 1024 | FORK_JOIN | 1 | 1521.351700000 | 24.766790391 | 0.551951400 | 55.195139954 | 681.639500000 | 657310.206443389 | NA | true |
| 1000000 | 1 | 4096 | SEQUENTIAL | 1 | 820.519200000 | 56.525847812 | 1.000000000 | 100.000000000 | 0.000000000 | 1218740.524292424 | NA | true |
| 1000000 | 1 | 4096 | MULTITHREADED | 1 | 923.495400000 | 18.348001360 | 0.888493002 | 88.849300170 | 102.976200000 | 1082842.426719180 | NA | true |
| 1000000 | 1 | 4096 | PRODUCER_CONSUMER | 2 | 1148.360000000 | 67.258285484 | 0.714513915 | 35.725695775 | 1476.200800000 | 870807.063986903 | 1.799105737 | true |
| 1000000 | 1 | 4096 | FORK_JOIN | 1 | 1495.867000000 | 46.532407241 | 0.548524167 | 54.852416692 | 675.347800000 | 668508.630780678 | NA | true |
| 1000000 | 1 | 16384 | SEQUENTIAL | 1 | 826.907500000 | 13.900329921 | 1.000000000 | 100.000000000 | 0.000000000 | 1209325.105891530 | NA | true |
| 1000000 | 1 | 16384 | MULTITHREADED | 1 | 911.449600000 | 37.649586009 | 0.907244350 | 90.724435010 | 84.542100000 | 1097153.369752974 | NA | true |
| 1000000 | 1 | 16384 | PRODUCER_CONSUMER | 2 | 1031.195600000 | 105.339731025 | 0.801891998 | 40.094599899 | 1235.483700000 | 969748.125379899 | 1.494101456 | true |
| 1000000 | 1 | 16384 | FORK_JOIN | 1 | 1462.899100000 | 41.338098717 | 0.565252586 | 56.525258646 | 635.991600000 | 683574.143972062 | NA | true |
| 1000000 | 2 | 64 | SEQUENTIAL | 1 | 824.863500000 | 18.986525666 | 1.000000000 | 100.000000000 | 0.000000000 | 1212321.796272959 | NA | true |
| 1000000 | 2 | 64 | MULTITHREADED | 2 | 929.227500000 | 27.192772148 | 0.887687353 | 44.384367660 | 1033.591500000 | 1076162.726565884 | 1.253045504 | true |
| 1000000 | 2 | 64 | PRODUCER_CONSUMER | 3 | 1258.461400000 | 29.433834155 | 0.655453954 | 21.848465118 | 2950.520700000 | 794621.114322617 | 1.788490277 | true |
| 1000000 | 2 | 64 | FORK_JOIN | 2 | 1300.508400000 | 55.538086041 | 0.634262339 | 31.713116963 | 1776.153300000 | 768930.058429457 | 2.153269359 | true |
| 1000000 | 2 | 256 | SEQUENTIAL | 1 | 812.994500000 | 9.976397726 | 1.000000000 | 100.000000000 | 0.000000000 | 1230020.621295716 | NA | true |
| 1000000 | 2 | 256 | MULTITHREADED | 2 | 903.935100000 | 9.578766996 | 0.899394768 | 44.969738425 | 994.875700000 | 1106274.111935691 | 1.223717627 | true |
| 1000000 | 2 | 256 | PRODUCER_CONSUMER | 3 | 1237.644100000 | 76.839832285 | 0.656888761 | 21.896292049 | 2899.937800000 | 807986.722515786 | 1.783491647 | true |
| 1000000 | 2 | 256 | FORK_JOIN | 2 | 1267.381000000 | 33.293286307 | 0.641476004 | 32.073800223 | 1721.767500000 | 789028.713543915 | 2.117809530 | true |
| 1000000 | 2 | 1024 | SEQUENTIAL | 1 | 850.778900000 | 30.353052812 | 1.000000000 | 100.000000000 | 0.000000000 | 1175393.512932679 | NA | true |
| 1000000 | 2 | 1024 | MULTITHREADED | 2 | 930.922300000 | 37.767138455 | 0.913909679 | 45.695483930 | 1011.065700000 | 1074203.507639682 | 1.188400065 | true |
| 1000000 | 2 | 1024 | PRODUCER_CONSUMER | 3 | 1305.864400000 | 85.235910284 | 0.651506313 | 21.716877087 | 3066.814300000 | 765776.293465080 | 1.802356817 | true |
| 1000000 | 2 | 1024 | FORK_JOIN | 2 | 1297.810600000 | 56.763959586 | 0.655549354 | 32.777467683 | 1744.842300000 | 770528.457696370 | 2.050876321 | true |
| 1000000 | 2 | 4096 | SEQUENTIAL | 1 | 848.253000000 | 26.315097556 | 1.000000000 | 100.000000000 | 0.000000000 | 1178893.561237037 | NA | true |
| 1000000 | 2 | 4096 | MULTITHREADED | 2 | 902.186200000 | 6.464942726 | 0.940219436 | 47.010971793 | 956.119400000 | 1108418.639079161 | 1.127163004 | true |
| 1000000 | 2 | 4096 | PRODUCER_CONSUMER | 3 | 1258.124700000 | 87.488962309 | 0.674220131 | 22.474004365 | 2926.121100000 | 794833.771247000 | 1.724792662 | true |
| 1000000 | 2 | 4096 | FORK_JOIN | 2 | 1358.216900000 | 127.068479790 | 0.624534270 | 31.226713495 | 1868.180800000 | 736259.429550612 | 2.202386316 | true |
| 1000000 | 2 | 16384 | SEQUENTIAL | 1 | 935.570100000 | 86.644570700 | 1.000000000 | 100.000000000 | 0.000000000 | 1068866.993504816 | NA | true |
| 1000000 | 2 | 16384 | MULTITHREADED | 2 | 952.868800000 | 144.855804759 | 0.981845664 | 49.092283219 | 970.167500000 | 1049462.423368254 | 1.036980019 | true |
| 1000000 | 2 | 16384 | PRODUCER_CONSUMER | 3 | 1239.020000000 | 118.885735035 | 0.755088780 | 25.169625995 | 2781.489900000 | 807089.473939081 | 1.486521373 | true |
| 1000000 | 2 | 16384 | FORK_JOIN | 2 | 1281.617500000 | 185.533821942 | 0.729991671 | 36.499583534 | 1627.664900000 | 780264.002325187 | 1.739757288 | true |
| 1000000 | 4 | 64 | SEQUENTIAL | 1 | 832.532200000 | 51.261159478 | 1.000000000 | 100.000000000 | 0.000000000 | 1201154.742122887 | NA | true |
| 1000000 | 4 | 64 | MULTITHREADED | 4 | 908.402100000 | 17.548284327 | 0.916479828 | 22.911995690 | 2801.076200000 | 1100834.090982396 | 1.121508654 | true |
| 1000000 | 4 | 64 | PRODUCER_CONSUMER | 5 | 1409.446700000 | 88.728903113 | 0.590680158 | 11.813603168 | 6214.701300000 | 709498.273329527 | 1.866204484 | true |
| 1000000 | 4 | 64 | FORK_JOIN | 4 | 1180.705100000 | 32.374227178 | 0.705114427 | 17.627860674 | 3890.288200000 | 846951.537687099 | 1.557612707 | true |
| 1000000 | 4 | 256 | SEQUENTIAL | 1 | 829.952600000 | 16.041609613 | 1.000000000 | 100.000000000 | 0.000000000 | 1204888.086379873 | NA | true |
| 1000000 | 4 | 256 | MULTITHREADED | 4 | 909.711100000 | 94.294253801 | 0.912325462 | 22.808136561 | 2808.891800000 | 1099250.080602512 | 1.128133422 | true |
| 1000000 | 4 | 256 | PRODUCER_CONSUMER | 5 | 1399.107000000 | 27.321836194 | 0.593201664 | 11.864033273 | 6165.582400000 | 714741.617331627 | 1.857209195 | true |
| 1000000 | 4 | 256 | FORK_JOIN | 4 | 1130.330100000 | 32.976431328 | 0.734256833 | 18.356420837 | 3691.367800000 | 884697.310989064 | 1.482561695 | true |
| 1000000 | 4 | 1024 | SEQUENTIAL | 1 | 832.276500000 | 4.677302955 | 1.000000000 | 100.000000000 | 0.000000000 | 1201523.772448219 | NA | true |
| 1000000 | 4 | 1024 | MULTITHREADED | 4 | 877.604800000 | 24.665263717 | 0.948349986 | 23.708749656 | 2678.142700000 | 1139465.053062609 | 1.072617373 | true |
| 1000000 | 4 | 1024 | PRODUCER_CONSUMER | 5 | 1385.369300000 | 35.742966665 | 0.600761472 | 12.015229441 | 6094.570000000 | 721829.190238300 | 1.830692684 | true |
| 1000000 | 4 | 1024 | FORK_JOIN | 4 | 1131.764600000 | 48.004507647 | 0.735379513 | 18.384487817 | 3694.781900000 | 883575.966238916 | 1.479789429 | true |
| 1000000 | 4 | 4096 | SEQUENTIAL | 1 | 831.410600000 | 26.937626509 | 1.000000000 | 100.000000000 | 0.000000000 | 1202775.139022764 | NA | true |
| 1000000 | 4 | 4096 | MULTITHREADED | 4 | 885.117700000 | 10.136416455 | 0.939322081 | 23.483052028 | 2709.060200000 | 1129793.246706059 | 1.086130086 | true |
| 1000000 | 4 | 4096 | PRODUCER_CONSUMER | 5 | 1396.883800000 | 34.108305405 | 0.595189521 | 11.903790423 | 6153.008400000 | 715879.159025253 | 1.850171383 | true |
| 1000000 | 4 | 4096 | FORK_JOIN | 4 | 1119.387700000 | 25.484450569 | 0.742736944 | 18.568423612 | 3646.140200000 | 893345.531668786 | 1.461828929 | true |
| 1000000 | 4 | 16384 | SEQUENTIAL | 1 | 831.171900000 | 9.875709415 | 1.000000000 | 100.000000000 | 0.000000000 | 1203120.557853315 | NA | true |
| 1000000 | 4 | 16384 | MULTITHREADED | 4 | 917.627000000 | 24.690311090 | 0.905784050 | 22.644601238 | 2839.336100000 | 1089767.410941483 | 1.138687878 | true |
| 1000000 | 4 | 16384 | PRODUCER_CONSUMER | 5 | 1379.591300000 | 111.919893479 | 0.602476907 | 12.049538149 | 6066.784600000 | 724852.353012084 | 1.824768318 | true |
| 1000000 | 4 | 16384 | FORK_JOIN | 4 | 1118.231000000 | 28.895360086 | 0.743291771 | 18.582294267 | 3641.752100000 | 894269.609767570 | 1.460488939 | true |
| 1000000 | 8 | 64 | SEQUENTIAL | 1 | 813.670700000 | 15.801247498 | 1.000000000 | 100.000000000 | 0.000000000 | 1228998.414223346 | NA | true |
| 1000000 | 8 | 64 | MULTITHREADED | 8 | 878.076700000 | 20.402208645 | 0.926651055 | 11.583138181 | 6210.942900000 | 1138852.676537255 | 1.090462711 | true |
| 1000000 | 8 | 64 | PRODUCER_CONSUMER | 9 | 1645.595400000 | 76.197935333 | 0.494453679 | 5.493929769 | 13996.687900000 | 607682.787640267 | 2.150238404 | true |
| 1000000 | 8 | 64 | FORK_JOIN | 8 | 1054.866100000 | 13.962689795 | 0.771349748 | 9.641871845 | 7625.258100000 | 947987.616627362 | 1.338775730 | true |
| 1000000 | 8 | 256 | SEQUENTIAL | 1 | 823.178100000 | 21.752886831 | 1.000000000 | 100.000000000 | 0.000000000 | 1214803.940969761 | NA | true |
| 1000000 | 8 | 256 | MULTITHREADED | 8 | 887.372600000 | 11.991476509 | 0.927657784 | 11.595722304 | 6275.802700000 | 1126922.332287474 | 1.089124265 | true |
| 1000000 | 8 | 256 | PRODUCER_CONSUMER | 9 | 1662.634900000 | 69.749139073 | 0.495104548 | 5.501161640 | 14140.536000000 | 601454.955624954 | 2.147247358 | true |
| 1000000 | 8 | 256 | FORK_JOIN | 8 | 1029.609700000 | 8.885413940 | 0.799504997 | 9.993812461 | 7413.699500000 | 971241.821051220 | 1.286598767 | true |
| 1000000 | 8 | 1024 | SEQUENTIAL | 1 | 798.341400000 | 17.335675756 | 1.000000000 | 100.000000000 | 0.000000000 | 1252596.946619579 | NA | true |
| 1000000 | 8 | 1024 | MULTITHREADED | 8 | 862.974300000 | 10.185636080 | 0.925104490 | 11.563806130 | 6105.453000000 | 1158783.059935852 | 1.092524541 | true |
| 1000000 | 8 | 1024 | PRODUCER_CONSUMER | 9 | 1627.994200000 | 26.895648783 | 0.490383442 | 5.448704916 | 13853.606400000 | 614252.802620550 | 2.169123135 | true |
| 1000000 | 8 | 1024 | FORK_JOIN | 8 | 1025.205300000 | 11.634994803 | 0.778713688 | 9.733921099 | 7403.301000000 | 975414.387732877 | 1.324764604 | true |
| 1000000 | 8 | 4096 | SEQUENTIAL | 1 | 837.791300000 | 14.210938393 | 1.000000000 | 100.000000000 | 0.000000000 | 1193614.686617061 | NA | true |
| 1000000 | 8 | 4096 | MULTITHREADED | 8 | 900.775400000 | 78.471855472 | 0.930077908 | 11.625973855 | 6368.411900000 | 1110154.651203841 | 1.085918568 | true |
| 1000000 | 8 | 4096 | PRODUCER_CONSUMER | 9 | 1711.297000000 | 79.206744263 | 0.489565108 | 5.439612307 | 14563.881700000 | 584352.102528082 | 2.172957886 | true |
| 1000000 | 8 | 4096 | FORK_JOIN | 8 | 1092.079300000 | 60.961585539 | 0.767152440 | 9.589405504 | 7898.843100000 | 915684.419620443 | 1.346882162 | true |
| 1000000 | 8 | 16384 | SEQUENTIAL | 1 | 839.805200000 | 30.938749692 | 1.000000000 | 100.000000000 | 0.000000000 | 1190752.331612140 | NA | true |
| 1000000 | 8 | 16384 | MULTITHREADED | 8 | 877.593100000 | 20.585245960 | 0.956941434 | 11.961767931 | 6180.939600000 | 1139480.244318238 | 1.051424034 | true |
| 1000000 | 8 | 16384 | PRODUCER_CONSUMER | 9 | 1669.304300000 | 61.624205054 | 0.503086945 | 5.589854941 | 14183.933500000 | 599051.952361232 | 2.111193986 | true |
| 1000000 | 8 | 16384 | FORK_JOIN | 8 | 1027.705500000 | 128.991394984 | 0.817165229 | 10.214565359 | 7381.838800000 | 973041.401452070 | 1.255705966 | true |

## 21. Fork/Join Granularity and Telemetry

| records | parallelism | threshold | mean_steals | actual_leaf_tasks_mean | predicted_leaves | predicted_total_tasks | average_leaf_size | leaves_per_worker |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1000 | 1 | 64 | 1.000000000 | 16.000000000 | 16 | 31 | 62.500000000 | 16.000000000 |
| 1000 | 1 | 256 | 0.800000000 | 4.000000000 | 4 | 7 | 250.000000000 | 4.000000000 |
| 1000 | 1 | 1024 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 1.000000000 |
| 1000 | 1 | 4096 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 1.000000000 |
| 1000 | 1 | 16384 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 1.000000000 |
| 1000 | 2 | 64 | 2.400000000 | 16.000000000 | 16 | 31 | 62.500000000 | 8.000000000 |
| 1000 | 2 | 256 | 2.000000000 | 4.000000000 | 4 | 7 | 250.000000000 | 2.000000000 |
| 1000 | 2 | 1024 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 0.500000000 |
| 1000 | 2 | 4096 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 0.500000000 |
| 1000 | 2 | 16384 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 0.500000000 |
| 1000 | 4 | 64 | 4.000000000 | 16.000000000 | 16 | 31 | 62.500000000 | 4.000000000 |
| 1000 | 4 | 256 | 2.200000000 | 4.000000000 | 4 | 7 | 250.000000000 | 1.000000000 |
| 1000 | 4 | 1024 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 0.250000000 |
| 1000 | 4 | 4096 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 0.250000000 |
| 1000 | 4 | 16384 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 0.250000000 |
| 1000 | 8 | 64 | 6.000000000 | 16.000000000 | 16 | 31 | 62.500000000 | 2.000000000 |
| 1000 | 8 | 256 | 2.200000000 | 4.000000000 | 4 | 7 | 250.000000000 | 0.500000000 |
| 1000 | 8 | 1024 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 0.125000000 |
| 1000 | 8 | 4096 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 0.125000000 |
| 1000 | 8 | 16384 | 1.000000000 | 1.000000000 | 1 | 1 | 1000.000000000 | 0.125000000 |
| 10000 | 1 | 64 | 0.800000000 | 256.000000000 | 256 | 511 | 39.062500000 | 256.000000000 |
| 10000 | 1 | 256 | 1.000000000 | 64.000000000 | 64 | 127 | 156.250000000 | 64.000000000 |
| 10000 | 1 | 1024 | 1.000000000 | 16.000000000 | 16 | 31 | 625.000000000 | 16.000000000 |
| 10000 | 1 | 4096 | 1.000000000 | 4.000000000 | 4 | 7 | 2500.000000000 | 4.000000000 |
| 10000 | 1 | 16384 | 1.000000000 | 1.000000000 | 1 | 1 | 10000.000000000 | 1.000000000 |
| 10000 | 2 | 64 | 2.400000000 | 256.000000000 | 256 | 511 | 39.062500000 | 128.000000000 |
| 10000 | 2 | 256 | 2.000000000 | 64.000000000 | 64 | 127 | 156.250000000 | 32.000000000 |
| 10000 | 2 | 1024 | 2.000000000 | 16.000000000 | 16 | 31 | 625.000000000 | 8.000000000 |
| 10000 | 2 | 4096 | 2.000000000 | 4.000000000 | 4 | 7 | 2500.000000000 | 2.000000000 |
| 10000 | 2 | 16384 | 1.000000000 | 1.000000000 | 1 | 1 | 10000.000000000 | 0.500000000 |
| 10000 | 4 | 64 | 8.800000000 | 256.000000000 | 256 | 511 | 39.062500000 | 64.000000000 |
| 10000 | 4 | 256 | 7.200000000 | 64.000000000 | 64 | 127 | 156.250000000 | 16.000000000 |
| 10000 | 4 | 1024 | 6.000000000 | 16.000000000 | 16 | 31 | 625.000000000 | 4.000000000 |
| 10000 | 4 | 4096 | 4.000000000 | 4.000000000 | 4 | 7 | 2500.000000000 | 1.000000000 |
| 10000 | 4 | 16384 | 1.000000000 | 1.000000000 | 1 | 1 | 10000.000000000 | 0.250000000 |
| 10000 | 8 | 64 | 16.200000000 | 256.000000000 | 256 | 511 | 39.062500000 | 32.000000000 |
| 10000 | 8 | 256 | 12.800000000 | 64.000000000 | 64 | 127 | 156.250000000 | 8.000000000 |
| 10000 | 8 | 1024 | 9.800000000 | 16.000000000 | 16 | 31 | 625.000000000 | 2.000000000 |
| 10000 | 8 | 4096 | 4.000000000 | 4.000000000 | 4 | 7 | 2500.000000000 | 0.500000000 |
| 10000 | 8 | 16384 | 1.000000000 | 1.000000000 | 1 | 1 | 10000.000000000 | 0.125000000 |
| 100000 | 1 | 64 | 1.000000000 | 2048.000000000 | 2048 | 4095 | 48.828125000 | 2048.000000000 |
| 100000 | 1 | 256 | 1.000000000 | 512.000000000 | 512 | 1023 | 195.312500000 | 512.000000000 |
| 100000 | 1 | 1024 | 1.000000000 | 128.000000000 | 128 | 255 | 781.250000000 | 128.000000000 |
| 100000 | 1 | 4096 | 1.000000000 | 32.000000000 | 32 | 63 | 3125.000000000 | 32.000000000 |
| 100000 | 1 | 16384 | 1.000000000 | 8.000000000 | 8 | 15 | 12500.000000000 | 8.000000000 |
| 100000 | 2 | 64 | 2.400000000 | 2048.000000000 | 2048 | 4095 | 48.828125000 | 1024.000000000 |
| 100000 | 2 | 256 | 2.200000000 | 512.000000000 | 512 | 1023 | 195.312500000 | 256.000000000 |
| 100000 | 2 | 1024 | 2.400000000 | 128.000000000 | 128 | 255 | 781.250000000 | 64.000000000 |
| 100000 | 2 | 4096 | 2.000000000 | 32.000000000 | 32 | 63 | 3125.000000000 | 16.000000000 |
| 100000 | 2 | 16384 | 2.000000000 | 8.000000000 | 8 | 15 | 12500.000000000 | 4.000000000 |
| 100000 | 4 | 64 | 8.400000000 | 2048.000000000 | 2048 | 4095 | 48.828125000 | 512.000000000 |
| 100000 | 4 | 256 | 7.200000000 | 512.000000000 | 512 | 1023 | 195.312500000 | 128.000000000 |
| 100000 | 4 | 1024 | 6.800000000 | 128.000000000 | 128 | 255 | 781.250000000 | 32.000000000 |
| 100000 | 4 | 4096 | 8.400000000 | 32.000000000 | 32 | 63 | 3125.000000000 | 8.000000000 |
| 100000 | 4 | 16384 | 5.200000000 | 8.000000000 | 8 | 15 | 12500.000000000 | 2.000000000 |
| 100000 | 8 | 64 | 29.600000000 | 2048.000000000 | 2048 | 4095 | 48.828125000 | 256.000000000 |
| 100000 | 8 | 256 | 23.400000000 | 512.000000000 | 512 | 1023 | 195.312500000 | 64.000000000 |
| 100000 | 8 | 1024 | 22.000000000 | 128.000000000 | 128 | 255 | 781.250000000 | 16.000000000 |
| 100000 | 8 | 4096 | 13.400000000 | 32.000000000 | 32 | 63 | 3125.000000000 | 4.000000000 |
| 100000 | 8 | 16384 | 8.000000000 | 8.000000000 | 8 | 15 | 12500.000000000 | 1.000000000 |
| 1000000 | 1 | 64 | 1.000000000 | 16384.000000000 | 16384 | 32767 | 61.035156250 | 16384.000000000 |
| 1000000 | 1 | 256 | 0.600000000 | 4096.000000000 | 4096 | 8191 | 244.140625000 | 4096.000000000 |
| 1000000 | 1 | 1024 | 1.000000000 | 1024.000000000 | 1024 | 2047 | 976.562500000 | 1024.000000000 |
| 1000000 | 1 | 4096 | 1.000000000 | 256.000000000 | 256 | 511 | 3906.250000000 | 256.000000000 |
| 1000000 | 1 | 16384 | 1.000000000 | 64.000000000 | 64 | 127 | 15625.000000000 | 64.000000000 |
| 1000000 | 2 | 64 | 2.200000000 | 16384.000000000 | 16384 | 32767 | 61.035156250 | 8192.000000000 |
| 1000000 | 2 | 256 | 2.000000000 | 4096.000000000 | 4096 | 8191 | 244.140625000 | 2048.000000000 |
| 1000000 | 2 | 1024 | 2.000000000 | 1024.000000000 | 1024 | 2047 | 976.562500000 | 512.000000000 |
| 1000000 | 2 | 4096 | 2.000000000 | 256.000000000 | 256 | 511 | 3906.250000000 | 128.000000000 |
| 1000000 | 2 | 16384 | 2.000000000 | 64.000000000 | 64 | 127 | 15625.000000000 | 32.000000000 |
| 1000000 | 4 | 64 | 8.600000000 | 16384.000000000 | 16384 | 32767 | 61.035156250 | 4096.000000000 |
| 1000000 | 4 | 256 | 9.600000000 | 4096.000000000 | 4096 | 8191 | 244.140625000 | 1024.000000000 |
| 1000000 | 4 | 1024 | 8.600000000 | 1024.000000000 | 1024 | 2047 | 976.562500000 | 256.000000000 |
| 1000000 | 4 | 4096 | 8.400000000 | 256.000000000 | 256 | 511 | 3906.250000000 | 64.000000000 |
| 1000000 | 4 | 16384 | 7.600000000 | 64.000000000 | 64 | 127 | 15625.000000000 | 16.000000000 |
| 1000000 | 8 | 64 | 35.200000000 | 16384.000000000 | 16384 | 32767 | 61.035156250 | 2048.000000000 |
| 1000000 | 8 | 256 | 23.600000000 | 4096.000000000 | 4096 | 8191 | 244.140625000 | 512.000000000 |
| 1000000 | 8 | 1024 | 20.600000000 | 1024.000000000 | 1024 | 2047 | 976.562500000 | 128.000000000 |
| 1000000 | 8 | 4096 | 24.600000000 | 256.000000000 | 256 | 511 | 3906.250000000 | 32.000000000 |
| 1000000 | 8 | 16384 | 14.200000000 | 64.000000000 | 64 | 127 | 15625.000000000 | 8.000000000 |

## 22. Amdahl and Karp-Flatt Analysis

| records | parallelism | threshold | speedup | amdahl_10 | amdahl_20 | amdahl_30 | karp_flatt |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1000 | 1 | 64 | 0.346081004 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000 | 1 | 256 | 0.340522037 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000 | 1 | 1024 | 0.321459179 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000 | 1 | 4096 | 0.330097087 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000 | 1 | 16384 | 0.360222679 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000 | 2 | 64 | 0.311683263 | 1.818181818 | 1.666666667 | 1.538461538 | 5.416770603 |
| 1000 | 2 | 256 | 0.310406005 | 1.818181818 | 1.666666667 | 1.538461538 | 5.443174324 |
| 1000 | 2 | 1024 | 0.324081686 | 1.818181818 | 1.666666667 | 1.538461538 | 5.171283612 |
| 1000 | 2 | 4096 | 0.393049437 | 1.818181818 | 1.666666667 | 1.538461538 | 4.088418431 |
| 1000 | 2 | 16384 | 0.342237477 | 1.818181818 | 1.666666667 | 1.538461538 | 4.843895349 |
| 1000 | 4 | 64 | 0.317800899 | 3.076923077 | 2.500000000 | 2.105263158 | 3.862165605 |
| 1000 | 4 | 256 | 0.263218875 | 3.076923077 | 2.500000000 | 2.105263158 | 4.732159530 |
| 1000 | 4 | 1024 | 0.313788186 | 3.076923077 | 2.500000000 | 2.105263158 | 3.915817497 |
| 1000 | 4 | 4096 | 0.373528825 | 3.076923077 | 2.500000000 | 2.105263158 | 3.236226079 |
| 1000 | 4 | 16384 | 0.349652113 | 3.076923077 | 2.500000000 | 2.105263158 | 3.479980774 |
| 1000 | 8 | 64 | 0.252064142 | 4.705882353 | 3.333333333 | 2.580645161 | 4.391136205 |
| 1000 | 8 | 256 | 0.236022400 | 4.705882353 | 3.333333333 | 2.580645161 | 4.699298265 |
| 1000 | 8 | 1024 | 0.386508794 | 4.705882353 | 3.333333333 | 2.580645161 | 2.814015145 |
| 1000 | 8 | 4096 | 0.462392044 | 4.705882353 | 3.333333333 | 2.580645161 | 2.328762250 |
| 1000 | 8 | 16384 | 0.318639917 | 4.705882353 | 3.333333333 | 2.580645161 | 3.443815717 |
| 10000 | 1 | 64 | 0.540081663 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 10000 | 1 | 256 | 0.377338082 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 10000 | 1 | 1024 | 0.480382344 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 10000 | 1 | 4096 | 0.498237717 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 10000 | 1 | 16384 | 0.512855746 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 10000 | 2 | 64 | 0.572884835 | 1.818181818 | 1.666666667 | 1.538461538 | 2.491103060 |
| 10000 | 2 | 256 | 0.600734115 | 1.818181818 | 1.666666667 | 1.538461538 | 2.329259901 |
| 10000 | 2 | 1024 | 0.676293452 | 1.818181818 | 1.666666667 | 1.538461538 | 1.957296119 |
| 10000 | 2 | 4096 | 0.623379838 | 1.818181818 | 1.666666667 | 1.538461538 | 2.208316787 |
| 10000 | 2 | 16384 | 0.516272862 | 1.818181818 | 1.666666667 | 1.538461538 | 2.873920456 |
| 10000 | 4 | 64 | 0.585310115 | 3.076923077 | 2.500000000 | 2.105263158 | 1.944661357 |
| 10000 | 4 | 256 | 0.627016129 | 3.076923077 | 2.500000000 | 2.105263158 | 1.793140407 |
| 10000 | 4 | 1024 | 0.652871204 | 3.076923077 | 2.500000000 | 2.105263158 | 1.708927568 |
| 10000 | 4 | 4096 | 0.621004010 | 3.076923077 | 2.500000000 | 2.105263158 | 1.813727413 |
| 10000 | 4 | 16384 | 0.517754877 | 3.076923077 | 2.500000000 | 2.105263158 | 2.241887864 |
| 10000 | 8 | 64 | 0.617518083 | 4.705882353 | 3.333333333 | 2.580645161 | 1.707869457 |
| 10000 | 8 | 256 | 0.662558543 | 4.705882353 | 3.333333333 | 2.580645161 | 1.582057817 |
| 10000 | 8 | 1024 | 0.670668527 | 4.705882353 | 3.333333333 | 2.580645161 | 1.561199476 |
| 10000 | 8 | 4096 | 0.673503747 | 4.705882353 | 3.333333333 | 2.580645161 | 1.554025981 |
| 10000 | 8 | 16384 | 0.497989123 | 4.705882353 | 3.333333333 | 2.580645161 | 2.152086843 |
| 100000 | 1 | 64 | 0.492625032 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 100000 | 1 | 256 | 0.509583828 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 100000 | 1 | 1024 | 0.528581181 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 100000 | 1 | 4096 | 0.493449021 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 100000 | 1 | 16384 | 0.540845040 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 100000 | 2 | 64 | 0.620279142 | 1.818181818 | 1.666666667 | 1.538461538 | 2.224354751 |
| 100000 | 2 | 256 | 0.619873059 | 1.818181818 | 1.666666667 | 1.538461538 | 2.226467050 |
| 100000 | 2 | 1024 | 0.526369082 | 1.818181818 | 1.666666667 | 1.538461538 | 2.799615270 |
| 100000 | 2 | 4096 | 0.559935392 | 1.818181818 | 1.666666667 | 1.538461538 | 2.571840659 |
| 100000 | 2 | 16384 | 0.609031544 | 1.818181818 | 1.666666667 | 1.538461538 | 2.283902158 |
| 100000 | 4 | 64 | 0.708582208 | 3.076923077 | 2.500000000 | 2.105263158 | 1.548358471 |
| 100000 | 4 | 256 | 0.737495999 | 3.076923077 | 2.500000000 | 2.105263158 | 1.474586078 |
| 100000 | 4 | 1024 | 0.718860656 | 3.076923077 | 2.500000000 | 2.105263158 | 1.521453574 |
| 100000 | 4 | 4096 | 0.727960213 | 3.076923077 | 2.500000000 | 2.105263158 | 1.498268601 |
| 100000 | 4 | 16384 | 0.741814991 | 3.076923077 | 2.500000000 | 2.105263158 | 1.464060019 |
| 100000 | 8 | 64 | 0.759353023 | 4.705882353 | 3.333333333 | 2.580645161 | 1.362183475 |
| 100000 | 8 | 256 | 0.770749010 | 4.705882353 | 3.333333333 | 2.580645161 | 1.339930545 |
| 100000 | 8 | 1024 | 0.772252086 | 4.705882353 | 3.333333333 | 2.580645161 | 1.337044515 |
| 100000 | 8 | 4096 | 0.765192244 | 4.705882353 | 3.333333333 | 2.580645161 | 1.350698434 |
| 100000 | 8 | 16384 | 0.800852371 | 4.705882353 | 3.333333333 | 2.580645161 | 1.284193815 |
| 1000000 | 1 | 64 | 0.507976406 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000000 | 1 | 256 | 0.532013597 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000000 | 1 | 1024 | 0.551951400 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000000 | 1 | 4096 | 0.548524167 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000000 | 1 | 16384 | 0.565252586 | 1.000000000 | 1.000000000 | 1.000000000 | NA |
| 1000000 | 2 | 64 | 0.634262339 | 1.818181818 | 1.666666667 | 1.538461538 | 2.153269359 |
| 1000000 | 2 | 256 | 0.641476004 | 1.818181818 | 1.666666667 | 1.538461538 | 2.117809530 |
| 1000000 | 2 | 1024 | 0.655549354 | 1.818181818 | 1.666666667 | 1.538461538 | 2.050876321 |
| 1000000 | 2 | 4096 | 0.624534270 | 1.818181818 | 1.666666667 | 1.538461538 | 2.202386316 |
| 1000000 | 2 | 16384 | 0.729991671 | 1.818181818 | 1.666666667 | 1.538461538 | 1.739757288 |
| 1000000 | 4 | 64 | 0.705114427 | 3.076923077 | 2.500000000 | 2.105263158 | 1.557612707 |
| 1000000 | 4 | 256 | 0.734256833 | 3.076923077 | 2.500000000 | 2.105263158 | 1.482561695 |
| 1000000 | 4 | 1024 | 0.735379513 | 3.076923077 | 2.500000000 | 2.105263158 | 1.479789429 |
| 1000000 | 4 | 4096 | 0.742736944 | 3.076923077 | 2.500000000 | 2.105263158 | 1.461828929 |
| 1000000 | 4 | 16384 | 0.743291771 | 3.076923077 | 2.500000000 | 2.105263158 | 1.460488939 |
| 1000000 | 8 | 64 | 0.771349748 | 4.705882353 | 3.333333333 | 2.580645161 | 1.338775730 |
| 1000000 | 8 | 256 | 0.799504997 | 4.705882353 | 3.333333333 | 2.580645161 | 1.286598767 |
| 1000000 | 8 | 1024 | 0.778713688 | 4.705882353 | 3.333333333 | 2.580645161 | 1.324764604 |
| 1000000 | 8 | 4096 | 0.767152440 | 4.705882353 | 3.333333333 | 2.580645161 | 1.346882162 |
| 1000000 | 8 | 16384 | 0.817165229 | 4.705882353 | 3.333333333 | 2.580645161 | 1.255705966 |

## 23. Selected Task Thresholds

| records | parallelism | threshold | median_ms | speedup |
| --- | --- | --- | --- | --- |
| 1000 | 1 | 1024 | 2.683700000 | 0.321459179 |
| 1000 | 2 | 16384 | 2.010300000 | 0.342237477 |
| 1000 | 4 | 16384 | 1.983400000 | 0.349652113 |
| 1000 | 8 | 4096 | 1.910500000 | 0.462392044 |
| 10000 | 1 | 16384 | 14.118200000 | 0.512855746 |
| 10000 | 2 | 4096 | 11.310600000 | 0.623379838 |
| 10000 | 4 | 1024 | 10.718500000 | 0.652871204 |
| 10000 | 8 | 4096 | 10.394300000 | 0.673503747 |
| 100000 | 1 | 16384 | 139.555500000 | 0.540845040 |
| 100000 | 2 | 64 | 123.327700000 | 0.620279142 |
| 100000 | 4 | 16384 | 102.000500000 | 0.741814991 |
| 100000 | 8 | 16384 | 92.283800000 | 0.800852371 |
| 1000000 | 1 | 16384 | 1462.899100000 | 0.565252586 |
| 1000000 | 2 | 256 | 1267.381000000 | 0.641476004 |
| 1000000 | 4 | 16384 | 1118.231000000 | 0.743291771 |
| 1000000 | 8 | 1024 | 1025.205300000 | 0.778713688 |

## 24. Independent Threshold Confirmation

| records | parallelism | tuning_threshold | tuning_median_ms | confirmation_selected_ms | confirmation_best_threshold | confirmation_best_ms | selected_to_best_ratio | within_5_percent | results_match |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1000 | 1 | 1024 | 2.683700000 | 5.563400000 | 8192 | 4.128800000 | 1.34746173222244 | False | True |
| 1000 | 2 | 16384 | 2.010300000 | 5.864300000 | 1024 | 3.824000000 | 1.53355125523013 | False | True |
| 1000 | 4 | 16384 | 1.983400000 | 5.143700000 | 1024 | 3.861600000 | 1.33201263724881 | False | True |
| 1000 | 8 | 4096 | 1.910500000 | 5.278100000 | 1024 | 3.304000000 | 1.59748789346247 | False | True |
| 10000 | 1 | 16384 | 14.118200000 | 22.806800000 | 8192 | 14.094300000 | 1.6181576949547 | False | True |
| 10000 | 2 | 4096 | 11.310600000 | 22.033900000 | 8192 | 11.730400000 | 1.87835879424402 | False | True |
| 10000 | 4 | 1024 | 10.718500000 | 19.699300000 | 8192 | 14.557000000 | 1.35325273064505 | False | True |
| 10000 | 8 | 4096 | 10.394300000 | 36.704500000 | 8192 | 11.862000000 | 3.09429269937616 | False | True |
| 100000 | 1 | 16384 | 139.555500000 | 136.806000000 | 16384 | 136.806000000 | 1 | True | True |
| 100000 | 2 | 64 | 123.327700000 | 126.393000000 | 64 | 126.393000000 | 1 | True | True |
| 100000 | 4 | 16384 | 102.000500000 | 105.642700000 | 1024 | 103.698500000 | 1.01874858363429 | True | True |
| 100000 | 8 | 16384 | 92.283800000 | 110.690900000 | 1024 | 94.332600000 | 1.17341088870656 | False | True |
| 1000000 | 1 | 16384 | 1462.899100000 | 1508.359700000 | 8192 | 1489.277100000 | 1.01281333070924 | True | True |
| 1000000 | 2 | 256 | 1267.381000000 | 1239.311200000 | 8192 | 1190.473400000 | 1.0410238481599 | True | True |
| 1000000 | 4 | 16384 | 1118.231000000 | 1222.468800000 | 8192 | 1098.383900000 | 1.11297042864521 | False | True |
| 1000000 | 8 | 1024 | 1025.205300000 | 1063.585900000 | 8192 | 1044.106500000 | 1.01865652593869 | True | True |

## 25. Controlled Work-Stealing Results

| Workload | Parallelism | Threshold | Median ms | Median steals | Median leaves | Median participating workers |
| --- | --- | --- | --- | --- | --- | --- |
| UNIFORM | 1 | 64 | 17.6092 | 1 | 2048 | 1 |
| UNIFORM | 1 | 512 | 17.4885 | 1 | 256 | 1 |
| UNIFORM | 1 | 4096 | 17.4671 | 1 | 32 | 1 |
| UNIFORM | 2 | 64 | 9.7484 | 2 | 2048 | 2 |
| UNIFORM | 2 | 512 | 9.5789 | 2 | 256 | 2 |
| UNIFORM | 2 | 4096 | 9.5645 | 2 | 32 | 2 |
| UNIFORM | 4 | 64 | 5.8805 | 5 | 2048 | 4 |
| UNIFORM | 4 | 512 | 5.8452 | 4 | 256 | 4 |
| UNIFORM | 4 | 4096 | 6.1711 | 5 | 32 | 4 |
| UNIFORM | 8 | 64 | 4.0621 | 25 | 2048 | 8 |
| UNIFORM | 8 | 512 | 3.9 | 18 | 256 | 8 |
| UNIFORM | 8 | 4096 | 6.0502 | 12 | 32 | 7 |
| SKEWED | 1 | 64 | 39.1578 | 1 | 2048 | 1 |
| SKEWED | 1 | 512 | 38.205 | 1 | 256 | 1 |
| SKEWED | 1 | 4096 | 37.6842 | 1 | 32 | 1 |
| SKEWED | 2 | 64 | 20.4912 | 2 | 2048 | 2 |
| SKEWED | 2 | 512 | 20.0083 | 2 | 256 | 2 |
| SKEWED | 2 | 4096 | 19.6589 | 2 | 32 | 2 |
| SKEWED | 4 | 64 | 10.9599 | 5 | 2048 | 4 |
| SKEWED | 4 | 512 | 10.5987 | 5 | 256 | 4 |
| SKEWED | 4 | 4096 | 10.5822 | 5 | 32 | 4 |
| SKEWED | 8 | 64 | 7.5238 | 29 | 2048 | 8 |
| SKEWED | 8 | 512 | 7.6973 | 25 | 256 | 8 |
| SKEWED | 8 | 4096 | 7.8211 | 15 | 32 | 8 |

## 26. Actual Performance Conclusions

- Faster Fork/Join configurations: 0
- Slower Fork/Join configurations: 80
- Equal at exported precision: 0
- Highest measured speedup: 0.817165229
- Dataset for highest speedup: 1000000
- Parallelism for highest speedup: 8
- Threshold for highest speedup: 16384
- Highest throughput: 1083613.808707487 records/s
- Confirmation groups within 5% of best: 6/16

No measured Fork/Join tuning configuration outperformed the sequential reference.

Task management, memory allocation, result aggregation and serial detection are potential contributors. Additional profiling is required to isolate the actual causes.

## 27. Security Scenario Evidence

### Normal Logins

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Fork/Join
Total Logs: 10
Valid Logs: 10
Successful Logins: 8
Failed Logins: 2
Invalid Logs: 0
Total Alerts: 0
----------------------------------------
SECURITY ALERTS
----------------------------------------
No suspicious activity detected.
----------------------------------------
Execution Time: 52.711 ms
========================================
```

### Brute Force

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Fork/Join
Total Logs: 6
Valid Logs: 6
Successful Logins: 0
Failed Logins: 6
Invalid Logs: 0
Total Alerts: 3
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.50 | Failed attempts: 6 | Repeated failed logins from one IP
2. [HIGH] TARGETED_ACCOUNT | Target: admin | Failed attempts: 6 | Repeated failed logins against an account
3. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.50 | admin | Failed attempts: 6 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 51.824 ms
========================================
```

### Distributed Attack

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Fork/Join
Total Logs: 5
Valid Logs: 5
Successful Logins: 0
Failed Logins: 5
Invalid Logs: 0
Total Alerts: 1
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] TARGETED_ACCOUNT | Target: root | Failed attempts: 5 | Repeated failed logins against an account
----------------------------------------
Execution Time: 51.630 ms
========================================
```

### Password Spraying

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Fork/Join
Total Logs: 5
Valid Logs: 5
Successful Logins: 0
Failed Logins: 5
Invalid Logs: 0
Total Alerts: 1
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.77 | Failed attempts: 5 | Repeated failed logins from one IP
----------------------------------------
Execution Time: 50.014 ms
========================================
```

### Invalid Records

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Fork/Join
Total Logs: 7
Valid Logs: 2
Successful Logins: 1
Failed Logins: 1
Invalid Logs: 5
Total Alerts: 0
----------------------------------------
SECURITY ALERTS
----------------------------------------
No suspicious activity detected.
----------------------------------------
Execution Time: 51.659 ms
========================================
```

### Threshold Boundary

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Fork/Join
Total Logs: 9
Valid Logs: 9
Successful Logins: 0
Failed Logins: 9
Invalid Logs: 0
Total Alerts: 3
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.20 | Failed attempts: 5 | Repeated failed logins from one IP
2. [HIGH] TARGETED_ACCOUNT | Target: user2 | Failed attempts: 5 | Repeated failed logins against an account
3. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.20 | user2 | Failed attempts: 5 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 59.961 ms
========================================
```

## 28. Experimental Environment

```text
Phase 5 Experimental Environment
Recorded: 2026-12-06 15:00:47


Name                      : Intel(R) Core(TM) i5-8350U CPU 
                            @ 1.70GHz
NumberOfCores             : 4
NumberOfLogicalProcessors : 8






RAM_GB : 7.86






Caption        : Microsoft Windows 11 Pro
Version        : 10.0.26300
OSArchitecture : 64-bit




java : openjdk version "17.0.21.1" 2026-11-17
At line:1 char:18
+ $environment += (java -version 2>&1 | Out-String)
+                  ~~~~~~~~~~~~~~~~~~
    + CategoryInfo          : NotSpecified: (openjdk versi 
   on "17.0.21.1" 2026-11-17:String) [], RemoteException
    + FullyQualifiedErrorId : NativeCommandError
 
OpenJDK Runtime Environment Temurin-17.0.21.1+2 (build 
17.0.21.1+2)
OpenJDK 64-Bit Server VM Temurin-17.0.21.1+2 (build 
17.0.21.1+2, mixed mode, sharing)

Apache Maven 3.10.2 (61b8bc355f4c4325463c22aa9afe4e7811a290f8)
Maven home: C:\maven
Java version: 17.0.21.1, vendor: Eclipse Adoptium, runtime: C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot
Default locale: en_US, platform encoding: Cp1252, time zone: Europe/Minsk
OS name: "windows 11", version: "10.0", arch: "amd64", family: "windows"

Python 3.15.2

Tuning dataset seed: 42
Confirmation dataset seed: 99
Pipeline queue capacity: 128
Failure detection threshold: 5
Benchmark heap: -Xms512m -Xmx2g
```

## 29. Actual Performance Graphs

### actual leaf tasks mean 1000

![actual leaf tasks mean 1000](../results/phase-05/graphs/actual_leaf_tasks_mean-1000.png)

Figure generated from the actual recorded experiment data.

### actual leaf tasks mean 10000

![actual leaf tasks mean 10000](../results/phase-05/graphs/actual_leaf_tasks_mean-10000.png)

Figure generated from the actual recorded experiment data.

### actual leaf tasks mean 100000

![actual leaf tasks mean 100000](../results/phase-05/graphs/actual_leaf_tasks_mean-100000.png)

Figure generated from the actual recorded experiment data.

### actual leaf tasks mean 1000000

![actual leaf tasks mean 1000000](../results/phase-05/graphs/actual_leaf_tasks_mean-1000000.png)

Figure generated from the actual recorded experiment data.

### amdahl 1000

![amdahl 1000](../results/phase-05/graphs/amdahl-1000.png)

Figure generated from the actual recorded experiment data.

### amdahl 10000

![amdahl 10000](../results/phase-05/graphs/amdahl-10000.png)

Figure generated from the actual recorded experiment data.

### amdahl 100000

![amdahl 100000](../results/phase-05/graphs/amdahl-100000.png)

Figure generated from the actual recorded experiment data.

### amdahl 1000000

![amdahl 1000000](../results/phase-05/graphs/amdahl-1000000.png)

Figure generated from the actual recorded experiment data.

### efficiency percent 1000

![efficiency percent 1000](../results/phase-05/graphs/efficiency_percent-1000.png)

Figure generated from the actual recorded experiment data.

### efficiency percent 10000

![efficiency percent 10000](../results/phase-05/graphs/efficiency_percent-10000.png)

Figure generated from the actual recorded experiment data.

### efficiency percent 100000

![efficiency percent 100000](../results/phase-05/graphs/efficiency_percent-100000.png)

Figure generated from the actual recorded experiment data.

### efficiency percent 1000000

![efficiency percent 1000000](../results/phase-05/graphs/efficiency_percent-1000000.png)

Figure generated from the actual recorded experiment data.

### four mode efficiency percent 1000

![four mode efficiency percent 1000](../results/phase-05/graphs/four-mode-efficiency_percent-1000.png)

Figure generated from the actual recorded experiment data.

### four mode efficiency percent 10000

![four mode efficiency percent 10000](../results/phase-05/graphs/four-mode-efficiency_percent-10000.png)

Figure generated from the actual recorded experiment data.

### four mode efficiency percent 100000

![four mode efficiency percent 100000](../results/phase-05/graphs/four-mode-efficiency_percent-100000.png)

Figure generated from the actual recorded experiment data.

### four mode efficiency percent 1000000

![four mode efficiency percent 1000000](../results/phase-05/graphs/four-mode-efficiency_percent-1000000.png)

Figure generated from the actual recorded experiment data.

### four mode median ms 1000

![four mode median ms 1000](../results/phase-05/graphs/four-mode-median_ms-1000.png)

Figure generated from the actual recorded experiment data.

### four mode median ms 10000

![four mode median ms 10000](../results/phase-05/graphs/four-mode-median_ms-10000.png)

Figure generated from the actual recorded experiment data.

### four mode median ms 100000

![four mode median ms 100000](../results/phase-05/graphs/four-mode-median_ms-100000.png)

Figure generated from the actual recorded experiment data.

### four mode median ms 1000000

![four mode median ms 1000000](../results/phase-05/graphs/four-mode-median_ms-1000000.png)

Figure generated from the actual recorded experiment data.

### four mode speedup 1000

![four mode speedup 1000](../results/phase-05/graphs/four-mode-speedup-1000.png)

Figure generated from the actual recorded experiment data.

### four mode speedup 10000

![four mode speedup 10000](../results/phase-05/graphs/four-mode-speedup-10000.png)

Figure generated from the actual recorded experiment data.

### four mode speedup 100000

![four mode speedup 100000](../results/phase-05/graphs/four-mode-speedup-100000.png)

Figure generated from the actual recorded experiment data.

### four mode speedup 1000000

![four mode speedup 1000000](../results/phase-05/graphs/four-mode-speedup-1000000.png)

Figure generated from the actual recorded experiment data.

### four mode throughput 1000

![four mode throughput 1000](../results/phase-05/graphs/four-mode-throughput-1000.png)

Figure generated from the actual recorded experiment data.

### four mode throughput 10000

![four mode throughput 10000](../results/phase-05/graphs/four-mode-throughput-10000.png)

Figure generated from the actual recorded experiment data.

### four mode throughput 100000

![four mode throughput 100000](../results/phase-05/graphs/four-mode-throughput-100000.png)

Figure generated from the actual recorded experiment data.

### four mode throughput 1000000

![four mode throughput 1000000](../results/phase-05/graphs/four-mode-throughput-1000000.png)

Figure generated from the actual recorded experiment data.

### karp flatt 1000

![karp flatt 1000](../results/phase-05/graphs/karp_flatt-1000.png)

Figure generated from the actual recorded experiment data.

### karp flatt 10000

![karp flatt 10000](../results/phase-05/graphs/karp_flatt-10000.png)

Figure generated from the actual recorded experiment data.

### karp flatt 100000

![karp flatt 100000](../results/phase-05/graphs/karp_flatt-100000.png)

Figure generated from the actual recorded experiment data.

### karp flatt 1000000

![karp flatt 1000000](../results/phase-05/graphs/karp_flatt-1000000.png)

Figure generated from the actual recorded experiment data.

### mean steals 1000

![mean steals 1000](../results/phase-05/graphs/mean_steals-1000.png)

Figure generated from the actual recorded experiment data.

### mean steals 10000

![mean steals 10000](../results/phase-05/graphs/mean_steals-10000.png)

Figure generated from the actual recorded experiment data.

### mean steals 100000

![mean steals 100000](../results/phase-05/graphs/mean_steals-100000.png)

Figure generated from the actual recorded experiment data.

### mean steals 1000000

![mean steals 1000000](../results/phase-05/graphs/mean_steals-1000000.png)

Figure generated from the actual recorded experiment data.

### median ms 1000

![median ms 1000](../results/phase-05/graphs/median_ms-1000.png)

Figure generated from the actual recorded experiment data.

### median ms 10000

![median ms 10000](../results/phase-05/graphs/median_ms-10000.png)

Figure generated from the actual recorded experiment data.

### median ms 100000

![median ms 100000](../results/phase-05/graphs/median_ms-100000.png)

Figure generated from the actual recorded experiment data.

### median ms 1000000

![median ms 1000000](../results/phase-05/graphs/median_ms-1000000.png)

Figure generated from the actual recorded experiment data.

### overhead ms 1000

![overhead ms 1000](../results/phase-05/graphs/overhead_ms-1000.png)

Figure generated from the actual recorded experiment data.

### overhead ms 10000

![overhead ms 10000](../results/phase-05/graphs/overhead_ms-10000.png)

Figure generated from the actual recorded experiment data.

### overhead ms 100000

![overhead ms 100000](../results/phase-05/graphs/overhead_ms-100000.png)

Figure generated from the actual recorded experiment data.

### overhead ms 1000000

![overhead ms 1000000](../results/phase-05/graphs/overhead_ms-1000000.png)

Figure generated from the actual recorded experiment data.

### selected thresholds

![selected thresholds](../results/phase-05/graphs/selected-thresholds.png)

Figure generated from the actual recorded experiment data.

### speedup 1000

![speedup 1000](../results/phase-05/graphs/speedup-1000.png)

Figure generated from the actual recorded experiment data.

### speedup 10000

![speedup 10000](../results/phase-05/graphs/speedup-10000.png)

Figure generated from the actual recorded experiment data.

### speedup 100000

![speedup 100000](../results/phase-05/graphs/speedup-100000.png)

Figure generated from the actual recorded experiment data.

### speedup 1000000

![speedup 1000000](../results/phase-05/graphs/speedup-1000000.png)

Figure generated from the actual recorded experiment data.

### stealing skewed participating workers

![stealing skewed participating workers](../results/phase-05/graphs/stealing-skewed-participating_workers.png)

Figure generated from the actual recorded experiment data.

### stealing skewed steals

![stealing skewed steals](../results/phase-05/graphs/stealing-skewed-steals.png)

Figure generated from the actual recorded experiment data.

### stealing skewed time ms

![stealing skewed time ms](../results/phase-05/graphs/stealing-skewed-time_ms.png)

Figure generated from the actual recorded experiment data.

### stealing uniform participating workers

![stealing uniform participating workers](../results/phase-05/graphs/stealing-uniform-participating_workers.png)

Figure generated from the actual recorded experiment data.

### stealing uniform steals

![stealing uniform steals](../results/phase-05/graphs/stealing-uniform-steals.png)

Figure generated from the actual recorded experiment data.

### stealing uniform time ms

![stealing uniform time ms](../results/phase-05/graphs/stealing-uniform-time_ms.png)

Figure generated from the actual recorded experiment data.

### threshold confirmation

![threshold confirmation](../results/phase-05/graphs/threshold-confirmation.png)

Figure generated from the actual recorded experiment data.

### throughput 1000

![throughput 1000](../results/phase-05/graphs/throughput-1000.png)

Figure generated from the actual recorded experiment data.

### throughput 10000

![throughput 10000](../results/phase-05/graphs/throughput-10000.png)

Figure generated from the actual recorded experiment data.

### throughput 100000

![throughput 100000](../results/phase-05/graphs/throughput-100000.png)

Figure generated from the actual recorded experiment data.

### throughput 1000000

![throughput 1000000](../results/phase-05/graphs/throughput-1000000.png)

Figure generated from the actual recorded experiment data.

<!-- PHASE5-ACTUAL-END -->
