# Phase 4 â€” Race Conditions, Synchronization and Performance Analysis

## Contributor Information

- Contributor: Mahnoor Fatima
- GitHub: mahnuorf
- Branch: mahnoor/phase-4-synchronization
- Project: Distributed Security Log Analyzer (DSLA)
- Course: Parallel and Distributed Computing Lab
- Programming Language: Java 17

## 1. Introduction

Phase 4 extends the existing sequential and
multithreaded security log analysis implementations
with synchronization and producer-consumer processing.

The phase investigates how concurrent access to
shared resources can produce incorrect results and
how thread-safe synchronization techniques prevent
these problems.

## 2. Problem Statement

Multiple threads may simultaneously update shared
authentication counters and failure maps.

Without appropriate synchronization, these operations
can cause lost updates, inconsistent statistics and
incorrect security detection results.

A producer-consumer architecture also requires safe
communication between workers through a shared buffer.

## 3. Objectives

- Demonstrate race conditions.
- Demonstrate unsafe shared counter updates.
- Implement synchronized methods.
- Implement synchronized blocks.
- Implement ReentrantLock.
- Implement AtomicInteger.
- Demonstrate ConcurrentHashMap.
- Develop thread-safe concurrent analysis results.
- Integrate producer-consumer security analysis.
- Validate security detection correctness.
- Measure synchronization performance.
- Evaluate consumer counts and queue capacities.
- Calculate speedup, efficiency and throughput.
- Export actual benchmark measurements.
- Generate performance graphs.
- Preserve previous project functionality.

## 4. Individual Contributions

### Muhammad Arqam

- Producer-consumer architecture
- Bounded shared buffer
- Producer and consumer workers
- Queue message management
- Worker lifecycle and termination
- Producer-consumer analyzer
- Core producer-consumer automated tests

### Mahnoor Fatima

- Race condition demonstrations
- Synchronization techniques
- Concurrent failure maps
- Shared concurrent analysis result
- Synchronization performance benchmarking
- Producer-consumer performance benchmarking
- Queue capacity experiments
- Result consistency validation
- Report generation
- Performance visualization
- Application integration
- Regression corrections
- Documentation

## 5. Synchronization Components

| Component | Purpose |
|---|---|
| Counter | Common counter interface |
| UnsafeCounter | Demonstrate unprotected updates |
| SynchronizedMethodCounter | Protect methods using synchronization |
| SynchronizedBlockCounter | Protect selected critical sections |
| LockCounter | Explicit ReentrantLock implementation |
| AtomicCounter | Atomic integer operations |
| ConcurrentFailureMap | Concurrent map aggregation |
| CounterMode | Select synchronization techniques |
| RaceConditionDemo | Demonstrate lost updates |
| ConcurrentAnalysisResult | Shared thread-safe analysis accumulator |

## 6. Race Conditions

A race condition occurs when the outcome of a shared
operation depends on the execution order of threads.

The unsafe counter uses an ordinary integer increment.

The deterministic race demonstration intentionally
causes two workers to read the same old value before
writing their updated values.

The uncontrolled unsafe counter may lose updates,
although a loss is not guaranteed in every execution.

Actual execution evidence:

[Race Demonstration](../results/phase-04/race-demonstration.txt)

## 7. Synchronization Techniques

### Synchronized Methods

Java synchronized methods protect the counter
using its object monitor.

### Synchronized Blocks

Synchronized blocks protect selected critical sections
using a private monitor.

### ReentrantLock

ReentrantLock provides explicit lock acquisition
and release.

The lock is released inside a finally block.

### Atomic Variables

AtomicInteger supports atomic increment operations
without manually managing a lock.

### ConcurrentHashMap

ConcurrentHashMap supports concurrent access and
atomic per-key failure-count updates.

## 8. Shared Concurrent Result

ConcurrentAnalysisResult provides shared statistics
for producer-consumer workers.

Its design uses concurrent counters, failure maps
and indexed authentication records.

Record ordering is restored for final security
detection.

The existing sequential detection engine remains
responsible for established detection semantics.

See:

[Shared Interface](phase-4-concurrent-interface.md)

## 9. Producer-Consumer Architecture

```mermaid
flowchart TD
    A[Authentication CSV] --> B[LogReader]
    B --> C[Producer]
    C --> D[Bounded Queue]
    D --> E[Consumer 1]
    D --> F[Consumer 2]
    D --> G[Consumer N]
    E --> H[Concurrent Analysis Result]
    F --> H
    G --> H
    H --> I[Ordered Records]
    I --> J[Final Security Detection]
    J --> K[AnalysisResult]
    K --> L[ResultValidator]
    L --> M[Performance Metrics]
    M --> N[Benchmark Reports]
    N --> O[Performance Graphs]
```

The producer supplies authentication records.

Consumers retrieve and process records concurrently.

A bounded queue coordinates communication between
the producer and consumer workers.

## 10. Synchronization Benchmark Methodology

Each configuration uses 800,000 attempted increments.

- Synchronization techniques: 5
- Worker counts: 1, 2, 4 and 8
- Warm-up runs: 2
- Measured runs: 5
- Configurations: 20
- Exported measured trials: 100

The total workload remains fixed across worker counts.

Unsafe counter measurements are excluded from
correctness-qualified speedup and efficiency.

## 11. Producer-Consumer Benchmark Methodology

The experiment compares:

1. Sequential analysis
2. Phase 3 multithreaded analysis
3. Phase 4 producer-consumer analysis

Dataset sizes:

- 1,000 records
- 10,000 records
- 100,000 records
- 1,000,000 records

Consumer counts:

- 1
- 2
- 4
- 8

Queue capacities:

- 16
- 128
- 1024
- 8192

The experiment uses two warm-up runs and five
measured runs for each configuration.

The expected complete experiment contains 64
configurations and 320 measured triplets.

All measured security results are compared with
the sequential reference.

Input file reading and report generation are excluded
from analysis timing.

Thread creation, queue processing, synchronization,
joining, aggregation and final detection are included.

## 12. Performance Metrics

### Speedup

Speedup = Sequential median time / Pipeline median time

### Consumer Efficiency

Consumer efficiency = Speedup / Consumer count Ã— 100

### Worker Efficiency

Worker efficiency = Speedup / (Consumer count + 1) Ã— 100

The additional worker represents the producer.

### Throughput

Throughput = Processed records / Execution time in seconds

### Standard Deviation

Standard deviation measures variation among repeated
execution-time measurements.

The efficiency values are theoretical performance
metrics rather than measured CPU utilization.

## 13. Result Consistency Validation

Sequential and producer-consumer analysis results
are compared using:

- Total authentication records
- Successful logins
- Failed logins
- Invalid records
- Failure maps by IP
- Failure maps by username
- Suspicious targets
- Complete security alerts

The benchmark stops when result inconsistency
is detected.

## 14. Integration Bug and Regression Correction

During pipeline benchmarking, a logical error was
identified in the producer-consumer finalization code.

The failure threshold was incorrectly supplied as
the invalid-record count to SequentialAnalyzer.

For a threshold of five, this incorrectly introduced
five additional invalid records.

The implementation was corrected by supplying the
failure threshold to the SequentialAnalyzer
constructor instead.

The existing custom-threshold test was also corrected
to use the proper sequential analyzer interface.

Additional regression assertions verify total records,
failed records and invalid records.

Additional integration tests verify custom thresholds
and prevent the accounting error from recurring.

Previously affected security validation reports were
regenerated using the corrected implementation.

## 15. Execution Instructions

Build the complete application:

```powershell
mvn -f java/pom.xml clean package
```

Run race condition demonstrations:

```powershell
java -cp java/target/classes com.dsla.app.Main race 8 100000
```

Run synchronization benchmarking:

```powershell
java -cp java/target/classes com.dsla.app.Main sync-benchmark results/phase-04/synchronization 800000 2 5
```

Execute producer-consumer analysis:

```powershell
java -cp java/target/classes com.dsla.app.Main producer-consumer datasets/sample/auth_sample.csv 4 128
```

Execute pipeline benchmarking:

```powershell
java -cp java/target/classes com.dsla.app.Main pipeline-benchmark results/phase-04/example 2 5 "1,2,4,8" "16,128,1024,8192" datasets/generated/auth_10000.csv
```

Run regression tests:

```powershell
mvn -f java/pom.xml clean test
```

Combine benchmark reports:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/combine_phase4_results.ps1
```

Generate performance graphs:

```powershell
py scripts/plot_phase4.py
```

## 16. Actual Evidence and Results

- [Race Demonstration](../results/phase-04/race-demonstration.txt)
- [Synchronization Summary](../results/phase-04/synchronization/synchronization-summary.csv)
- [Synchronization Raw Results](../results/phase-04/synchronization/synchronization-raw.csv)
- [Synchronization Report](../results/phase-04/synchronization/synchronization-report.md)
- [Pipeline Summary](../results/phase-04/pipeline-summary.csv)
- [Pipeline Raw Results](../results/phase-04/pipeline-raw.csv)
- [Best Pipeline Configurations](../results/phase-04/pipeline-best-configurations.csv)
- [Automated Test Results](../results/phase-04/test-results.txt)
- [Experimental Environment](../results/phase-04/environment.txt)

### Dataset-Specific Pipeline Reports

- [1,000 Records](../results/phase-04/pipeline/1000/pipeline-report.md)
- [10,000 Records](../results/phase-04/pipeline/10000/pipeline-report.md)
- [100,000 Records](../results/phase-04/pipeline/100000/pipeline-report.md)
- [1,000,000 Records](../results/phase-04/pipeline/1000000/pipeline-report.md)

## 17. Limitations

- Unsafe counters intentionally lack synchronization.
- Shared updates introduce synchronization overhead.
- Queue operations introduce coordination costs.
- Larger queues do not guarantee higher throughput.
- Additional consumers do not guarantee speedup.
- Final security detection remains sequential.
- Snapshot creation consumes additional memory.
- Performance depends on hardware and JVM behavior.
- Timing experiments use preloaded records.

## 18. Conclusion

Phase 4 introduces thread-safe shared data processing
and producer-consumer coordination into the
Distributed Security Log Analyzer.

The phase evaluates correctness and performance
rather than assuming that parallel processing is
automatically faster.code docs/phase-04-synchronization.md

Actual numerical results and conclusions are included
in the following generated documentation sectionscode docs/phase-04-synchronization.md.

<!-- ACTUAL-PHASE4-RESULTS-START -->

## 19. Verified Automated Testing

```text
[INFO] Tests run: 241, Failures: 0, Errors: 0, Skipped: 0
```

## 20. Actual Synchronization Results

| Mode | Threads | Median ms | Mean ms | Correct runs | Lost updates | Attempted ops/s | Speedup | Efficiency % |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| UNSAFE | 1 | 1.232500 | 1.254300 | 5/5 | 0 | 649087221.095 | NA | NA |
| UNSAFE | 2 | 1.018200 | 1.000260 | 0/5 | 1875651 | 785700255.353 | NA | NA |
| UNSAFE | 4 | 0.766600 | 0.887100 | 0/5 | 2395410 | 1043569006.001 | NA | NA |
| UNSAFE | 8 | 0.778100 | 0.789260 | 0/5 | 2720336 | 1028145482.586 | NA | NA |
| SYNCHRONIZED_METHOD | 1 | 15.040300 | 15.080820 | 5/5 | 0 | 53190428.382 | 0.997301 | 99.730059 |
| SYNCHRONIZED_METHOD | 2 | 15.715800 | 16.921200 | 5/5 | 0 | 50904185.597 | 0.970247 | 48.512325 |
| SYNCHRONIZED_METHOD | 4 | 21.560500 | 21.771360 | 5/5 | 0 | 37104890.888 | 0.706927 | 17.673175 |
| SYNCHRONIZED_METHOD | 8 | 24.240400 | 23.345680 | 5/5 | 0 | 33002755.730 | 0.621326 | 7.766580 |
| SYNCHRONIZED_BLOCK | 1 | 15.210700 | 15.122180 | 5/5 | 0 | 52594555.149 | 1.003951 | 100.395117 |
| SYNCHRONIZED_BLOCK | 2 | 19.494100 | 20.698520 | 5/5 | 0 | 41038057.669 | 0.769012 | 38.450608 |
| SYNCHRONIZED_BLOCK | 4 | 27.309800 | 25.438500 | 5/5 | 0 | 29293513.684 | 0.549327 | 13.733165 |
| SYNCHRONIZED_BLOCK | 8 | 27.964200 | 26.020840 | 5/5 | 0 | 28608005.950 | 0.537208 | 6.715104 |
| REENTRANT_LOCK | 1 | 13.899800 | 13.905620 | 5/5 | 0 | 57554784.961 | 1.000187 | 100.018705 |
| REENTRANT_LOCK | 2 | 28.496100 | 28.228620 | 5/5 | 0 | 28074017.146 | 0.490014 | 24.500721 |
| REENTRANT_LOCK | 4 | 19.846900 | 19.920440 | 5/5 | 0 | 40308562.042 | 0.700578 | 17.514448 |
| REENTRANT_LOCK | 8 | 20.051700 | 19.928800 | 5/5 | 0 | 39896866.600 | 0.687214 | 8.590169 |
| ATOMIC | 1 | 6.081200 | 6.076840 | 5/5 | 0 | 131552982.964 | 0.996662 | 99.666184 |
| ATOMIC | 2 | 22.956100 | 19.703900 | 5/5 | 0 | 34849125.069 | 0.266361 | 13.318029 |
| ATOMIC | 4 | 23.374200 | 21.002880 | 5/5 | 0 | 34225770.294 | 0.261767 | 6.544181 |
| ATOMIC | 8 | 19.835300 | 18.538260 | 5/5 | 0 | 40332135.133 | 0.307306 | 3.841321 |

### Synchronization Observations

- Total configurations: 20
- Protected configurations: 16
- Incorrect protected configurations: 0
- Total observed unsafe lost updates: 6991397
- Lowest protected median time: 6.081200 ms
- Technique: ATOMIC
- Threads: 1

Unsafe counter timing is not treated as correctness-qualified speedup.

## 21. Actual Producer-Consumer Results

| Records | Consumers | Capacity | Sequential ms | Phase 3 ms | Pipeline ms | Speedup | Consumer efficiency % | Worker efficiency % | Throughput | Match |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| 1000 | 1 | 16 | 2.306400 | 3.511000 | 5.025300 | 0.458958 | 45.895767 | 22.947884 | 198993.095 | true |
| 1000 | 1 | 128 | 1.495300 | 3.676800 | 3.831700 | 0.390245 | 39.024454 | 19.512227 | 260980.766 | true |
| 1000 | 1 | 1024 | 1.533700 | 3.410600 | 4.832300 | 0.317385 | 31.738510 | 15.869255 | 206940.794 | true |
| 1000 | 1 | 8192 | 1.337000 | 2.478700 | 3.877400 | 0.344819 | 34.481869 | 17.240935 | 257904.782 | true |
| 1000 | 2 | 16 | 1.864200 | 3.232500 | 7.540200 | 0.247235 | 12.361741 | 8.241161 | 132622.477 | true |
| 1000 | 2 | 128 | 1.773200 | 3.001900 | 4.952900 | 0.358012 | 17.900624 | 11.933749 | 201901.916 | true |
| 1000 | 2 | 1024 | 1.607900 | 2.948500 | 3.837600 | 0.418986 | 20.949291 | 13.966194 | 260579.529 | true |
| 1000 | 2 | 8192 | 1.161000 | 2.748400 | 3.320000 | 0.349699 | 17.484940 | 11.656627 | 301204.819 | true |
| 1000 | 4 | 16 | 1.566100 | 3.523500 | 9.565000 | 0.163732 | 4.093309 | 3.274647 | 104547.831 | true |
| 1000 | 4 | 128 | 1.747500 | 3.061500 | 4.523300 | 0.386333 | 9.658325 | 7.726660 | 221077.532 | true |
| 1000 | 4 | 1024 | 1.451900 | 2.766700 | 3.539300 | 0.410222 | 10.255559 | 8.204447 | 282541.746 | true |
| 1000 | 4 | 8192 | 1.285100 | 2.758500 | 3.240900 | 0.396526 | 9.913141 | 7.930513 | 308556.265 | true |
| 1000 | 8 | 16 | 1.187600 | 3.046600 | 12.466200 | 0.095266 | 1.190820 | 1.058507 | 80216.907 | true |
| 1000 | 8 | 128 | 0.752800 | 2.593200 | 3.810700 | 0.197549 | 2.469363 | 2.194989 | 262418.978 | true |
| 1000 | 8 | 1024 | 0.785500 | 2.168400 | 3.432700 | 0.228829 | 2.860358 | 2.542540 | 291315.874 | true |
| 1000 | 8 | 8192 | 0.782900 | 2.469600 | 2.822300 | 0.277398 | 3.467473 | 3.082199 | 354320.944 | true |
| 10000 | 1 | 16 | 12.248700 | 16.617400 | 25.842700 | 0.473971 | 47.397137 | 23.698569 | 386956.471 | true |
| 10000 | 1 | 128 | 15.601700 | 24.967000 | 27.148400 | 0.574682 | 57.468212 | 28.734106 | 368345.833 | true |
| 10000 | 1 | 1024 | 7.844600 | 9.803800 | 11.831600 | 0.663021 | 66.302106 | 33.151053 | 845194.226 | true |
| 10000 | 1 | 8192 | 8.147100 | 10.345500 | 12.163500 | 0.669799 | 66.979899 | 33.489949 | 822131.788 | true |
| 10000 | 2 | 16 | 7.054500 | 8.201400 | 28.686300 | 0.245919 | 12.295939 | 8.197293 | 348598.460 | true |
| 10000 | 2 | 128 | 7.170900 | 8.629100 | 12.145100 | 0.590436 | 29.521782 | 19.681188 | 823377.329 | true |
| 10000 | 2 | 1024 | 7.070600 | 8.858600 | 10.583100 | 0.668103 | 33.405146 | 22.270097 | 944902.722 | true |
| 10000 | 2 | 8192 | 7.747600 | 8.949500 | 12.533500 | 0.618151 | 30.907568 | 20.605045 | 797861.731 | true |
| 10000 | 4 | 16 | 6.846100 | 8.244700 | 37.532100 | 0.182407 | 4.560163 | 3.648131 | 266438.595 | true |
| 10000 | 4 | 128 | 7.055500 | 8.637500 | 15.190700 | 0.464462 | 11.611545 | 9.289236 | 658297.511 | true |
| 10000 | 4 | 1024 | 7.310500 | 8.945600 | 11.214200 | 0.651897 | 16.297418 | 13.037934 | 891726.561 | true |
| 10000 | 4 | 8192 | 7.508600 | 8.688400 | 10.753600 | 0.698241 | 17.456015 | 13.964812 | 929921.143 | true |
| 10000 | 8 | 16 | 8.230200 | 9.807000 | 68.753900 | 0.119705 | 1.496315 | 1.330058 | 145446.295 | true |
| 10000 | 8 | 128 | 6.972600 | 8.517200 | 16.528900 | 0.421843 | 5.273037 | 4.687144 | 605000.938 | true |
| 10000 | 8 | 1024 | 7.635700 | 9.067400 | 11.919400 | 0.640611 | 8.007639 | 7.117901 | 838968.404 | true |
| 10000 | 8 | 8192 | 7.153500 | 8.495000 | 11.344500 | 0.630570 | 7.882123 | 7.006332 | 881484.420 | true |
| 100000 | 1 | 16 | 78.359100 | 93.191300 | 217.376100 | 0.360477 | 36.047707 | 18.023854 | 460032.175 | true |
| 100000 | 1 | 128 | 76.180500 | 83.188700 | 102.949700 | 0.739978 | 73.997787 | 36.998894 | 971348.144 | true |
| 100000 | 1 | 1024 | 77.211400 | 87.943500 | 108.540700 | 0.711359 | 71.135896 | 35.567948 | 921313.388 | true |
| 100000 | 1 | 8192 | 74.093100 | 83.353100 | 101.301300 | 0.731413 | 73.141312 | 36.570656 | 987154.163 | true |
| 100000 | 2 | 16 | 74.653200 | 80.351100 | 280.731300 | 0.265924 | 13.296202 | 8.864134 | 356212.506 | true |
| 100000 | 2 | 128 | 75.537100 | 84.658700 | 109.996000 | 0.686726 | 34.336294 | 22.890863 | 909123.968 | true |
| 100000 | 2 | 1024 | 72.935800 | 81.989400 | 95.543300 | 0.763380 | 38.168977 | 25.445985 | 1046645.866 | true |
| 100000 | 2 | 8192 | 73.834900 | 80.058600 | 98.666500 | 0.748328 | 37.416398 | 24.944265 | 1013515.226 | true |
| 100000 | 4 | 16 | 73.721000 | 80.269900 | 368.762800 | 0.199914 | 4.997860 | 3.998288 | 271177.028 | true |
| 100000 | 4 | 128 | 74.684900 | 80.545400 | 119.744000 | 0.623705 | 15.592618 | 12.474095 | 835114.912 | true |
| 100000 | 4 | 1024 | 73.150200 | 78.884300 | 99.749700 | 0.733338 | 18.333439 | 14.666751 | 1002509.281 | true |
| 100000 | 4 | 8192 | 73.102200 | 79.182200 | 101.310500 | 0.721566 | 18.039147 | 14.431318 | 987064.519 | true |
| 100000 | 8 | 16 | 74.265300 | 79.040500 | 561.776800 | 0.132197 | 1.652465 | 1.468857 | 178006.639 | true |
| 100000 | 8 | 128 | 72.863800 | 80.560900 | 144.278700 | 0.505021 | 6.312765 | 5.611346 | 693103.001 | true |
| 100000 | 8 | 1024 | 72.977400 | 78.464400 | 112.908000 | 0.646344 | 8.079299 | 7.181599 | 885676.834 | true |
| 100000 | 8 | 8192 | 73.510600 | 79.169400 | 112.459300 | 0.653664 | 8.170800 | 7.262934 | 889210.586 | true |
| 1000000 | 1 | 16 | 871.158400 | 983.074900 | 2529.538600 | 0.344394 | 34.439419 | 17.219710 | 395329.014 | true |
| 1000000 | 1 | 128 | 821.187000 | 976.036200 | 1175.893100 | 0.698352 | 69.835175 | 34.917587 | 850417.440 | true |
| 1000000 | 1 | 1024 | 799.275000 | 942.857200 | 1156.560900 | 0.691079 | 69.107904 | 34.553952 | 864632.377 | true |
| 1000000 | 1 | 8192 | 830.607500 | 972.154900 | 1159.724800 | 0.716211 | 71.621086 | 35.810543 | 862273.532 | true |
| 1000000 | 2 | 16 | 853.913700 | 907.244300 | 3273.959900 | 0.260820 | 13.040992 | 8.693995 | 305440.516 | true |
| 1000000 | 2 | 128 | 810.829600 | 906.033800 | 1202.231500 | 0.674437 | 33.721858 | 22.481239 | 831786.557 | true |
| 1000000 | 2 | 1024 | 822.835600 | 895.375600 | 1126.462100 | 0.730460 | 36.523004 | 24.348669 | 887735.149 | true |
| 1000000 | 2 | 8192 | 821.192900 | 892.723100 | 1104.194700 | 0.743703 | 37.185150 | 24.790100 | 905637.384 | true |
| 1000000 | 4 | 16 | 826.719400 | 888.510900 | 3855.071000 | 0.214450 | 5.361246 | 4.288997 | 259398.595 | true |
| 1000000 | 4 | 128 | 792.730600 | 879.949900 | 1291.295700 | 0.613903 | 15.347581 | 12.278065 | 774415.961 | true |
| 1000000 | 4 | 1024 | 798.823800 | 890.566900 | 1164.056800 | 0.686241 | 17.156031 | 13.724825 | 859064.609 | true |
| 1000000 | 4 | 8192 | 817.185000 | 886.617900 | 1141.827400 | 0.715682 | 17.892043 | 14.313634 | 875789.108 | true |
| 1000000 | 8 | 16 | 816.631200 | 866.248000 | 5858.142000 | 0.139401 | 1.742513 | 1.548901 | 170702.588 | true |
| 1000000 | 8 | 128 | 819.597200 | 866.458900 | 1584.889000 | 0.517132 | 6.464153 | 5.745914 | 630959.014 | true |
| 1000000 | 8 | 1024 | 804.542100 | 862.723200 | 1270.571400 | 0.633213 | 7.915160 | 7.035698 | 787047.465 | true |
| 1000000 | 8 | 8192 | 818.172000 | 851.917600 | 1252.039200 | 0.653472 | 8.168394 | 7.260795 | 798697.038 | true |

## 22. Fastest Configuration Per Dataset

| Records | Consumers | Queue capacity | Pipeline ms | Speedup | Worker efficiency % |
|---:|---:|---:|---:|---:|---:|
| 1000 | 8 | 8192 | 2.822300 | 0.277398 | 3.082199 |
| 10000 | 2 | 1024 | 10.583100 | 0.668103 | 22.270097 |
| 100000 | 2 | 1024 | 95.543300 | 0.763380 | 25.445985 |
| 1000000 | 2 | 8192 | 1104.194700 | 0.743703 | 24.790100 |

## 23. Actual Performance Conclusions

- Pipeline configurations completed: 64
- Raw measured triplets: 320
- Correctness mismatches: 0
- Faster than sequential: 0
- Slower than sequential: 64
- Equal at exported precision: 0

### Highest Measured Speedup

- Speedup: 0.763380
- Dataset: 100000 records
- Consumers: 2
- Queue capacity: 1024
- Worker efficiency: 25.445985%

### Highest Measured Throughput

- Throughput: 1046645.866 records per second
- Dataset: 100000 records
- Consumers: 2
- Queue capacity: 1024

No measured producer-consumer configuration outperformed sequential analysis.

Synchronization, queue operations, snapshot creation and the retained sequential detection stage are possible contributors. Further profiling would be needed to quantify their individual effects.

## 24. Actual Security Validation Reports

### normal_logins

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Producer-Consumer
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
Execution Time: 62.591 ms
========================================
```

### brute_force

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Producer-Consumer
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
Execution Time: 56.114 ms
========================================
```

### distributed_attack

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Producer-Consumer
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
Execution Time: 56.715 ms
========================================
```

### password_spraying

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Producer-Consumer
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
Execution Time: 62.261 ms
========================================
```

### invalid_records

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Producer-Consumer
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
Execution Time: 61.069 ms
========================================
```

### threshold_boundary

```text
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Producer-Consumer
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
Execution Time: 55.966 ms
========================================
```

## 25. Actual Race Condition Demonstration

```text
Forced race expected: 2
Forced race actual: 1
UNSAFE | expected=800000 | actual=193880 | lost=606120 | time=29.2528 ms | correct=false
SYNCHRONIZED_METHOD | expected=800000 | actual=800000 | lost=0 | time=34.9796 ms | correct=true
SYNCHRONIZED_BLOCK | expected=800000 | actual=800000 | lost=0 | time=24.0627 ms | correct=true
REENTRANT_LOCK | expected=800000 | actual=800000 | lost=0 | time=26.7758 ms | correct=true
ATOMIC | expected=800000 | actual=800000 | lost=0 | time=17.3029 ms | correct=true
```

## 26. Experimental Environment

```text
Phase 4 Experimental Environment
Date: 2026-12-05 20:51:13

CPU Information


Name                      : Intel(R) Core(TM) i5-8350U CPU @ 1.70GHz
NumberOfCores             : 4
NumberOfLogicalProcessors : 8




Memory Information


RAM_GB : 7.86




Operating System


Caption        : Microsoft Windows 11 Pro
Version        : 10.0.26200
OSArchitecture : 64-bit




Java Version
java : openjdk version "17.0.21.1" 2026-11-17
At line:2 char:5
+     java -version 2>&1 |
+     ~~~~~~~~~~~~~~~~~~
    + CategoryInfo          : NotSpecified: (openjdk version "17.0.21.1" 2026-11-17:String) [], RemoteExce 
   ption
    + FullyQualifiedErrorId : NativeCommandError
 
OpenJDK Runtime Environment Temurin-17.0.21.1+2 (build 17.0.21.1+2)
OpenJDK 64-Bit Server VM Temurin-17.0.21.1+2 (build 17.0.21.1+2, mixed mode, sharing)

Maven Version
Apache Maven 3.10.2 (61b8bc355f4c4325463c22aa9afe4e7811a290f8)
Maven home: C:\maven
Java version: 17.0.21.1, vendor: Eclipse Adoptium, runtime: C:\Program Files\Eclipse Adoptium\jdk-17.0.21.10002-hotspot
Default locale: en_US, platform encoding: Cp1252, time zone: Europe/Minsk
OS name: "windows 11", version: "10.0", arch: "amd64", family: "windows"

Benchmark JVM Settings
Pipeline initial heap: 512 MB
Pipeline maximum heap: 2 GB
```

## 27. Performance Graphs

### pipeline_ms 1000

![pipeline_ms 1000](../results/phase-04/graphs/pipeline_ms-1000.png)

Figure: pipeline_ms 1000, generated from actual benchmark measurements.

### pipeline_ms 10000

![pipeline_ms 10000](../results/phase-04/graphs/pipeline_ms-10000.png)

Figure: pipeline_ms 10000, generated from actual benchmark measurements.

### pipeline_ms 100000

![pipeline_ms 100000](../results/phase-04/graphs/pipeline_ms-100000.png)

Figure: pipeline_ms 100000, generated from actual benchmark measurements.

### pipeline_ms 1000000

![pipeline_ms 1000000](../results/phase-04/graphs/pipeline_ms-1000000.png)

Figure: pipeline_ms 1000000, generated from actual benchmark measurements.

### race lost updates

![race lost updates](../results/phase-04/graphs/race-lost-updates.png)

Figure: race lost updates, generated from actual benchmark measurements.

### speedup 1000

![speedup 1000](../results/phase-04/graphs/speedup-1000.png)

Figure: speedup 1000, generated from actual benchmark measurements.

### speedup 10000

![speedup 10000](../results/phase-04/graphs/speedup-10000.png)

Figure: speedup 10000, generated from actual benchmark measurements.

### speedup 100000

![speedup 100000](../results/phase-04/graphs/speedup-100000.png)

Figure: speedup 100000, generated from actual benchmark measurements.

### speedup 1000000

![speedup 1000000](../results/phase-04/graphs/speedup-1000000.png)

Figure: speedup 1000000, generated from actual benchmark measurements.

### synchronization efficiency

![synchronization efficiency](../results/phase-04/graphs/synchronization-efficiency.png)

Figure: synchronization efficiency, generated from actual benchmark measurements.

### synchronization speedup

![synchronization speedup](../results/phase-04/graphs/synchronization-speedup.png)

Figure: synchronization speedup, generated from actual benchmark measurements.

### synchronization throughput

![synchronization throughput](../results/phase-04/graphs/synchronization-throughput.png)

Figure: synchronization throughput, generated from actual benchmark measurements.

### synchronization time

![synchronization time](../results/phase-04/graphs/synchronization-time.png)

Figure: synchronization time, generated from actual benchmark measurements.

### throughput 1000

![throughput 1000](../results/phase-04/graphs/throughput-1000.png)

Figure: throughput 1000, generated from actual benchmark measurements.

### throughput 10000

![throughput 10000](../results/phase-04/graphs/throughput-10000.png)

Figure: throughput 10000, generated from actual benchmark measurements.

### throughput 100000

![throughput 100000](../results/phase-04/graphs/throughput-100000.png)

Figure: throughput 100000, generated from actual benchmark measurements.

### throughput 1000000

![throughput 1000000](../results/phase-04/graphs/throughput-1000000.png)

Figure: throughput 1000000, generated from actual benchmark measurements.

### worker_efficiency 1000

![worker_efficiency 1000](../results/phase-04/graphs/worker_efficiency-1000.png)

Figure: worker_efficiency 1000, generated from actual benchmark measurements.

### worker_efficiency 10000

![worker_efficiency 10000](../results/phase-04/graphs/worker_efficiency-10000.png)

Figure: worker_efficiency 10000, generated from actual benchmark measurements.

### worker_efficiency 100000

![worker_efficiency 100000](../results/phase-04/graphs/worker_efficiency-100000.png)

Figure: worker_efficiency 100000, generated from actual benchmark measurements.

### worker_efficiency 1000000

![worker_efficiency 1000000](../results/phase-04/graphs/worker_efficiency-1000000.png)

Figure: worker_efficiency 1000000, generated from actual benchmark measurements.

<!-- ACTUAL-PHASE4-RESULTS-END -->

<!-- PHASE4-SCREENSHOTS-START -->

## 28. Execution Screenshot Evidence

### Screenshot 1: Forced Race Condition Demonstration

![Forced Race Condition Demonstration](screenshots/phase-04/mahnoor-forced-race.png)

**Explanation:** Demonstrates a deterministic race condition in which two attempted increments produce only one retained update.

### Screenshot 2: Synchronization Counter Comparison

![Synchronization Counter Comparison](screenshots/phase-04/mahnoor-counter-results.png)

**Explanation:** Compares unsafe counters, synchronized methods, synchronized blocks, ReentrantLock and AtomicInteger.

### Screenshot 3: Concurrent Result Automated Testing

![Concurrent Result Automated Testing](screenshots/phase-04/mahnoor-concurrent-tests.png)

**Explanation:** Shows automated testing of concurrent result collection and synchronization techniques.

### Screenshot 4: Complete Regression Testing

![Complete Regression Testing](screenshots/phase-04/mahnoor-all-tests.png)

**Explanation:** Records the complete Maven regression testing results for the integrated application.

### Screenshot 5: Synchronization Benchmark Results

![Synchronization Benchmark Results](screenshots/phase-04/mahnoor-sync-benchmark.png)

**Explanation:** Displays actual synchronization benchmark measurements, execution times and lost updates.

### Screenshot 6: Producer-Consumer Execution

![Producer-Consumer Execution](screenshots/phase-04/mahnoor-pipeline-execution.png)

**Explanation:** Shows actual security log analysis using the producer-consumer implementation.

### Screenshot 7: Queue Capacity Experiments

![Queue Capacity Experiments](screenshots/phase-04/mahnoor-queue-benchmark.png)

**Explanation:** Compares measured performance across different consumer counts and bounded queue capacities.

### Screenshot 8: Complete Benchmark Consistency Validation

![Complete Benchmark Consistency Validation](screenshots/phase-04/mahnoor-validation.png)

**Explanation:** Shows benchmark aggregation and security result consistency verification.

### Screenshot 9: Best Performance Configurations

![Best Performance Configurations](screenshots/phase-04/mahnoor-performance-report.png)

**Explanation:** Displays the best measured pipeline configurations, speedup, efficiency and throughput.

### Screenshot 10: Actual Performance Graphs

![Actual Performance Graphs](screenshots/phase-04/mahnoor-performance-graphs.png)

**Explanation:** Shows a performance visualization generated from actual benchmark measurements.

### Screenshot 11: Individual GitHub Contributions

![Individual GitHub Contributions](screenshots/phase-04/mahnoor-github-commits.png)

**Explanation:** Records Mahnoor's individual development branch and meaningful Git contributions.

<!-- PHASE4-SCREENSHOTS-END -->
