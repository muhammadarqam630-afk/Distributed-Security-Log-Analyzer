# Phase 5 — Java Fork/Join Framework and Recursive Parallel Processing

**Project:** Distributed Security Log Analyzer (DSLA)  
**Contributor:** Muhammad Arqam  
**Optimization collaborator:** Mahnoor Fatima  
**Validated branch:** `arqam/phase-5-forkjoin`  
**Validated source commit:** `b89bba9424f628ba1a8cd4ec3ea73370c10639f7`  
**Validation date:** 6 December 2026

## 1. Problem statement and objectives

Fixed thread partitions and bounded producer-consumer queues from earlier phases do not directly demonstrate recursive decomposition or dynamic work stealing. Phase 5 introduces Java Fork/Join processing of authentication logs while preserving the existing security rules and invalid-record accounting. Objectives include configurable target parallelism, leaf thresholds, recursive reduction, ordered classification, thread-safe monitoring, cooperative cancellation, pool termination, and full structured security equivalence.

## 2. Individual responsibilities

Arqam implements the core `com.dsla.forkjoin` package, tests, demonstration, validation script and evidence. Mahnoor's optimization and controlled benchmarking are separate work: adaptive thresholds, locality experiments, repeated warmed-up runs and application integration. This report does not claim those tasks are complete.

## 3. Baseline and environment

The pre-development baseline was 241 passing tests. The validation report records Java 17.0.21.1, Intel Core i5-12450H, 8 physical cores, 12 logical processors and 15.69 GiB RAM. Maven compiled 61 production and 41 test source files. The previous phases passed regression testing.

## 4. Architecture

```mermaid
flowchart TD
    A[CSV reader] --> B[Input list snapshot]
    B --> C[Dedicated ForkJoinPool]
    C --> D[RecursiveTask root]
    D --> E[Left fork]
    D --> F[Right compute]
    E --> G[Join and merge]
    F --> G
    G --> H[Partial statistics]
    B --> I[Existing sequential global detector]
    H --> J[Verify statistics and security result]
    I --> J
    B --> K[Independent RecursiveAction pool]
    K --> L[Ordered classification array]
    L --> M[Demo validation]
    J --> M
```

## 5. Implementation classes

| Class | Responsibility |
|---|---|
| ForkJoinConfiguration | Validates target parallelism, leaf threshold and security failure threshold. |
| ForkJoinPartialResult | Classifies records, builds immutable local failure maps and merges counts. |
| ForkJoinTaskStatistics | Concurrent task counts, depth, leaf sizes and worker workloads. |
| LogAnalysisTask | RecursiveTask returning a partial result for an index range. |
| LogClassificationAction | RecursiveAction writing classifications into disjoint array positions. |
| ForkJoinPoolManager | Dedicated pool creation, monitoring, exception propagation, cancellation and shutdown. |
| ForkJoinExecutionResult | Partial result, security result, task statistics and timing accessors. |
| ForkJoinAnalyzer | Coordinates recursive analysis, verifies counts and preserves global detection. |
| ForkJoinDemo | CLI demonstration, comparison, timing and validation messages. |

Source directory: [`java/src/main/java/com/dsla/forkjoin`](../java/src/main/java/com/dsla/forkjoin). Test directory: [`java/src/test/java/com/dsla/forkjoin`](../java/src/test/java/com/dsla/forkjoin).

## 6. Recursive processing and PDC concepts

Tasks operate on half-open ranges `[from, to)`. If the range size exceeds the threshold, it is split at the midpoint. The left task is forked, the right task computed by the current worker, and the left result joined before merging. Otherwise the task processes a leaf range. This demonstrates divide-and-conquer task parallelism and data parallelism over different parts of the same dataset.

```java
left.fork();
var rightResult = right.compute();
var leftResult = left.join();
return leftResult.merge(rightResult);
```

RecursiveAction uses the same decomposition but writes `1` for success, `-1` for failure and `0` for invalid records into disjoint array indices. Joining tasks before reading the output ensures completion; input order is preserved. Immutable partial maps avoid shared mutable reduction state. LongAdder, AtomicInteger and ConcurrentHashMap collect monitoring counters; snapshots are interpreted after successful task completion.

Contiguous index ranges improve access locality of list references and avoid per-split list copies. This does not prove improved hardware cache performance or contiguous placement of Java objects. Work stealing is supplied by ForkJoinPool, not a custom scheduler. Estimated steals include pool accounting of externally submitted work; a nonzero value with one worker does not establish inter-worker stealing. Target parallelism is not a strict upper bound on pool size. Worker counts describe leaf participation, not every JVM thread.

## 7. Correctness, failure handling and lifecycle

Global detection reuses the existing SequentialAnalyzer with the original ordered input and reader-invalid count. This preserves attacks crossing partition boundaries, including time-window brute-force detection. Partial counts and failure maps are independently compared with the sequential result. ResultValidator checks complete security equivalence according to the existing contract. RecursiveAction classification is independently checked against the common classification method and aggregate counts.

The pool manager propagates worker failures, signals cooperative cancellation and preserves caller interruption. Normal completion requests shutdown and waits for termination; failure requests immediate shutdown and attempts bounded cleanup. Java cancellation is cooperative, not a guarantee of instantaneous termination of arbitrary tasks. All 39 successful demonstration executions reported termination of both dedicated pools.

## 8. Automated tests and execution coverage

| Test class | Passed |
|---|---:|
| ForkJoinConfigurationTest | 10 |
| ForkJoinPartialResultTest | 14 |
| ForkJoinTaskStatisticsTest | 8 |
| LogAnalysisTaskTest | 10 |
| LogClassificationActionTest | 12 |
| ForkJoinPoolManagerTest | 10 |
| ForkJoinAnalyzerTest | 28 |
| Total new | 92 |
| Existing | 241 |
| Combined | 333 |

Targeted tests: 5.133 s; full regression: 10.794 s; packaging: 9.324 s. All three Maven operations succeeded, with zero failures, errors and skipped tests. Practical validation covered 29 configurations, 10 additional repeated executions and six intentionally invalid configurations. The packaged JAR was executed successfully.

## 9. Actual security results

| Dataset | Total | Success | Failed | Invalid | Structured alerts |
|---|---:|---:|---:|---:|---:|
| Sample (failure threshold 5) | 112 | 77 | 35 | 0 | 9 |
| Synthetic (failure threshold 5) | 100000 | 80000 | 20000 | 0 | 140 |
| Empty | 0 | 0 | 0 | 0 | 0 |
| Malformed | 6 | 2 | 1 | 3 | 0 |

Sample suspicious IPs: `10.0.0.21=5`, `10.0.0.23=5`, `203.0.113.50=6`, `203.0.113.77=6`. Suspicious usernames: `admin=6`, `ali=5`, `fatima=7`, `root=5`. Synthetic results contain 40 suspicious IPs with 500 failures each and 100 suspicious usernames with 200 failures each. Malformed input contains two reader-rejected records and one analysis-invalid record; only four records enter recursive processing. The classification array is `[1, -1, 1, 0]`. Sample security thresholds 1, 3, 5 and 10 produced 48, 9, 9 and 0 alerts respectively.

## 10. Granularity and load balancing

| Threshold (112 records, P=4) | Tasks | Leaves | Depth | Participating workers | Estimated steals |
|---:|---:|---:|---:|---:|---:|
| 1 | 223 | 112 | 7 | 4 | 6 |
| 4 | 63 | 32 | 5 | 4 | 7 |
| 8 | 31 | 16 | 4 | 4 | 7 |
| 16 | 15 | 8 | 3 | 4 | 5 |
| 28 | 7 | 4 | 2 | 4 | 4 |
| 32 | 7 | 4 | 2 | 4 | 4 |
| 64 | 3 | 2 | 1 | 2 | 2 |
| 128 | 1 | 1 | 0 | 1 | 1 |

At threshold 16, four workers each processed 28 records and two leaves. At threshold 128 only one worker processed the single leaf despite target parallelism four. For 100,000 records, thresholds 128, 1024 and 8192 produced 2047, 255 and 31 tasks respectively; leaf sizes were 97–98, 781–782 and 6250 records. These observations demonstrate the tradeoff between task creation overhead and available parallel work.

## 11. Actual performance measurements

Speedup = sequential analysis time / complete Fork/Join analysis pipeline time. Worker-normalized efficiency = speedup / configured parallelism × 100%. The pipeline includes input snapshot, recursive processing, pool lifecycle, monitoring, global sequential analysis and checks; CSV reading and the independent RecursiveAction run are excluded. All times below are milliseconds. Each configuration is a single observation with sequential analysis executed first.

| Parallelism | Threshold | Sequential (ms) | Recursive (ms) | Global detection (ms) | Pipeline (ms) | Action (ms) | Speedup | Efficiency | Steals |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 128 | 191.8794 | 92.2403 | 73.1951 | 174.9127 | 42.1218 | 1.0970 | 109.70% | 1 |
| 1 | 1024 | 172.4815 | 80.8551 | 72.1065 | 163.1908 | 45.5694 | 1.0569 | 105.69% | 1 |
| 1 | 8192 | 175.5764 | 78.8411 | 75.3914 | 164.5855 | 42.3865 | 1.0668 | 106.68% | 1 |
| 2 | 128 | 206.1073 | 86.6396 | 75.0192 | 172.8496 | 35.8616 | 1.1924 | 59.62% | 2 |
| 2 | 1024 | 177.7078 | 76.5583 | 61.6548 | 148.0457 | 46.8860 | 1.2004 | 60.02% | 2 |
| 2 | 8192 | 187.3478 | 53.8013 | 72.5686 | 138.2209 | 33.0496 | 1.3554 | 67.77% | 2 |
| 4 | 128 | 186.9257 | 80.4654 | 78.7830 | 170.6708 | 26.6163 | 1.0952 | 27.38% | 6 |
| 4 | 1024 | 178.5817 | 73.1256 | 64.8366 | 148.7267 | 30.8442 | 1.2007 | 30.02% | 5 |
| 4 | 8192 | 176.2433 | 61.8295 | 80.4576 | 152.1125 | 22.7726 | 1.1586 | 28.97% | 7 |
| 8 | 128 | 177.1285 | 72.5290 | 69.1828 | 152.1068 | 21.8189 | 1.1645 | 14.56% | 17 |
| 8 | 1024 | 170.9410 | 47.2687 | 79.6643 | 140.8034 | 25.7797 | 1.2140 | 15.18% | 18 |
| 8 | 8192 | 175.9418 | 34.9327 | 79.1110 | 122.5763 | 22.2001 | 1.4354 | 17.94% | 10 |

All twelve large-dataset configurations recorded speedup above one. The fastest observed complete pipeline was P=8, T=8192: 122.5763 ms versus 175.9418 ms sequential, speedup 1.4354 and efficiency 17.94%. This is approximately 30.33% less time in that run. Fine-grained threshold 128 creates considerably more tasks than threshold 8192. The sample's fastest observed granularity run was T=128 (17.0867 ms), with only one participating worker. Some single-worker runs report efficiency above 100%; sequential-first ordering, JVM warm-up and measurement variability prevent attributing this to parallel speedup. The results do not establish a universal optimal configuration.

## 12. Reproduction commands

Run from the repository root with Java 17 and Maven:

```powershell
mvn -f java/pom.xml clean package
java -cp java/target/classes com.dsla.forkjoin.ForkJoinDemo datasets/sample/auth_sample.csv 4 16 5
java -cp java/target/distributed-security-log-analyzer-1.0-SNAPSHOT.jar com.dsla.forkjoin.ForkJoinDemo datasets/sample/auth_sample.csv 4 16 5
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\validate-phase5-arqam.ps1
```

Arguments: dataset, target parallelism, task threshold, security failure threshold. The validation script creates temporary synthetic and malformed datasets, captures Maven and Java outputs and deletes temporary datasets afterward.

## 13. Screenshot evidence

The contributor reports capturing all twelve screenshots. The following repository-relative image links use the agreed filenames; image contents have not been independently reviewed in this document preparation. Screenshot reruns may have different timing and worker counts from the archived validation run.

### Figure 1. Targeted Fork/Join tests: 92 test invocations.

![Targeted Fork/Join tests: 92 test invocations.](screenshots/phase-05/arqam/01-targeted-tests.png)

### Figure 2. Complete regression suite: 333 test invocations.

![Complete regression suite: 333 test invocations.](screenshots/phase-05/arqam/02-regression-tests.png)

### Figure 3. Maven packaging and generated JAR.

![Maven packaging and generated JAR.](screenshots/phase-05/arqam/03-packaging.png)

### Figure 4. RecursiveTask decomposition and depth.

![RecursiveTask decomposition and depth.](screenshots/phase-05/arqam/04-recursive-task.png)

### Figure 5. RecursiveAction classification in input order.

![RecursiveAction classification in input order.](screenshots/phase-05/arqam/05-recursive-action.png)

### Figure 6. Fine-grained decomposition with threshold 1.

![Fine-grained decomposition with threshold 1.](screenshots/phase-05/arqam/06-fine-granularity.png)

### Figure 7. Coarse-grained decomposition with threshold 128.

![Coarse-grained decomposition with threshold 128.](screenshots/phase-05/arqam/07-coarse-granularity.png)

### Figure 8. Worker load distribution and pool monitoring.

![Worker load distribution and pool monitoring.](screenshots/phase-05/arqam/08-work-stealing.png)

### Figure 9. 100,000-record validation and performance.

![100,000-record validation and performance.](screenshots/phase-05/arqam/09-large-dataset.png)

### Figure 10. Reader and analysis invalid-record accounting.

![Reader and analysis invalid-record accounting.](screenshots/phase-05/arqam/10-malformed-records.png)

### Figure 11. Complete security equivalence and pool termination.

![Complete security equivalence and pool termination.](screenshots/phase-05/arqam/11-security-equivalence.png)

### Figure 12. Automated validation conclusion.

![Automated validation conclusion.](screenshots/phase-05/arqam/12-validation-success.png)

## 14. Integration and limitations

See [Fork/Join interface contract](phase-5-forkjoin-interface.md) for the optimization handoff. The current core repeats counting during sequential global detection; it is not fully parallel threat detection. Monitoring and pool startup add overhead. The security result component is mutable even though the execution wrapper is a record. No controlled cache experiment, statistical performance benchmark, main-branch merge or post-merge execution is established by the uploaded validation report. The report contains 17 branch commits at validation time; the repository-cleanup commit is not listed in that range and must be verified separately.

## 15. Conclusion

The recorded evidence establishes successful recursive analysis and classification, complete result equivalence, task-tree checks, malformed-record accounting, pool termination and regression compatibility across the tested cases. All 92 new tests and 333 combined tests passed. Controlled optimization and final repository integration remain separate from this validation milestone.

## Appendix — Complete original validation report

The following is the original report text, including all 29 practical configurations, all raw timings, monitoring samples, repeated runs, invalid configuration outputs, Maven logs and recorded Git history. The standalone [validation report](phase-5-arqam-validation-results.md) is also retained.

---

# Phase 5 - Arqam Validation Results

**Project:** Distributed Security Log Analyzer
**Contributor:** Muhammad Arqam
**Timestamp:** 2026-12-06T10:54:42.2911943+05:00
**Branch:** arqam/phase-5-forkjoin
**Source commit:** b89bba9424f628ba1a8cd4ec3ea73370c10639f7

## Execution environment
- CPU: 12th Gen Intel(R) Core(TM) i5-12450H
- Physical cores: 8
- Logical processors: 12
- RAM (GiB): 15.69

### Java version

```text
openjdk version "17.0.21.1" 2026-11-17
OpenJDK Runtime Environment Temurin-17.0.21.1+2 (build 17.0.21.1+2)
OpenJDK 64-Bit Server VM Temurin-17.0.21.1+2 (build 17.0.21.1+2, mixed mode, sharing)
```

Timings are actual single-run observations.
Pool creation, monitoring and shutdown contribute to measured overhead.

### Targeted Phase 5 automated tests

```text
[INFO] Scanning for projects...
[INFO] 
[INFO] -------------< com.dsla:distributed-security-log-analyzer >-------------
[INFO] Building distributed-security-log-analyzer 1.0-SNAPSHOT
[INFO]   from pom.xml
[INFO] --------------------------------[ jar ]---------------------------------
[INFO] Loaded 24771 auto-discovered prefixes for remote repository central (prefixes-central.txt)
[INFO] 
[INFO] --- clean:3.5.0:clean (default-clean) @ distributed-security-log-analyzer ---
[INFO] Deleting C:\Users\arqam\Distributed-Security-Log-Analyzer\java\target
[INFO] 
[INFO] --- resources:3.5.0:resources (default-resources) @ distributed-security-log-analyzer ---
[INFO] skip non existing resourceDirectory C:\Users\arqam\Distributed-Security-Log-Analyzer\java\src\main\resources
[INFO] 
[INFO] --- compiler:3.13.0:compile (default-compile) @ distributed-security-log-analyzer ---
[INFO] Recompiling the module because of changed source code.
[INFO] Compiling 61 source files with javac [debug release 17] to target\classes
[INFO] 
[INFO] --- resources:3.5.0:testResources (default-testResources) @ distributed-security-log-analyzer ---
[INFO] skip non existing resourceDirectory C:\Users\arqam\Distributed-Security-Log-Analyzer\java\src\test\resources
[INFO] 
[INFO] --- compiler:3.13.0:testCompile (default-testCompile) @ distributed-security-log-analyzer ---
[INFO] Recompiling the module because of changed dependency.
[INFO] Compiling 41 source files with javac [debug release 17] to target\test-classes
[INFO] 
[INFO] --- surefire:3.2.5:test (default-test) @ distributed-security-log-analyzer ---
[INFO] Using auto detected provider org.apache.maven.surefire.junitplatform.JUnitPlatformProvider
[INFO] 
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.396 s -- in com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Running com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.016 s -- in com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Running com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.021 s -- in com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Running com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.020 s -- in com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Running com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.015 s -- in com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Running com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.031 s -- in com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Running com.dsla.forkjoin.LogClassificationActionTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.020 s -- in com.dsla.forkjoin.LogClassificationActionTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 92, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  5.133 s
[INFO] Finished at: 2026-12-06T10:54:50+05:00
[INFO] ------------------------------------------------------------------------
```

### Complete regression suite

```text
[INFO] Scanning for projects...
[INFO] 
[INFO] -------------< com.dsla:distributed-security-log-analyzer >-------------
[INFO] Building distributed-security-log-analyzer 1.0-SNAPSHOT
[INFO]   from pom.xml
[INFO] --------------------------------[ jar ]---------------------------------
[INFO] Loaded 24771 auto-discovered prefixes for remote repository central (prefixes-central.txt)
[INFO] 
[INFO] --- clean:3.5.0:clean (default-clean) @ distributed-security-log-analyzer ---
[INFO] Deleting C:\Users\arqam\Distributed-Security-Log-Analyzer\java\target
[INFO] 
[INFO] --- resources:3.5.0:resources (default-resources) @ distributed-security-log-analyzer ---
[INFO] skip non existing resourceDirectory C:\Users\arqam\Distributed-Security-Log-Analyzer\java\src\main\resources
[INFO] 
[INFO] --- compiler:3.13.0:compile (default-compile) @ distributed-security-log-analyzer ---
[INFO] Recompiling the module because of changed source code.
[INFO] Compiling 61 source files with javac [debug release 17] to target\classes
[INFO] 
[INFO] --- resources:3.5.0:testResources (default-testResources) @ distributed-security-log-analyzer ---
[INFO] skip non existing resourceDirectory C:\Users\arqam\Distributed-Security-Log-Analyzer\java\src\test\resources
[INFO] 
[INFO] --- compiler:3.13.0:testCompile (default-testCompile) @ distributed-security-log-analyzer ---
[INFO] Recompiling the module because of changed dependency.
[INFO] Compiling 41 source files with javac [debug release 17] to target\test-classes
[INFO] 
[INFO] --- surefire:3.2.5:test (default-test) @ distributed-security-log-analyzer ---
[INFO] Using auto detected provider org.apache.maven.surefire.junitplatform.JUnitPlatformProvider
[INFO] 
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.dsla.benchmark.BenchmarkCliTest

Benchmarking: C:\Users\arqam\AppData\Local\Temp\junit-15377574056635565020\test.csv
Records: 100
RUNNABLE | requested=1 | actual=1 | sequential=3.379 ms | parallel=10.741 ms | speedup=0.3146 | efficiency=31.46% | validation=PASS
RUNNABLE | requested=2 | actual=2 | sequential=1.065 ms | parallel=2.306 ms | speedup=0.4616 | efficiency=23.08% | validation=PASS
THREAD   | requested=1 | actual=1 | sequential=1.351 ms | parallel=2.371 ms | speedup=0.5698 | efficiency=56.98% | validation=PASS
THREAD   | requested=2 | actual=2 | sequential=1.150 ms | parallel=2.805 ms | speedup=0.4099 | efficiency=20.49% | validation=PASS

Benchmark configurations: 4
Reports saved to: C:\Users\arqam\AppData\Local\Temp\junit-15377574056635565020\reports
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.262 s -- in com.dsla.benchmark.BenchmarkCliTest
[INFO] Running com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.030 s -- in com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Running com.dsla.benchmark.BenchmarkResultTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.benchmark.BenchmarkResultTest
[INFO] Running com.dsla.benchmark.BenchmarkRunnerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.059 s -- in com.dsla.benchmark.BenchmarkRunnerTest
[INFO] Running com.dsla.benchmark.PerformanceMetricsTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.benchmark.PerformanceMetricsTest
[INFO] Running com.dsla.benchmark.phase4.Phase4IntegrationTest
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Producer-Consumer
Total Logs: 100
Valid Logs: 100
Successful Logins: 80
Failed Logins: 20
Invalid Logs: 0
Total Alerts: 5
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.50 | Failed attempts: 5 | Repeated failed logins from one IP
2. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.77 | Failed attempts: 5 | Repeated failed logins from one IP
3. [HIGH] TARGETED_ACCOUNT | Target: admin | Failed attempts: 5 | Repeated failed logins against an account
4. [HIGH] TARGETED_ACCOUNT | Target: root | Failed attempts: 5 | Repeated failed logins against an account
5. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.50 | admin | Failed attempts: 5 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 1.473 ms
========================================

[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.210 s -- in com.dsla.benchmark.phase4.Phase4IntegrationTest
[INFO] Running com.dsla.benchmark.phase4.PipelineBenchmarkTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.038 s -- in com.dsla.benchmark.phase4.PipelineBenchmarkTest
[INFO] Running com.dsla.benchmark.phase4.SynchronizationBenchmarkTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.042 s -- in com.dsla.benchmark.phase4.SynchronizationBenchmarkTest
[INFO] Running com.dsla.benchmark.ResultValidatorTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.benchmark.ResultValidatorTest
[INFO] Running com.dsla.concurrent.ConcurrentAnalysisResultTest
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.047 s -- in com.dsla.concurrent.ConcurrentAnalysisResultTest
[INFO] Running com.dsla.dataset.DatasetGeneratorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.042 s -- in com.dsla.dataset.DatasetGeneratorTest
[INFO] Running com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.561 s -- in com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Running com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.170 s -- in com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Running com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.067 s -- in com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Running com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.032 s -- in com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Running com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.022 s -- in com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Running com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.034 s -- in com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Running com.dsla.forkjoin.LogClassificationActionTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.025 s -- in com.dsla.forkjoin.LogClassificationActionTest
[INFO] Running com.dsla.metrics.ExecutionTimerTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.metrics.ExecutionTimerTest
[INFO] Running com.dsla.model.LogEntryTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.model.LogEntryTest
[INFO] Running com.dsla.parallel.AnalysisRunnableTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.parallel.AnalysisRunnableTest
[INFO] Running com.dsla.parallel.AnalysisThreadTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.008 s -- in com.dsla.parallel.AnalysisThreadTest
[INFO] Running com.dsla.parallel.LogPartitionerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.parallel.LogPartitionerTest
[INFO] Running com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.057 s -- in com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Running com.dsla.parallel.PartialAnalysisResultTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.parallel.PartialAnalysisResultTest
[INFO] Running com.dsla.parallel.ResultMergerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.parallel.ResultMergerTest
[INFO] Running com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.014 s -- in com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Running com.dsla.parser.LogParserTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.parser.LogParserTest
[INFO] Running com.dsla.Phase2IntegrationTest
Invalid records skipped: 1
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.Phase2IntegrationTest
[INFO] Running com.dsla.producerconsumer.BufferContractTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.033 s -- in com.dsla.producerconsumer.BufferContractTest
[INFO] Running com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.030 s -- in com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Running com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.411 s -- in com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Running com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.008 s -- in com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Running com.dsla.producerconsumer.QueueMessageTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.producerconsumer.QueueMessageTest
[INFO] Running com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Running com.dsla.reader.LogReaderTest
Invalid records skipped: 1
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.012 s -- in com.dsla.reader.LogReaderTest
[INFO] Running com.dsla.ReportGeneratorTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.ReportGeneratorTest
[INFO] Running com.dsla.sequential.SequentialAnalyzerTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.002 s -- in com.dsla.sequential.SequentialAnalyzerTest
[INFO] Running com.dsla.synchronization.ConcurrentFailureMapTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.019 s -- in com.dsla.synchronization.ConcurrentFailureMapTest
[INFO] Running com.dsla.synchronization.CounterTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.042 s -- in com.dsla.synchronization.CounterTest
[INFO] Running com.dsla.ThreatDetectorTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.ThreatDetectorTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 333, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  10.794 s
[INFO] Finished at: 2026-12-06T10:55:02+05:00
[INFO] ------------------------------------------------------------------------
```

### Application packaging

```text
[INFO] Scanning for projects...
[INFO] 
[INFO] -------------< com.dsla:distributed-security-log-analyzer >-------------
[INFO] Building distributed-security-log-analyzer 1.0-SNAPSHOT
[INFO]   from pom.xml
[INFO] --------------------------------[ jar ]---------------------------------
[INFO] Loaded 24771 auto-discovered prefixes for remote repository central (prefixes-central.txt)
[INFO] 
[INFO] --- clean:3.5.0:clean (default-clean) @ distributed-security-log-analyzer ---
[INFO] Deleting C:\Users\arqam\Distributed-Security-Log-Analyzer\java\target
[INFO] 
[INFO] --- resources:3.5.0:resources (default-resources) @ distributed-security-log-analyzer ---
[INFO] skip non existing resourceDirectory C:\Users\arqam\Distributed-Security-Log-Analyzer\java\src\main\resources
[INFO] 
[INFO] --- compiler:3.13.0:compile (default-compile) @ distributed-security-log-analyzer ---
[INFO] Recompiling the module because of changed source code.
[INFO] Compiling 61 source files with javac [debug release 17] to target\classes
[INFO] 
[INFO] --- resources:3.5.0:testResources (default-testResources) @ distributed-security-log-analyzer ---
[INFO] skip non existing resourceDirectory C:\Users\arqam\Distributed-Security-Log-Analyzer\java\src\test\resources
[INFO] 
[INFO] --- compiler:3.13.0:testCompile (default-testCompile) @ distributed-security-log-analyzer ---
[INFO] Recompiling the module because of changed dependency.
[INFO] Compiling 41 source files with javac [debug release 17] to target\test-classes
[INFO] 
[INFO] --- surefire:3.2.5:test (default-test) @ distributed-security-log-analyzer ---
[INFO] Using auto detected provider org.apache.maven.surefire.junitplatform.JUnitPlatformProvider
[INFO] 
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.dsla.benchmark.BenchmarkCliTest

Benchmarking: C:\Users\arqam\AppData\Local\Temp\junit-10865225945469855890\test.csv
Records: 100
RUNNABLE | requested=1 | actual=1 | sequential=1.451 ms | parallel=13.217 ms | speedup=0.1098 | efficiency=10.98% | validation=PASS
RUNNABLE | requested=2 | actual=2 | sequential=0.820 ms | parallel=1.676 ms | speedup=0.4890 | efficiency=24.45% | validation=PASS
THREAD   | requested=1 | actual=1 | sequential=0.718 ms | parallel=2.316 ms | speedup=0.3099 | efficiency=30.99% | validation=PASS
THREAD   | requested=2 | actual=2 | sequential=0.706 ms | parallel=1.866 ms | speedup=0.3786 | efficiency=18.93% | validation=PASS

Benchmark configurations: 4
Reports saved to: C:\Users\arqam\AppData\Local\Temp\junit-10865225945469855890\reports
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.445 s -- in com.dsla.benchmark.BenchmarkCliTest
[INFO] Running com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.059 s -- in com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Running com.dsla.benchmark.BenchmarkResultTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.014 s -- in com.dsla.benchmark.BenchmarkResultTest
[INFO] Running com.dsla.benchmark.BenchmarkRunnerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.064 s -- in com.dsla.benchmark.BenchmarkRunnerTest
[INFO] Running com.dsla.benchmark.PerformanceMetricsTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.benchmark.PerformanceMetricsTest
[INFO] Running com.dsla.benchmark.phase4.Phase4IntegrationTest
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Producer-Consumer
Total Logs: 100
Valid Logs: 100
Successful Logins: 80
Failed Logins: 20
Invalid Logs: 0
Total Alerts: 5
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.50 | Failed attempts: 5 | Repeated failed logins from one IP
2. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.77 | Failed attempts: 5 | Repeated failed logins from one IP
3. [HIGH] TARGETED_ACCOUNT | Target: admin | Failed attempts: 5 | Repeated failed logins against an account
4. [HIGH] TARGETED_ACCOUNT | Target: root | Failed attempts: 5 | Repeated failed logins against an account
5. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.50 | admin | Failed attempts: 5 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 1.820 ms
========================================

[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.379 s -- in com.dsla.benchmark.phase4.Phase4IntegrationTest
[INFO] Running com.dsla.benchmark.phase4.PipelineBenchmarkTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.058 s -- in com.dsla.benchmark.phase4.PipelineBenchmarkTest
[INFO] Running com.dsla.benchmark.phase4.SynchronizationBenchmarkTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.097 s -- in com.dsla.benchmark.phase4.SynchronizationBenchmarkTest
[INFO] Running com.dsla.benchmark.ResultValidatorTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.benchmark.ResultValidatorTest
[INFO] Running com.dsla.concurrent.ConcurrentAnalysisResultTest
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.055 s -- in com.dsla.concurrent.ConcurrentAnalysisResultTest
[INFO] Running com.dsla.dataset.DatasetGeneratorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.148 s -- in com.dsla.dataset.DatasetGeneratorTest
[INFO] Running com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.322 s -- in com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Running com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Running com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Running com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.024 s -- in com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Running com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.014 s -- in com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Running com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.022 s -- in com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Running com.dsla.forkjoin.LogClassificationActionTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.019 s -- in com.dsla.forkjoin.LogClassificationActionTest
[INFO] Running com.dsla.metrics.ExecutionTimerTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.metrics.ExecutionTimerTest
[INFO] Running com.dsla.model.LogEntryTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.model.LogEntryTest
[INFO] Running com.dsla.parallel.AnalysisRunnableTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.parallel.AnalysisRunnableTest
[INFO] Running com.dsla.parallel.AnalysisThreadTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.parallel.AnalysisThreadTest
[INFO] Running com.dsla.parallel.LogPartitionerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.parallel.LogPartitionerTest
[INFO] Running com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.037 s -- in com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Running com.dsla.parallel.PartialAnalysisResultTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.PartialAnalysisResultTest
[INFO] Running com.dsla.parallel.ResultMergerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.parallel.ResultMergerTest
[INFO] Running com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Running com.dsla.parser.LogParserTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.parser.LogParserTest
[INFO] Running com.dsla.Phase2IntegrationTest
Invalid records skipped: 1
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.Phase2IntegrationTest
[INFO] Running com.dsla.producerconsumer.BufferContractTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.026 s -- in com.dsla.producerconsumer.BufferContractTest
[INFO] Running com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.028 s -- in com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Running com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.320 s -- in com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Running com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.013 s -- in com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Running com.dsla.producerconsumer.QueueMessageTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.producerconsumer.QueueMessageTest
[INFO] Running com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.014 s -- in com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Running com.dsla.reader.LogReaderTest
Invalid records skipped: 1
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.023 s -- in com.dsla.reader.LogReaderTest
[INFO] Running com.dsla.ReportGeneratorTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.013 s -- in com.dsla.ReportGeneratorTest
[INFO] Running com.dsla.sequential.SequentialAnalyzerTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.sequential.SequentialAnalyzerTest
[INFO] Running com.dsla.synchronization.ConcurrentFailureMapTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.022 s -- in com.dsla.synchronization.ConcurrentFailureMapTest
[INFO] Running com.dsla.synchronization.CounterTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.052 s -- in com.dsla.synchronization.CounterTest
[INFO] Running com.dsla.ThreatDetectorTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.ThreatDetectorTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 333, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ distributed-security-log-analyzer ---
[INFO] Building jar: C:\Users\arqam\Distributed-Security-Log-Analyzer\java\target\distributed-security-log-analyzer-1.0-SNAPSHOT.jar
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  9.324 s
[INFO] Finished at: 2026-12-06T10:55:14+05:00
[INFO] ------------------------------------------------------------------------
```

## Actual automated test summary

| Metric | Result |
|---|---:|
| New Phase 5 tests passed | 92 |
| Previous tests passed | 241 |
| Combined tests passed | 333 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Packaging | BUILD SUCCESS |

**Sample SHA-256:** 0BF1215B55FB5AF744B6BF1D6B037340C8FE0CDD8C9B2CB565A3FABED4EB6AD8

### Sample - P=1 T=16 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 1
Task threshold: 16
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 15
Leaf tasks: 8
Split tasks: 7
Maximum recursion depth: 3
Processed records: 112
Minimum leaf size: 14
Maximum leaf size: 14
Average leaf size: 14.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 1
Records by worker: {ForkJoinPool-1-worker-1=112}
Leaves by worker: {ForkJoinPool-1-worker-1=8}

===== POOL MONITORING =====
Pool size at snapshot: 1
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 1
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=1, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 15
Classification depth: 3
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 10.5129 ms
Sequential analysis: 23.6180 ms
RecursiveTask execution: 10.5848 ms
Global detection: 1.5932 ms
Total ForkJoin pipeline: 18.5355 ms
RecursiveAction classification: 2.6858 ms
Observed speedup: 1.2742
Worker-normalized efficiency: 127.42%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Sample - P=2 T=16 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 2
Task threshold: 16
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 15
Leaf tasks: 8
Split tasks: 7
Maximum recursion depth: 3
Processed records: 112
Minimum leaf size: 14
Maximum leaf size: 14
Average leaf size: 14.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 2
Records by worker: {ForkJoinPool-1-worker-1=56, ForkJoinPool-1-worker-2=56}
Leaves by worker: {ForkJoinPool-1-worker-1=4, ForkJoinPool-1-worker-2=4}

===== POOL MONITORING =====
Pool size at snapshot: 2
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 2
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=2, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=2, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 15
Classification depth: 3
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.6423 ms
Sequential analysis: 23.1804 ms
RecursiveTask execution: 10.3868 ms
Global detection: 1.8270 ms
Total ForkJoin pipeline: 17.9044 ms
RecursiveAction classification: 2.7240 ms
Observed speedup: 1.2947
Worker-normalized efficiency: 64.73%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Sample - P=4 T=16 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 16
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 15
Leaf tasks: 8
Split tasks: 7
Maximum recursion depth: 3
Processed records: 112
Minimum leaf size: 14
Maximum leaf size: 14
Average leaf size: 14.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=2, ForkJoinPool-1-worker-2=2, ForkJoinPool-1-worker-3=2, ForkJoinPool-1-worker-4=2}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 15
Classification depth: 3
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.2217 ms
Sequential analysis: 23.1192 ms
RecursiveTask execution: 12.8443 ms
Global detection: 1.7865 ms
Total ForkJoin pipeline: 20.6261 ms
RecursiveAction classification: 2.4674 ms
Observed speedup: 1.1209
Worker-normalized efficiency: 28.02%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Sample - P=8 T=16 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 8
Task threshold: 16
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 15
Leaf tasks: 8
Split tasks: 7
Maximum recursion depth: 3
Processed records: 112
Minimum leaf size: 14
Maximum leaf size: 14
Average leaf size: 14.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 8
Records by worker: {ForkJoinPool-1-worker-1=14, ForkJoinPool-1-worker-2=14, ForkJoinPool-1-worker-3=14, ForkJoinPool-1-worker-4=14, ForkJoinPool-1-worker-5=14, ForkJoinPool-1-worker-6=14, ForkJoinPool-1-worker-7=14, ForkJoinPool-1-worker-8=14}
Leaves by worker: {ForkJoinPool-1-worker-1=1, ForkJoinPool-1-worker-2=1, ForkJoinPool-1-worker-3=1, ForkJoinPool-1-worker-4=1, ForkJoinPool-1-worker-5=1, ForkJoinPool-1-worker-6=1, ForkJoinPool-1-worker-7=1, ForkJoinPool-1-worker-8=1}

===== POOL MONITORING =====
Pool size at snapshot: 8
Active threads at snapshot: 1
Running threads at snapshot: 1
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 8
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=8, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=8, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 15
Classification depth: 3
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 10.5253 ms
Sequential analysis: 23.2236 ms
RecursiveTask execution: 12.6771 ms
Global detection: 2.1616 ms
Total ForkJoin pipeline: 21.8542 ms
RecursiveAction classification: 2.8824 ms
Observed speedup: 1.0627
Worker-normalized efficiency: 13.28%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Granularity - P=4 T=1 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 1
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 223
Leaf tasks: 112
Split tasks: 111
Maximum recursion depth: 7
Processed records: 112
Minimum leaf size: 1
Maximum leaf size: 1
Average leaf size: 1.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=30, ForkJoinPool-1-worker-2=26, ForkJoinPool-1-worker-3=30, ForkJoinPool-1-worker-4=26}
Leaves by worker: {ForkJoinPool-1-worker-1=30, ForkJoinPool-1-worker-2=26, ForkJoinPool-1-worker-3=30, ForkJoinPool-1-worker-4=26}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 6
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=6, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 223
Classification depth: 7
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.9592 ms
Sequential analysis: 24.8303 ms
RecursiveTask execution: 12.4134 ms
Global detection: 2.0964 ms
Total ForkJoin pipeline: 21.5610 ms
RecursiveAction classification: 3.3361 ms
Observed speedup: 1.1516
Worker-normalized efficiency: 28.79%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Granularity - P=4 T=4 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 4
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 63
Leaf tasks: 32
Split tasks: 31
Maximum recursion depth: 5
Processed records: 112
Minimum leaf size: 3
Maximum leaf size: 4
Average leaf size: 3.50

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=31, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=22, ForkJoinPool-1-worker-4=31}
Leaves by worker: {ForkJoinPool-1-worker-1=9, ForkJoinPool-1-worker-2=8, ForkJoinPool-1-worker-3=6, ForkJoinPool-1-worker-4=9}

===== POOL MONITORING =====
Pool size at snapshot: 5
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 7
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=5, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=7, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 63
Classification depth: 5
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 10.7131 ms
Sequential analysis: 22.3488 ms
RecursiveTask execution: 13.0295 ms
Global detection: 1.7195 ms
Total ForkJoin pipeline: 22.6499 ms
RecursiveAction classification: 2.7539 ms
Observed speedup: 0.9867
Worker-normalized efficiency: 24.67%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Granularity - P=4 T=8 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=4, ForkJoinPool-1-worker-2=4, ForkJoinPool-1-worker-3=4, ForkJoinPool-1-worker-4=4}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 7
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=7, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.2262 ms
Sequential analysis: 20.9829 ms
RecursiveTask execution: 11.9217 ms
Global detection: 1.5737 ms
Total ForkJoin pipeline: 20.3020 ms
RecursiveAction classification: 2.7249 ms
Observed speedup: 1.0335
Worker-normalized efficiency: 25.84%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Granularity - P=4 T=28 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 28
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 7
Leaf tasks: 4
Split tasks: 3
Maximum recursion depth: 2
Processed records: 112
Minimum leaf size: 28
Maximum leaf size: 28
Average leaf size: 28.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=1, ForkJoinPool-1-worker-2=1, ForkJoinPool-1-worker-3=1, ForkJoinPool-1-worker-4=1}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 4
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=4, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 7
Classification depth: 2
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.5431 ms
Sequential analysis: 24.7042 ms
RecursiveTask execution: 13.2997 ms
Global detection: 1.8297 ms
Total ForkJoin pipeline: 22.2236 ms
RecursiveAction classification: 2.5767 ms
Observed speedup: 1.1116
Worker-normalized efficiency: 27.79%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Granularity - P=4 T=32 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 32
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 7
Leaf tasks: 4
Split tasks: 3
Maximum recursion depth: 2
Processed records: 112
Minimum leaf size: 28
Maximum leaf size: 28
Average leaf size: 28.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=1, ForkJoinPool-1-worker-2=1, ForkJoinPool-1-worker-3=1, ForkJoinPool-1-worker-4=1}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 4
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=1, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=4, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 7
Classification depth: 2
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.6935 ms
Sequential analysis: 21.4827 ms
RecursiveTask execution: 11.1825 ms
Global detection: 1.9068 ms
Total ForkJoin pipeline: 19.3867 ms
RecursiveAction classification: 2.7284 ms
Observed speedup: 1.1081
Worker-normalized efficiency: 27.70%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Granularity - P=4 T=64 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 64
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 3
Leaf tasks: 2
Split tasks: 1
Maximum recursion depth: 1
Processed records: 112
Minimum leaf size: 56
Maximum leaf size: 56
Average leaf size: 56.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 2
Records by worker: {ForkJoinPool-1-worker-1=56, ForkJoinPool-1-worker-2=56}
Leaves by worker: {ForkJoinPool-1-worker-1=1, ForkJoinPool-1-worker-2=1}

===== POOL MONITORING =====
Pool size at snapshot: 2
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 2
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=2, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=2, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 3
Classification depth: 1
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.3710 ms
Sequential analysis: 24.1014 ms
RecursiveTask execution: 10.2810 ms
Global detection: 2.0084 ms
Total ForkJoin pipeline: 19.0503 ms
RecursiveAction classification: 2.6504 ms
Observed speedup: 1.2651
Worker-normalized efficiency: 31.63%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Granularity - P=4 T=128 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 128
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 1
Leaf tasks: 1
Split tasks: 0
Maximum recursion depth: 0
Processed records: 112
Minimum leaf size: 112
Maximum leaf size: 112
Average leaf size: 112.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 1
Records by worker: {ForkJoinPool-1-worker-1=112}
Leaves by worker: {ForkJoinPool-1-worker-1=1}

===== POOL MONITORING =====
Pool size at snapshot: 1
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 1
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=1, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 1
Classification depth: 0
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.1642 ms
Sequential analysis: 21.7105 ms
RecursiveTask execution: 8.8120 ms
Global detection: 1.7532 ms
Total ForkJoin pipeline: 17.0867 ms
RecursiveAction classification: 2.4673 ms
Observed speedup: 1.2706
Worker-normalized efficiency: 31.77%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Empty dataset - P=4 T=16 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\empty.csv
Parallelism: 4
Task threshold: 16
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 1
Leaf tasks: 1
Split tasks: 0
Maximum recursion depth: 0
Processed records: 0
Minimum leaf size: 0
Maximum leaf size: 0
Average leaf size: 0.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 1
Records by worker: {ForkJoinPool-1-worker-1=0}
Leaves by worker: {ForkJoinPool-1-worker-1=1}

===== POOL MONITORING =====
Pool size at snapshot: 1
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 1
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=1, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 0
Total records: 0
Successful logins: 0
Failed logins: 0
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {}
Failures by username: {}

===== RECURSIVE ACTION =====
Classified successful: 0
Classified failed: 0
Classified invalid: 0
Classification tasks: 1
Classification depth: 0
Classification array: []

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {}
Suspicious usernames: {}
Structured alert count: 0

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 7.8136 ms
Sequential analysis: 6.9129 ms
RecursiveTask execution: 5.6677 ms
Global detection: 0.0291 ms
Total ForkJoin pipeline: 12.6018 ms
RecursiveAction classification: 1.4134 ms
Observed speedup: 0.5486
Worker-normalized efficiency: 13.71%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Malformed dataset - P=4 T=1 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\malformed.csv
Parallelism: 4
Task threshold: 1
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 7
Leaf tasks: 4
Split tasks: 3
Maximum recursion depth: 2
Processed records: 4
Minimum leaf size: 1
Maximum leaf size: 1
Average leaf size: 1.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=1, ForkJoinPool-1-worker-2=1, ForkJoinPool-1-worker-3=1, ForkJoinPool-1-worker-4=1}
Leaves by worker: {ForkJoinPool-1-worker-1=1, ForkJoinPool-1-worker-2=1, ForkJoinPool-1-worker-3=1, ForkJoinPool-1-worker-4=1}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 4
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=4, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 4
Total records: 6
Successful logins: 2
Failed logins: 1
Reader invalid records: 2
Analysis invalid records: 1
Total invalid records: 3
Failures by IP: {192.168.1.10=1}
Failures by username: {admin=1}

===== RECURSIVE ACTION =====
Classified successful: 2
Classified failed: 1
Classified invalid: 1
Classification tasks: 7
Classification depth: 2
Classification array: [1, -1, 1, 0]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {}
Suspicious usernames: {}
Structured alert count: 0

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 17.4858 ms
Sequential analysis: 17.9233 ms
RecursiveTask execution: 9.5130 ms
Global detection: 0.2567 ms
Total ForkJoin pipeline: 16.6952 ms
RecursiveAction classification: 2.3094 ms
Observed speedup: 1.0736
Worker-normalized efficiency: 26.84%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

Invalid records skipped: 2

```

### Security threshold - P=4 T=16 F=1

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 16
Failure threshold: 1

===== RECURSIVE TASK STATISTICS =====
Total tasks: 15
Leaf tasks: 8
Split tasks: 7
Maximum recursion depth: 3
Processed records: 112
Minimum leaf size: 14
Maximum leaf size: 14
Average leaf size: 14.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=2, ForkJoinPool-1-worker-2=2, ForkJoinPool-1-worker-3=2, ForkJoinPool-1-worker-4=2}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 15
Classification depth: 3
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}
Structured alert count: 48

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.6825 ms
Sequential analysis: 22.5766 ms
RecursiveTask execution: 13.2487 ms
Global detection: 2.2556 ms
Total ForkJoin pipeline: 23.9365 ms
RecursiveAction classification: 3.4153 ms
Observed speedup: 0.9432
Worker-normalized efficiency: 23.58%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Security threshold - P=4 T=16 F=3

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 16
Failure threshold: 3

===== RECURSIVE TASK STATISTICS =====
Total tasks: 15
Leaf tasks: 8
Split tasks: 7
Maximum recursion depth: 3
Processed records: 112
Minimum leaf size: 14
Maximum leaf size: 14
Average leaf size: 14.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=2, ForkJoinPool-1-worker-2=2, ForkJoinPool-1-worker-3=2, ForkJoinPool-1-worker-4=2}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 1
Running threads at snapshot: 1
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 15
Classification depth: 3
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 10.0686 ms
Sequential analysis: 25.5367 ms
RecursiveTask execution: 11.5197 ms
Global detection: 1.8924 ms
Total ForkJoin pipeline: 19.5436 ms
RecursiveAction classification: 2.8278 ms
Observed speedup: 1.3067
Worker-normalized efficiency: 32.67%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Security threshold - P=4 T=16 F=10

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 16
Failure threshold: 10

===== RECURSIVE TASK STATISTICS =====
Total tasks: 15
Leaf tasks: 8
Split tasks: 7
Maximum recursion depth: 3
Processed records: 112
Minimum leaf size: 14
Maximum leaf size: 14
Average leaf size: 14.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=2, ForkJoinPool-1-worker-2=2, ForkJoinPool-1-worker-3=2, ForkJoinPool-1-worker-4=2}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 15
Classification depth: 3
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {}
Suspicious usernames: {}
Structured alert count: 0

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 10.1199 ms
Sequential analysis: 21.4376 ms
RecursiveTask execution: 12.3081 ms
Global detection: 1.8314 ms
Total ForkJoin pipeline: 21.2130 ms
RecursiveAction classification: 2.8884 ms
Observed speedup: 1.0106
Worker-normalized efficiency: 25.26%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Packaged JAR - P=4 T=16 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 16
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 15
Leaf tasks: 8
Split tasks: 7
Maximum recursion depth: 3
Processed records: 112
Minimum leaf size: 14
Maximum leaf size: 14
Average leaf size: 14.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=2, ForkJoinPool-1-worker-2=2, ForkJoinPool-1-worker-3=2, ForkJoinPool-1-worker-4=2}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 15
Classification depth: 3
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 5.0110 ms
Sequential analysis: 25.8829 ms
RecursiveTask execution: 10.3287 ms
Global detection: 1.8954 ms
Total ForkJoin pipeline: 18.3002 ms
RecursiveAction classification: 2.1032 ms
Observed speedup: 1.4144
Worker-normalized efficiency: 35.36%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

**Large dataset SHA-256:** B3F609DFCCF281927C1DE8BCE6A6E4D4B205150E38B283F0D3D2BA511BBE7605

### 100k synthetic - P=1 T=128 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 1
Task threshold: 128
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 2047
Leaf tasks: 1024
Split tasks: 1023
Maximum recursion depth: 10
Processed records: 100000
Minimum leaf size: 97
Maximum leaf size: 98
Average leaf size: 97.66

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 1
Records by worker: {ForkJoinPool-1-worker-1=100000}
Leaves by worker: {ForkJoinPool-1-worker-1=1024}

===== POOL MONITORING =====
Pool size at snapshot: 1
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 1
Monitoring samples: 7
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=10, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=5, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=6, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=4, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=8, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=5, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=1, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 2047
Classification depth: 10

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 77.7028 ms
Sequential analysis: 191.8794 ms
RecursiveTask execution: 92.2403 ms
Global detection: 73.1951 ms
Total ForkJoin pipeline: 174.9127 ms
RecursiveAction classification: 42.1218 ms
Observed speedup: 1.0970
Worker-normalized efficiency: 109.70%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=1 T=1024 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 1
Task threshold: 1024
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 255
Leaf tasks: 128
Split tasks: 127
Maximum recursion depth: 7
Processed records: 100000
Minimum leaf size: 781
Maximum leaf size: 782
Average leaf size: 781.25

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 1
Records by worker: {ForkJoinPool-1-worker-1=100000}
Leaves by worker: {ForkJoinPool-1-worker-1=128}

===== POOL MONITORING =====
Pool size at snapshot: 1
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 1
Monitoring samples: 6
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=1, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=4, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=2, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=4, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=2, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=1, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 255
Classification depth: 7

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 91.0698 ms
Sequential analysis: 172.4815 ms
RecursiveTask execution: 80.8551 ms
Global detection: 72.1065 ms
Total ForkJoin pipeline: 163.1908 ms
RecursiveAction classification: 45.5694 ms
Observed speedup: 1.0569
Worker-normalized efficiency: 105.69%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=1 T=8192 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 1
Task threshold: 8192
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 100000
Minimum leaf size: 6250
Maximum leaf size: 6250
Average leaf size: 6250.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 1
Records by worker: {ForkJoinPool-1-worker-1=100000}
Leaves by worker: {ForkJoinPool-1-worker-1=16}

===== POOL MONITORING =====
Pool size at snapshot: 1
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 1
Monitoring samples: 7
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=4, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=3, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=3, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=1, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=1, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=1, poolSize=1, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=1, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 31
Classification depth: 4

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 91.3886 ms
Sequential analysis: 175.5764 ms
RecursiveTask execution: 78.8411 ms
Global detection: 75.3914 ms
Total ForkJoin pipeline: 164.5855 ms
RecursiveAction classification: 42.3865 ms
Observed speedup: 1.0668
Worker-normalized efficiency: 106.68%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=2 T=128 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 2
Task threshold: 128
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 2047
Leaf tasks: 1024
Split tasks: 1023
Maximum recursion depth: 10
Processed records: 100000
Minimum leaf size: 97
Maximum leaf size: 98
Average leaf size: 97.66

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 2
Records by worker: {ForkJoinPool-1-worker-1=50878, ForkJoinPool-1-worker-2=49122}
Leaves by worker: {ForkJoinPool-1-worker-1=521, ForkJoinPool-1-worker-2=503}

===== POOL MONITORING =====
Pool size at snapshot: 3
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 2
Monitoring samples: 7
Pool sample: PoolSnapshot[parallelism=2, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=11, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=5, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=7, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=8, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=6, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=3, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=2, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 2047
Classification depth: 10

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 87.3314 ms
Sequential analysis: 206.1073 ms
RecursiveTask execution: 86.6396 ms
Global detection: 75.0192 ms
Total ForkJoin pipeline: 172.8496 ms
RecursiveAction classification: 35.8616 ms
Observed speedup: 1.1924
Worker-normalized efficiency: 59.62%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=2 T=1024 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 2
Task threshold: 1024
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 255
Leaf tasks: 128
Split tasks: 127
Maximum recursion depth: 7
Processed records: 100000
Minimum leaf size: 781
Maximum leaf size: 782
Average leaf size: 781.25

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 2
Records by worker: {ForkJoinPool-1-worker-1=50000, ForkJoinPool-1-worker-2=50000}
Leaves by worker: {ForkJoinPool-1-worker-1=64, ForkJoinPool-1-worker-2=64}

===== POOL MONITORING =====
Pool size at snapshot: 2
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 2
Monitoring samples: 6
Pool sample: PoolSnapshot[parallelism=2, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=4, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=4, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=5, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=2, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=2, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 255
Classification depth: 7

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 98.9371 ms
Sequential analysis: 177.7078 ms
RecursiveTask execution: 76.5583 ms
Global detection: 61.6548 ms
Total ForkJoin pipeline: 148.0457 ms
RecursiveAction classification: 46.8860 ms
Observed speedup: 1.2004
Worker-normalized efficiency: 60.02%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=2 T=8192 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 2
Task threshold: 8192
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 100000
Minimum leaf size: 6250
Maximum leaf size: 6250
Average leaf size: 6250.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 2
Records by worker: {ForkJoinPool-1-worker-1=50000, ForkJoinPool-1-worker-2=50000}
Leaves by worker: {ForkJoinPool-1-worker-1=8, ForkJoinPool-1-worker-2=8}

===== POOL MONITORING =====
Pool size at snapshot: 2
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 2
Monitoring samples: 4
Pool sample: PoolSnapshot[parallelism=2, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=4, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=2, runningThreads=2, queuedTasks=2, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=2, poolSize=2, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=2, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 31
Classification depth: 4

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 89.3613 ms
Sequential analysis: 187.3478 ms
RecursiveTask execution: 53.8013 ms
Global detection: 72.5686 ms
Total ForkJoin pipeline: 138.2209 ms
RecursiveAction classification: 33.0496 ms
Observed speedup: 1.3554
Worker-normalized efficiency: 67.77%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=4 T=128 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 4
Task threshold: 128
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 2047
Leaf tasks: 1024
Split tasks: 1023
Maximum recursion depth: 10
Processed records: 100000
Minimum leaf size: 97
Maximum leaf size: 98
Average leaf size: 97.66

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=24902, ForkJoinPool-1-worker-2=24512, ForkJoinPool-1-worker-3=25683, ForkJoinPool-1-worker-4=24903}
Leaves by worker: {ForkJoinPool-1-worker-1=255, ForkJoinPool-1-worker-2=251, ForkJoinPool-1-worker-3=263, ForkJoinPool-1-worker-4=255}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 6
Monitoring samples: 6
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=2, runningThreads=1, queuedTasks=10, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=20, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=13, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=14, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=15, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=6, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 2047
Classification depth: 10

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 90.1266 ms
Sequential analysis: 186.9257 ms
RecursiveTask execution: 80.4654 ms
Global detection: 78.7830 ms
Total ForkJoin pipeline: 170.6708 ms
RecursiveAction classification: 26.6163 ms
Observed speedup: 1.0952
Worker-normalized efficiency: 27.38%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=4 T=1024 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 4
Task threshold: 1024
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 255
Leaf tasks: 128
Split tasks: 127
Maximum recursion depth: 7
Processed records: 100000
Minimum leaf size: 781
Maximum leaf size: 782
Average leaf size: 781.25

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=25000, ForkJoinPool-1-worker-2=25000, ForkJoinPool-1-worker-3=25000, ForkJoinPool-1-worker-4=25000}
Leaves by worker: {ForkJoinPool-1-worker-1=32, ForkJoinPool-1-worker-2=32, ForkJoinPool-1-worker-3=32, ForkJoinPool-1-worker-4=32}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 5
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=7, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=13, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=8, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 255
Classification depth: 7

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 76.3816 ms
Sequential analysis: 178.5817 ms
RecursiveTask execution: 73.1256 ms
Global detection: 64.8366 ms
Total ForkJoin pipeline: 148.7267 ms
RecursiveAction classification: 30.8442 ms
Observed speedup: 1.2007
Worker-normalized efficiency: 30.02%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=4 T=8192 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 4
Task threshold: 8192
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 100000
Minimum leaf size: 6250
Maximum leaf size: 6250
Average leaf size: 6250.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=25000, ForkJoinPool-1-worker-2=25000, ForkJoinPool-1-worker-3=25000, ForkJoinPool-1-worker-4=25000}
Leaves by worker: {ForkJoinPool-1-worker-1=4, ForkJoinPool-1-worker-2=4, ForkJoinPool-1-worker-3=4, ForkJoinPool-1-worker-4=4}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 7
Monitoring samples: 5
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=1, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=7, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=3, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=3, runningThreads=3, queuedTasks=3, queuedSubmissions=0, estimatedSteals=1, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=7, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 31
Classification depth: 4

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 80.8004 ms
Sequential analysis: 176.2433 ms
RecursiveTask execution: 61.8295 ms
Global detection: 80.4576 ms
Total ForkJoin pipeline: 152.1125 ms
RecursiveAction classification: 22.7726 ms
Observed speedup: 1.1586
Worker-normalized efficiency: 28.97%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=8 T=128 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 8
Task threshold: 128
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 2047
Leaf tasks: 1024
Split tasks: 1023
Maximum recursion depth: 10
Processed records: 100000
Minimum leaf size: 97
Maximum leaf size: 98
Average leaf size: 97.66

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 8
Records by worker: {ForkJoinPool-1-worker-1=12109, ForkJoinPool-1-worker-2=12502, ForkJoinPool-1-worker-3=12402, ForkJoinPool-1-worker-4=13475, ForkJoinPool-1-worker-5=11719, ForkJoinPool-1-worker-6=13086, ForkJoinPool-1-worker-7=12109, ForkJoinPool-1-worker-8=12598}
Leaves by worker: {ForkJoinPool-1-worker-1=124, ForkJoinPool-1-worker-2=128, ForkJoinPool-1-worker-3=127, ForkJoinPool-1-worker-4=138, ForkJoinPool-1-worker-5=120, ForkJoinPool-1-worker-6=134, ForkJoinPool-1-worker-7=124, ForkJoinPool-1-worker-8=129}

===== POOL MONITORING =====
Pool size at snapshot: 8
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 17
Monitoring samples: 6
Pool sample: PoolSnapshot[parallelism=8, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=8, runningThreads=8, queuedTasks=36, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=8, runningThreads=8, queuedTasks=32, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=8, runningThreads=8, queuedTasks=29, queuedSubmissions=0, estimatedSteals=2, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=7, runningThreads=7, queuedTasks=14, queuedSubmissions=0, estimatedSteals=4, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=17, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 2047
Classification depth: 10

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 84.6370 ms
Sequential analysis: 177.1285 ms
RecursiveTask execution: 72.5290 ms
Global detection: 69.1828 ms
Total ForkJoin pipeline: 152.1068 ms
RecursiveAction classification: 21.8189 ms
Observed speedup: 1.1645
Worker-normalized efficiency: 14.56%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=8 T=1024 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 8
Task threshold: 1024
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 255
Leaf tasks: 128
Split tasks: 127
Maximum recursion depth: 7
Processed records: 100000
Minimum leaf size: 781
Maximum leaf size: 782
Average leaf size: 781.25

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 8
Records by worker: {ForkJoinPool-1-worker-1=10938, ForkJoinPool-1-worker-2=12500, ForkJoinPool-1-worker-3=11719, ForkJoinPool-1-worker-4=12501, ForkJoinPool-1-worker-5=14062, ForkJoinPool-1-worker-6=11718, ForkJoinPool-1-worker-7=13281, ForkJoinPool-1-worker-8=13281}
Leaves by worker: {ForkJoinPool-1-worker-1=14, ForkJoinPool-1-worker-2=16, ForkJoinPool-1-worker-3=15, ForkJoinPool-1-worker-4=16, ForkJoinPool-1-worker-5=18, ForkJoinPool-1-worker-6=15, ForkJoinPool-1-worker-7=17, ForkJoinPool-1-worker-8=17}

===== POOL MONITORING =====
Pool size at snapshot: 8
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 18
Monitoring samples: 4
Pool sample: PoolSnapshot[parallelism=8, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=1, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=8, runningThreads=8, queuedTasks=12, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=7, runningThreads=7, queuedTasks=3, queuedSubmissions=0, estimatedSteals=3, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=18, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 255
Classification depth: 7

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 76.1210 ms
Sequential analysis: 170.9410 ms
RecursiveTask execution: 47.2687 ms
Global detection: 79.6643 ms
Total ForkJoin pipeline: 140.8034 ms
RecursiveAction classification: 25.7797 ms
Observed speedup: 1.2140
Worker-normalized efficiency: 15.18%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### 100k synthetic - P=8 T=8192 F=5

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase5-80c2715a1ae7444b897106f39d7630e5\auth-100k.csv
Parallelism: 8
Task threshold: 8192
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 100000
Minimum leaf size: 6250
Maximum leaf size: 6250
Average leaf size: 6250.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 8
Records by worker: {ForkJoinPool-1-worker-1=12500, ForkJoinPool-1-worker-2=12500, ForkJoinPool-1-worker-3=12500, ForkJoinPool-1-worker-4=12500, ForkJoinPool-1-worker-5=12500, ForkJoinPool-1-worker-6=12500, ForkJoinPool-1-worker-7=12500, ForkJoinPool-1-worker-8=12500}
Leaves by worker: {ForkJoinPool-1-worker-1=2, ForkJoinPool-1-worker-2=2, ForkJoinPool-1-worker-3=2, ForkJoinPool-1-worker-4=2, ForkJoinPool-1-worker-5=2, ForkJoinPool-1-worker-6=2, ForkJoinPool-1-worker-7=2, ForkJoinPool-1-worker-8=2}

===== POOL MONITORING =====
Pool size at snapshot: 8
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 10
Monitoring samples: 4
Pool sample: PoolSnapshot[parallelism=8, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=8, runningThreads=8, queuedTasks=7, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=8, runningThreads=8, queuedTasks=0, queuedSubmissions=0, estimatedSteals=2, quiescent=false]
Pool sample: PoolSnapshot[parallelism=8, poolSize=8, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=10, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 100000
Total records: 100000
Successful logins: 80000
Failed logins: 20000
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== RECURSIVE ACTION =====
Classified successful: 80000
Classified failed: 20000
Classified invalid: 0
Classification tasks: 31
Classification depth: 4

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 80.8284 ms
Sequential analysis: 175.9418 ms
RecursiveTask execution: 34.9327 ms
Global detection: 79.1110 ms
Total ForkJoin pipeline: 122.5763 ms
RecursiveAction classification: 22.2001 ms
Observed speedup: 1.4354
Worker-normalized efficiency: 17.94%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

## Repeated execution validation

### Repeated execution 1 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=35, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=21, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=5, ForkJoinPool-1-worker-2=4, ForkJoinPool-1-worker-3=3, ForkJoinPool-1-worker-4=4}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 6
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=6, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.5149 ms
Sequential analysis: 22.9721 ms
RecursiveTask execution: 14.8767 ms
Global detection: 1.9342 ms
Total ForkJoin pipeline: 23.0570 ms
RecursiveAction classification: 2.7598 ms
Observed speedup: 0.9963
Worker-normalized efficiency: 24.91%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Repeated execution 2 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=21, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=21, ForkJoinPool-1-worker-4=42}
Leaves by worker: {ForkJoinPool-1-worker-1=3, ForkJoinPool-1-worker-2=4, ForkJoinPool-1-worker-3=3, ForkJoinPool-1-worker-4=6}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 7
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=7, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 27.9321 ms
Sequential analysis: 32.8338 ms
RecursiveTask execution: 12.1055 ms
Global detection: 1.8642 ms
Total ForkJoin pipeline: 20.4709 ms
RecursiveAction classification: 2.5674 ms
Observed speedup: 1.6039
Worker-normalized efficiency: 40.10%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Repeated execution 3 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=4, ForkJoinPool-1-worker-2=4, ForkJoinPool-1-worker-3=4, ForkJoinPool-1-worker-4=4}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=0, queuedTasks=0, queuedSubmissions=1, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.5747 ms
Sequential analysis: 23.3264 ms
RecursiveTask execution: 14.3854 ms
Global detection: 1.6748 ms
Total ForkJoin pipeline: 23.1752 ms
RecursiveAction classification: 3.1040 ms
Observed speedup: 1.0065
Worker-normalized efficiency: 25.16%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Repeated execution 4 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=35, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=21, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=5, ForkJoinPool-1-worker-2=4, ForkJoinPool-1-worker-3=3, ForkJoinPool-1-worker-4=4}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 10.6080 ms
Sequential analysis: 22.5978 ms
RecursiveTask execution: 14.8683 ms
Global detection: 1.7641 ms
Total ForkJoin pipeline: 23.4494 ms
RecursiveAction classification: 2.5445 ms
Observed speedup: 0.9637
Worker-normalized efficiency: 24.09%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Repeated execution 5 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=35, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=21}
Leaves by worker: {ForkJoinPool-1-worker-1=5, ForkJoinPool-1-worker-2=4, ForkJoinPool-1-worker-3=4, ForkJoinPool-1-worker-4=3}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 3
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=4, runningThreads=4, queuedTasks=3, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 16.6270 ms
Sequential analysis: 58.1235 ms
RecursiveTask execution: 24.0410 ms
Global detection: 2.0537 ms
Total ForkJoin pipeline: 38.3236 ms
RecursiveAction classification: 3.4297 ms
Observed speedup: 1.5167
Worker-normalized efficiency: 37.92%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Repeated execution 6 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=35, ForkJoinPool-1-worker-2=28, ForkJoinPool-1-worker-3=21, ForkJoinPool-1-worker-4=28}
Leaves by worker: {ForkJoinPool-1-worker-1=5, ForkJoinPool-1-worker-2=4, ForkJoinPool-1-worker-3=3, ForkJoinPool-1-worker-4=4}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=0, queuedTasks=0, queuedSubmissions=1, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.0816 ms
Sequential analysis: 23.2221 ms
RecursiveTask execution: 12.5488 ms
Global detection: 1.9976 ms
Total ForkJoin pipeline: 21.9382 ms
RecursiveAction classification: 3.4463 ms
Observed speedup: 1.0585
Worker-normalized efficiency: 26.46%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Repeated execution 7 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=21, ForkJoinPool-1-worker-2=21, ForkJoinPool-1-worker-3=28, ForkJoinPool-1-worker-4=42}
Leaves by worker: {ForkJoinPool-1-worker-1=3, ForkJoinPool-1-worker-2=3, ForkJoinPool-1-worker-3=4, ForkJoinPool-1-worker-4=6}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 7
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=7, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 9.6456 ms
Sequential analysis: 22.3188 ms
RecursiveTask execution: 13.6240 ms
Global detection: 1.8066 ms
Total ForkJoin pipeline: 22.8581 ms
RecursiveAction classification: 2.6718 ms
Observed speedup: 0.9764
Worker-normalized efficiency: 24.41%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Repeated execution 8 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=35, ForkJoinPool-1-worker-3=14, ForkJoinPool-1-worker-4=35}
Leaves by worker: {ForkJoinPool-1-worker-1=4, ForkJoinPool-1-worker-2=5, ForkJoinPool-1-worker-3=2, ForkJoinPool-1-worker-4=5}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 1
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 6
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=1, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=6, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 10.6249 ms
Sequential analysis: 23.2315 ms
RecursiveTask execution: 12.7887 ms
Global detection: 1.9240 ms
Total ForkJoin pipeline: 21.9676 ms
RecursiveAction classification: 2.7690 ms
Observed speedup: 1.0575
Worker-normalized efficiency: 26.44%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Repeated execution 9 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=28, ForkJoinPool-1-worker-2=35, ForkJoinPool-1-worker-3=14, ForkJoinPool-1-worker-4=35}
Leaves by worker: {ForkJoinPool-1-worker-1=4, ForkJoinPool-1-worker-2=5, ForkJoinPool-1-worker-3=2, ForkJoinPool-1-worker-4=5}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 6
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=6, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 10.2741 ms
Sequential analysis: 24.0299 ms
RecursiveTask execution: 16.7374 ms
Global detection: 1.9341 ms
Total ForkJoin pipeline: 25.8238 ms
RecursiveAction classification: 2.7698 ms
Observed speedup: 0.9305
Worker-normalized efficiency: 23.26%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

### Repeated execution 10 - PASS

```text
========================================
DSLA - PHASE 5 FORK/JOIN DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Parallelism: 4
Task threshold: 8
Failure threshold: 5

===== RECURSIVE TASK STATISTICS =====
Total tasks: 31
Leaf tasks: 16
Split tasks: 15
Maximum recursion depth: 4
Processed records: 112
Minimum leaf size: 7
Maximum leaf size: 7
Average leaf size: 7.00

===== WORKER LOAD DISTRIBUTION =====
Participating workers: 4
Records by worker: {ForkJoinPool-1-worker-1=35, ForkJoinPool-1-worker-2=35, ForkJoinPool-1-worker-3=21, ForkJoinPool-1-worker-4=21}
Leaves by worker: {ForkJoinPool-1-worker-1=5, ForkJoinPool-1-worker-2=5, ForkJoinPool-1-worker-3=3, ForkJoinPool-1-worker-4=3}

===== POOL MONITORING =====
Pool size at snapshot: 4
Active threads at snapshot: 0
Running threads at snapshot: 0
Queued tasks at snapshot: 0
Queued submissions at snapshot: 0
Estimated steal count: 5
Monitoring samples: 2
Pool sample: PoolSnapshot[parallelism=4, poolSize=1, activeThreads=1, runningThreads=1, queuedTasks=0, queuedSubmissions=0, estimatedSteals=0, quiescent=false]
Pool sample: PoolSnapshot[parallelism=4, poolSize=4, activeThreads=0, runningThreads=0, queuedTasks=0, queuedSubmissions=0, estimatedSteals=5, quiescent=true]

===== MERGED SECURITY STATISTICS =====
Input list records: 112
Total records: 112
Successful logins: 77
Failed logins: 35
Reader invalid records: 0
Analysis invalid records: 0
Total invalid records: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== RECURSIVE ACTION =====
Classified successful: 77
Classified failed: 35
Classified invalid: 0
Classification tasks: 31
Classification depth: 4
Classification array: [1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, -1, 1, 1, 1]

===== GLOBAL THREAT DETECTION =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

===== CORRECTNESS VALIDATION =====
Statistics match sequential: true
Complete security results match: true
RecursiveAction classification match: true
Task tree valid: true
Action tree valid: true
Both pools terminated: true

===== PERFORMANCE =====
CSV reading: 10.6468 ms
Sequential analysis: 23.0199 ms
RecursiveTask execution: 14.7116 ms
Global detection: 1.8308 ms
Total ForkJoin pipeline: 24.2877 ms
RecursiveAction classification: 3.0813 ms
Observed speedup: 0.9478
Worker-normalized efficiency: 23.70%
Timing note: single-run measurements include monitoring and pool lifecycle.
Phase 5 demonstration completed.

```

## Invalid configuration validation

### Invalid P=0 T=16 F=5 - PASS

```text

Exception in thread "main" java.lang.IllegalArgumentException: Parallelism must be between 1 and 32767
at com.dsla.forkjoin.ForkJoinConfiguration.<init>(ForkJoinConfiguration.java:20)
at com.dsla.forkjoin.ForkJoinDemo.main(ForkJoinDemo.java:39)

```

### Invalid P=-1 T=16 F=5 - PASS

```text

Exception in thread "main" java.lang.IllegalArgumentException: Parallelism must be between 1 and 32767
at com.dsla.forkjoin.ForkJoinConfiguration.<init>(ForkJoinConfiguration.java:20)
at com.dsla.forkjoin.ForkJoinDemo.main(ForkJoinDemo.java:39)

```

### Invalid P=4 T=0 F=5 - PASS

```text

Exception in thread "main" java.lang.IllegalArgumentException: Task threshold must be positive
at com.dsla.forkjoin.ForkJoinConfiguration.<init>(ForkJoinConfiguration.java:27)
at com.dsla.forkjoin.ForkJoinDemo.main(ForkJoinDemo.java:39)

```

### Invalid P=4 T=-1 F=5 - PASS

```text

Exception in thread "main" java.lang.IllegalArgumentException: Task threshold must be positive
at com.dsla.forkjoin.ForkJoinConfiguration.<init>(ForkJoinConfiguration.java:27)
at com.dsla.forkjoin.ForkJoinDemo.main(ForkJoinDemo.java:39)

```

### Invalid P=4 T=16 F=0 - PASS

```text

Exception in thread "main" java.lang.IllegalArgumentException: Failure threshold must be positive
at com.dsla.forkjoin.ForkJoinConfiguration.<init>(ForkJoinConfiguration.java:34)
at com.dsla.forkjoin.ForkJoinDemo.main(ForkJoinDemo.java:39)

```

### Invalid P=4 T=16 F=-1 - PASS

```text

Exception in thread "main" java.lang.IllegalArgumentException: Failure threshold must be positive
at com.dsla.forkjoin.ForkJoinConfiguration.<init>(ForkJoinConfiguration.java:34)
at com.dsla.forkjoin.ForkJoinDemo.main(ForkJoinDemo.java:39)

```

## Actual execution and performance summary

| Dataset | P | T | F | Records | Success | Failed | Invalid | Tasks | Leaves | Depth | Min leaf | Max leaf | Workers | Steals | Alerts | Read | Sequential | Recursive | Detection | Pipeline | Action | Speedup | Efficiency | Result |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Sample | 1 | 16 | 5 | 112 | 77 | 35 | 0 | 15 | 8 | 3 | 14 | 14 | 1 | 1 | 9 | 10.5129 ms | 23.6180 ms | 10.5848 ms | 1.5932 ms | 18.5355 ms | 2.6858 ms | 1.2742 | 127.42% | PASS |
| Sample | 2 | 16 | 5 | 112 | 77 | 35 | 0 | 15 | 8 | 3 | 14 | 14 | 2 | 2 | 9 | 9.6423 ms | 23.1804 ms | 10.3868 ms | 1.8270 ms | 17.9044 ms | 2.7240 ms | 1.2947 | 64.73% | PASS |
| Sample | 4 | 16 | 5 | 112 | 77 | 35 | 0 | 15 | 8 | 3 | 14 | 14 | 4 | 5 | 9 | 9.2217 ms | 23.1192 ms | 12.8443 ms | 1.7865 ms | 20.6261 ms | 2.4674 ms | 1.1209 | 28.02% | PASS |
| Sample | 8 | 16 | 5 | 112 | 77 | 35 | 0 | 15 | 8 | 3 | 14 | 14 | 8 | 8 | 9 | 10.5253 ms | 23.2236 ms | 12.6771 ms | 2.1616 ms | 21.8542 ms | 2.8824 ms | 1.0627 | 13.28% | PASS |
| Granularity | 4 | 1 | 5 | 112 | 77 | 35 | 0 | 223 | 112 | 7 | 1 | 1 | 4 | 6 | 9 | 9.9592 ms | 24.8303 ms | 12.4134 ms | 2.0964 ms | 21.5610 ms | 3.3361 ms | 1.1516 | 28.79% | PASS |
| Granularity | 4 | 4 | 5 | 112 | 77 | 35 | 0 | 63 | 32 | 5 | 3 | 4 | 4 | 7 | 9 | 10.7131 ms | 22.3488 ms | 13.0295 ms | 1.7195 ms | 22.6499 ms | 2.7539 ms | 0.9867 | 24.67% | PASS |
| Granularity | 4 | 8 | 5 | 112 | 77 | 35 | 0 | 31 | 16 | 4 | 7 | 7 | 4 | 7 | 9 | 9.2262 ms | 20.9829 ms | 11.9217 ms | 1.5737 ms | 20.3020 ms | 2.7249 ms | 1.0335 | 25.84% | PASS |
| Granularity | 4 | 28 | 5 | 112 | 77 | 35 | 0 | 7 | 4 | 2 | 28 | 28 | 4 | 4 | 9 | 9.5431 ms | 24.7042 ms | 13.2997 ms | 1.8297 ms | 22.2236 ms | 2.5767 ms | 1.1116 | 27.79% | PASS |
| Granularity | 4 | 32 | 5 | 112 | 77 | 35 | 0 | 7 | 4 | 2 | 28 | 28 | 4 | 4 | 9 | 9.6935 ms | 21.4827 ms | 11.1825 ms | 1.9068 ms | 19.3867 ms | 2.7284 ms | 1.1081 | 27.70% | PASS |
| Granularity | 4 | 64 | 5 | 112 | 77 | 35 | 0 | 3 | 2 | 1 | 56 | 56 | 2 | 2 | 9 | 9.3710 ms | 24.1014 ms | 10.2810 ms | 2.0084 ms | 19.0503 ms | 2.6504 ms | 1.2651 | 31.63% | PASS |
| Granularity | 4 | 128 | 5 | 112 | 77 | 35 | 0 | 1 | 1 | 0 | 112 | 112 | 1 | 1 | 9 | 9.1642 ms | 21.7105 ms | 8.8120 ms | 1.7532 ms | 17.0867 ms | 2.4673 ms | 1.2706 | 31.77% | PASS |
| Empty dataset | 4 | 16 | 5 | 0 | 0 | 0 | 0 | 1 | 1 | 0 | 0 | 0 | 1 | 1 | 0 | 7.8136 ms | 6.9129 ms | 5.6677 ms | 0.0291 ms | 12.6018 ms | 1.4134 ms | 0.5486 | 13.71% | PASS |
| Malformed dataset | 4 | 1 | 5 | 6 | 2 | 1 | 3 | 7 | 4 | 2 | 1 | 1 | 4 | 4 | 0 | 17.4858 ms | 17.9233 ms | 9.5130 ms | 0.2567 ms | 16.6952 ms | 2.3094 ms | 1.0736 | 26.84% | PASS |
| Security threshold | 4 | 16 | 1 | 112 | 77 | 35 | 0 | 15 | 8 | 3 | 14 | 14 | 4 | 5 | 48 | 9.6825 ms | 22.5766 ms | 13.2487 ms | 2.2556 ms | 23.9365 ms | 3.4153 ms | 0.9432 | 23.58% | PASS |
| Security threshold | 4 | 16 | 3 | 112 | 77 | 35 | 0 | 15 | 8 | 3 | 14 | 14 | 4 | 5 | 9 | 10.0686 ms | 25.5367 ms | 11.5197 ms | 1.8924 ms | 19.5436 ms | 2.8278 ms | 1.3067 | 32.67% | PASS |
| Security threshold | 4 | 16 | 10 | 112 | 77 | 35 | 0 | 15 | 8 | 3 | 14 | 14 | 4 | 5 | 0 | 10.1199 ms | 21.4376 ms | 12.3081 ms | 1.8314 ms | 21.2130 ms | 2.8884 ms | 1.0106 | 25.26% | PASS |
| Packaged JAR | 4 | 16 | 5 | 112 | 77 | 35 | 0 | 15 | 8 | 3 | 14 | 14 | 4 | 5 | 9 | 5.0110 ms | 25.8829 ms | 10.3287 ms | 1.8954 ms | 18.3002 ms | 2.1032 ms | 1.4144 | 35.36% | PASS |
| 100k synthetic | 1 | 128 | 5 | 100000 | 80000 | 20000 | 0 | 2047 | 1024 | 10 | 97 | 98 | 1 | 1 | 140 | 77.7028 ms | 191.8794 ms | 92.2403 ms | 73.1951 ms | 174.9127 ms | 42.1218 ms | 1.0970 | 109.70% | PASS |
| 100k synthetic | 1 | 1024 | 5 | 100000 | 80000 | 20000 | 0 | 255 | 128 | 7 | 781 | 782 | 1 | 1 | 140 | 91.0698 ms | 172.4815 ms | 80.8551 ms | 72.1065 ms | 163.1908 ms | 45.5694 ms | 1.0569 | 105.69% | PASS |
| 100k synthetic | 1 | 8192 | 5 | 100000 | 80000 | 20000 | 0 | 31 | 16 | 4 | 6250 | 6250 | 1 | 1 | 140 | 91.3886 ms | 175.5764 ms | 78.8411 ms | 75.3914 ms | 164.5855 ms | 42.3865 ms | 1.0668 | 106.68% | PASS |
| 100k synthetic | 2 | 128 | 5 | 100000 | 80000 | 20000 | 0 | 2047 | 1024 | 10 | 97 | 98 | 2 | 2 | 140 | 87.3314 ms | 206.1073 ms | 86.6396 ms | 75.0192 ms | 172.8496 ms | 35.8616 ms | 1.1924 | 59.62% | PASS |
| 100k synthetic | 2 | 1024 | 5 | 100000 | 80000 | 20000 | 0 | 255 | 128 | 7 | 781 | 782 | 2 | 2 | 140 | 98.9371 ms | 177.7078 ms | 76.5583 ms | 61.6548 ms | 148.0457 ms | 46.8860 ms | 1.2004 | 60.02% | PASS |
| 100k synthetic | 2 | 8192 | 5 | 100000 | 80000 | 20000 | 0 | 31 | 16 | 4 | 6250 | 6250 | 2 | 2 | 140 | 89.3613 ms | 187.3478 ms | 53.8013 ms | 72.5686 ms | 138.2209 ms | 33.0496 ms | 1.3554 | 67.77% | PASS |
| 100k synthetic | 4 | 128 | 5 | 100000 | 80000 | 20000 | 0 | 2047 | 1024 | 10 | 97 | 98 | 4 | 6 | 140 | 90.1266 ms | 186.9257 ms | 80.4654 ms | 78.7830 ms | 170.6708 ms | 26.6163 ms | 1.0952 | 27.38% | PASS |
| 100k synthetic | 4 | 1024 | 5 | 100000 | 80000 | 20000 | 0 | 255 | 128 | 7 | 781 | 782 | 4 | 5 | 140 | 76.3816 ms | 178.5817 ms | 73.1256 ms | 64.8366 ms | 148.7267 ms | 30.8442 ms | 1.2007 | 30.02% | PASS |
| 100k synthetic | 4 | 8192 | 5 | 100000 | 80000 | 20000 | 0 | 31 | 16 | 4 | 6250 | 6250 | 4 | 7 | 140 | 80.8004 ms | 176.2433 ms | 61.8295 ms | 80.4576 ms | 152.1125 ms | 22.7726 ms | 1.1586 | 28.97% | PASS |
| 100k synthetic | 8 | 128 | 5 | 100000 | 80000 | 20000 | 0 | 2047 | 1024 | 10 | 97 | 98 | 8 | 17 | 140 | 84.6370 ms | 177.1285 ms | 72.5290 ms | 69.1828 ms | 152.1068 ms | 21.8189 ms | 1.1645 | 14.56% | PASS |
| 100k synthetic | 8 | 1024 | 5 | 100000 | 80000 | 20000 | 0 | 255 | 128 | 7 | 781 | 782 | 8 | 18 | 140 | 76.1210 ms | 170.9410 ms | 47.2687 ms | 79.6643 ms | 140.8034 ms | 25.7797 ms | 1.2140 | 15.18% | PASS |
| 100k synthetic | 8 | 8192 | 5 | 100000 | 80000 | 20000 | 0 | 31 | 16 | 4 | 6250 | 6250 | 8 | 10 | 140 | 80.8284 ms | 175.9418 ms | 34.9327 ms | 79.1110 ms | 122.5763 ms | 22.2001 ms | 1.4354 | 17.94% | PASS |

## Git contribution history

### Branch commits

```text
b89bba9 Muhammad Arqam test(forkjoin): automate regression testing execution experiments and Markdown evidence
a8bed4d Muhammad Arqam feat(forkjoin): demonstrate recursive analysis classification monitoring and security validation
158b566 Muhammad Arqam test(forkjoin): validate recursive analyzer security equivalence edge cases and classification
0cf5415 Muhammad Arqam test(forkjoin): verify pool monitoring worker failures interruption and termination
5bd5d6a Muhammad Arqam feat(forkjoin): integrate recursive processing classification and compatible global threat detection
aa412e0 Muhammad Arqam feat(forkjoin): expose recursive execution security results and performance statistics
8a86d28 Muhammad Arqam feat(forkjoin): manage dedicated pools work-stealing monitoring cancellation and shutdown
9127f8d Muhammad Arqam test(forkjoin): verify RecursiveAction classification boundaries ordering and cancellation
41df66f Muhammad Arqam feat(forkjoin): implement RecursiveAction parallel record classification
bba7ecd Muhammad Arqam test(forkjoin): validate recursive splitting boundaries aggregation and cancellation
160bbee Muhammad Arqam feat(forkjoin): implement recursive divide-and-conquer log analysis with fork and join
4a40713 Muhammad Arqam test(forkjoin): verify concurrent counters recursion depth and task statistics
34fee98 Muhammad Arqam feat(forkjoin): collect thread-safe task depth granularity and worker statistics
937497e Muhammad Arqam test(forkjoin): verify range analysis invalid records immutable results and merging
9294913 Muhammad Arqam feat(forkjoin): implement immutable range-based analysis and result reduction
743f7b1 Muhammad Arqam test(forkjoin): validate configuration defaults and parameter boundaries
72cadbb Muhammad Arqam feat(forkjoin): add configurable parallelism and decomposition thresholds
```

## Validation conclusion

- New Phase 5 tests passed: 92
- Combined automated tests passed: 333
- Practical configurations passed: 29
- Repeated execution checks passed: 10
- Invalid configuration checks passed: 6
- Largest dataset validated: 100000 records
- RecursiveTask statistics matched sequential statistics.
- Complete structured security equivalence passed.
- RecursiveAction preserved record order and classification.
- Recursive task-tree consistency checks passed.
- Both dedicated pools terminated in every successful run.
- Final global detection remains sequential.
- Controlled performance optimization remains a separate task.
