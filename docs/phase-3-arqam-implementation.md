# Phase 3 — Java Multithreading

**Project:** Distributed Security Log Analyzer (DSLA)  
**Contributor:** Muhammad Arqam  
**Branch:** `arqam/phase-3-multithreading`  
**Validation date:** 2 December 2026 (PKT)

## 1. Objective

Implement balanced log partitioning, independent Thread and Runnable workers, lifecycle management and partial result reduction while retaining the Phase 2 sequential threat detector and reporting interfaces.

## 2. Implementation

All new core classes are under `java/src/main/java/com/dsla/parallel/`; corresponding tests are under `java/src/test/java/com/dsla/parallel/`.

| Component | Responsibility |
|---|---|
| LogPartitioner | Balanced contiguous, read-only partitions; caps workers at record count |
| PartialAnalysisResult | Immutable local counts, failure maps and ordered records |
| AnalysisRunnable | Runnable worker; atomic single-execution guard, result and failure visibility |
| AnalysisThread | Thread subclass delegating to the same worker logic |
| ThreadLifecycleManager | Starts all workers before joining; cooperative interruption and cleanup |
| ResultMerger | Adds counts and maps, checks partition IDs and reconstructs input order |
| MultithreadedAnalyzer | Coordinates both worker modes and exposes partial, merged and final results |
| ParallelDemo | Independent execution and timing demonstration |

## 3. Architecture and PDC concepts

`LogReader → LogPartitioner → Thread/Runnable workers → join() → ResultMerger → SequentialAnalyzer → AnalysisResult`

Data decomposition assigns contiguous records evenly. Each worker counts successes and failures using private counters and maps, avoiding races on shared counting state. Immutable results are published to the coordinator after joining. `AtomicBoolean` guards single execution; volatile fields and thread completion provide visibility. Java thread states include NEW, RUNNABLE, BLOCKED, WAITING, TIMED_WAITING and TERMINATED; workers normally start in NEW and finish in TERMINATED, while a joining coordinator may wait. Interruptions request cooperative cancellation. Counts are reduced by addition; original order is preserved for global detection. The implementation demonstrates data parallelism, concurrency, load balancing by record count, thread confinement, atomic operations, reduction and parallel overhead.

The final security result is produced by replaying ordered records through the existing sequential analyzer, not by constructing an AnalysisResult from merged counts. This preserves cross-partition and time-dependent detection semantics at the cost of repeated processing. The original sequential mode is retained. See [interface contract](phase-3-parallel-interface.md).

## 4. Build and automated tests

Java release 17; artifact `com.dsla:distributed-security-log-analyzer:1.0-SNAPSHOT`; compiler plugin 3.13.0; Surefire 3.2.5; JUnit Platform provider. Clean build compiled 18 application and 15 test source files.

| Phase 3 test class | Passed | Elapsed (s), targeted run |
|---|---:|---:|
| AnalysisRunnableTest | 5/5 | 0.059 |
| AnalysisThreadTest | 5/5 | 0.008 |
| LogPartitionerTest | 7/7 | 0.012 |
| MultithreadedAnalyzerTest | 13/13 | 0.081 |
| PartialAnalysisResultTest | 6/6 | 0.009 |
| ResultMergerTest | 7/7 | 0.013 |
| ThreadLifecycleManagerTest | 6/6 | 0.025 |
| Total | 49/49 | 0.207 (sum of class timings) |

| Existing regression test class | Passed |
|---|---:|
| ExecutionTimerTest | 4/4 |
| LogEntryTest | 3/3 |
| LogParserTest | 6/6 |
| Phase2IntegrationTest | 1/1 |
| LogReaderTest | 5/5 |
| ReportGeneratorTest | 4/4 |
| SequentialAnalyzerTest | 8/8 |
| ThreatDetectorTest | 12/12 |
| Total | 43/43 |

| Maven operation | Tests passed | Failures | Errors | Skipped | Total build time | Status |
|---|---:|---:|---:|---:|---:|---|
| clean test | 92 | 0 | 0 | 0 | 3.874 s | BUILD SUCCESS |
| Targeted Phase 3 tests | 49 | 0 | 0 | 0 | 2.001 s | BUILD SUCCESS |
| clean package | 92 | 0 | 0 | 0 | 4.655 s | BUILD SUCCESS |

The full regression run finished at 09:58:42 PKT; targeted tests finished at 09:59:20 PKT. Invalid-record skip messages during reader and integration tests were expected test behavior, not Maven failures. The JAR build reported `java/target/distributed-security-log-analyzer-1.0-SNAPSHOT.jar`.

## 5. Reproduction commands

From the repository root in PowerShell:

```powershell
mvn -f java/pom.xml clean test
mvn -f java/pom.xml "-Dtest=LogPartitionerTest,PartialAnalysisResultTest,AnalysisRunnableTest,AnalysisThreadTest,ThreadLifecycleManagerTest,ResultMergerTest,MultithreadedAnalyzerTest" test
mvn -f java/pom.xml clean package
foreach ($n in @(1,2,4,8)) {
    java -cp java/target/classes com.dsla.parallel.ParallelDemo datasets/sample/auth_sample.csv $n RUNNABLE
}
java -cp java/target/classes com.dsla.parallel.ParallelDemo datasets/sample/auth_sample.csv 4 THREAD
```

The demo outputs worker counts, merged statistics, final suspicious maps, core sequential equivalence and elapsed times. The observed executions used the compiled classes; packaging was separately verified.

## 6. Sample dataset results

`datasets/sample/auth_sample.csv` yielded 112 records: 77 successful (68.75%), 35 failed (31.25%), and zero other statuses. All five observed configurations returned the same totals and suspicious maps and printed `Core sequential/parallel results match: true`.

| Suspicious IP | Failures | Suspicious username | Failures |
|---|---:|---|---:|
| 10.0.0.21 | 5 | admin | 6 |
| 10.0.0.23 | 5 | ali | 5 |
| 203.0.113.50 | 6 | fatima | 7 |
| 203.0.113.77 | 6 | root | 5 |

These are suspicious-map entries, not a count of distinct attacks or structured alerts. The remaining failed-IP counts were 2 each for 10.0.0.31, 10.0.0.32, 172.16.0.8 and 192.168.1.20; 1 each for 198.51.100.11 through 198.51.100.15. Remaining failed-username counts were 2 each for bilal and hamza; 1 each for admin2, backup, operator, mahnoor, guest, usman, test and service.

## 7. Worker partition results

| Mode | Workers | Partition ID | Total | Success | Failed | Other |
|---|---:|---:|---:|---:|---:|---:|
| Runnable | 1 | 0 | 112 | 77 | 35 | 0 |
| Runnable | 2 | 0 | 56 | 30 | 26 | 0 |
| Runnable | 2 | 1 | 56 | 47 | 9 | 0 |
| Runnable / Thread | 4 | 0 | 28 | 21 | 7 | 0 |
| Runnable / Thread | 4 | 1 | 28 | 9 | 19 | 0 |
| Runnable / Thread | 4 | 2 | 28 | 23 | 5 | 0 |
| Runnable / Thread | 4 | 3 | 28 | 24 | 4 | 0 |
| Runnable | 8 | 0 | 14 | 10 | 4 | 0 |
| Runnable | 8 | 1 | 14 | 11 | 3 | 0 |
| Runnable | 8 | 2 | 14 | 9 | 5 | 0 |
| Runnable | 8 | 3 | 14 | 0 | 14 | 0 |
| Runnable | 8 | 4 | 14 | 11 | 3 | 0 |
| Runnable | 8 | 5 | 14 | 12 | 2 | 0 |
| Runnable | 8 | 6 | 14 | 11 | 3 | 0 |
| Runnable | 8 | 7 | 14 | 13 | 1 | 0 |

Every configuration merged to 112 records, 77 successes and 35 failures. Equal partition sizes do not guarantee equal computation costs, as failed records require additional map operations.

## 8. Sample performance measurements

All values are observed single-run console measurements, not averaged benchmarks. Requested and actual worker counts matched. Time excludes CSV reading.

| Mode | Workers | Sequential ms | Partition + workers ms | Merge ms | Global detection ms | Total pipeline ms | Speedup | Efficiency |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Runnable | 1 | 19.1637 | 5.8648 | 3.0801 | 2.3016 | 11.2472 | 1.7039 | 170.39% |
| Runnable | 2 | 19.0223 | 5.3614 | 2.8659 | 2.2903 | 10.5180 | 1.8085 | 90.43% |
| Runnable | 4 | 21.3499 | 6.5337 | 3.1917 | 2.2025 | 11.9284 | 1.7898 | 44.75% |
| Runnable | 8 | 19.2970 | 6.7912 | 3.4021 | 2.4547 | 12.6485 | 1.5256 | 19.07% |
| Thread | 4 | 19.3899 | 5.6975 | 3.3192 | 2.5621 | 11.5795 | 1.6745 | 41.86% |

Speedup = sequential time / pipeline time. Worker-normalized efficiency = speedup / actual worker count × 100. For two Runnable workers, 19.0223 / 10.5180 ≈ 1.8085 and efficiency ≈ 90.43%. The two-worker Runnable configuration had the lowest observed sample pipeline time. The one-worker 170.39% figure is retained as measured, not interpreted as hardware utilization. Sequential execution ran first, so JVM warm-up and class loading may favor the second run. No reliable scaling claim follows from these timings.

## 9. Large synthetic dataset validation

Temporary dataset: `%TEMP%/dsla-phase3-100k.csv`. The generator uses timestamps one second apart, IP suffix `(i % 200)+1`, username `user(i % 500)`, and FAILED when `i % 5 == 0`, otherwise SUCCESS, for i = 0 through 99,999.

```powershell
$path = Join-Path $env:TEMP "dsla-phase3-100k.csv"
$writer = [System.IO.StreamWriter]::new($path)
try {
    $writer.WriteLine("timestamp,ip,username,status")
    $start = [datetime]"2026-11-25 10:00:00"
    for ($i=0; $i -lt 100000; $i++) {
        $timestamp = $start.AddSeconds($i).ToString("yyyy-MM-dd HH:mm:ss")
        $ip = "192.168.1." + (($i % 200) + 1)
        $username = "user" + ($i % 500)
        $status = if (($i % 5) -eq 0) { "FAILED" } else { "SUCCESS" }
        $writer.WriteLine("$timestamp,$ip,$username,$status")
    }
} finally { $writer.Dispose() }
java -cp java/target/classes com.dsla.parallel.ParallelDemo "$path" 4 RUNNABLE
java -cp java/target/classes com.dsla.parallel.ParallelDemo "$path" 8 THREAD
```

| Metric | Runnable, 4 workers | Thread, 8 workers |
|---|---:|---:|
| Total records | 100000 | 100000 |
| Successful | 80000 | 80000 |
| Failed | 20000 | 20000 |
| Other | 0 | 0 |
| Records per partition | 25000 | 12500 |
| Successes per partition | 20000 | 10000 |
| Failures per partition | 5000 | 2500 |
| Suspicious IPs | 40 | 40 |
| Failures per suspicious IP | 500 | 500 |
| Suspicious usernames | 100 | 100 |
| Failures per suspicious username | 200 | 200 |
| Core result equivalence | true | true |
| Sequential ms | 173.9064 | 171.1065 |
| Partition + workers ms | 39.8042 | 34.2579 |
| Merge ms | 7.1835 | 6.1698 |
| Global detection ms | 72.4848 | 77.4701 |
| Total pipeline ms | 119.4735 | 117.8990 |
| Speedup | 1.4556 | 1.4513 |
| Worker-normalized efficiency | 36.39% | 18.14% |

The suspicious IP map comprises 192.168.1.1, .6, .11, and so on through .196; the suspicious username map comprises user0, user5, user10, and so on through user495. These counts follow the synthetic generator and displayed maps (40 × 500 = 100 × 200 = 20,000). The synthetic pattern is deliberately repetitive and does not represent realistic attack frequency. Global detection accounted for approximately 61% and 66% of the respective pipeline times. The eight-worker run had a slightly lower observed total time, but different modes and worker counts prevent isolation of either variable.

## 10. Stability and invalid configuration

Ten independent sample executions with four Runnable workers all printed PASSED (exit code zero and core equivalence true). Zero workers was correctly rejected with `java.lang.IllegalArgumentException: Thread count must be positive` in `MultithreadedAnalyzer` (line 34), called from `ParallelDemo` (line 42).

```powershell
for ($i=1; $i -le 10; $i++) {
    $output = java -cp java/target/classes com.dsla.parallel.ParallelDemo datasets/sample/auth_sample.csv 4 RUNNABLE 2>&1
    if ($LASTEXITCODE -ne 0 -or -not ($output -match "Core sequential/parallel results match: true")) { throw "Run $i failed" }
    Write-Host "Run $i : PASSED"
}
java -cp java/target/classes com.dsla.parallel.ParallelDemo datasets/sample/auth_sample.csv 0 RUNNABLE
```

## 11. Individual Git history

The captured branch history showed 17 commits ahead of local main before this documentation was committed. The two initial partitioning commits have identical subjects; their distinct contents and author emails were not verified by the screenshot.

| Hash | Subject |
|---|---|
| a4645fb | feat(parallel): implement balanced log partitioning |
| 05afe9b | feat(parallel): implement balanced log partitioning |
| 65d3062 | feat(parallel): add immutable worker analysis results |
| 9a0a007 | feat(parallel): implement Runnable analysis worker |
| 311d4a3 | feat(parallel): implement Thread-based analysis worker |
| f123b59 | feat(parallel): manage worker startup joining and interruption |
| aa0e0d2 | feat(parallel): merge partial statistics and preserve global threat detection |
| 61b5a41 | feat(parallel): implement multithreaded analyzer with dual worker modes |
| e010fc9 | feat(demo): demonstrate Thread and Runnable log analysis |
| 207445c | test(parallel): verify balanced partitioning and record preservation |
| 36fcaec | test(parallel): verify local counting and immutable partial results |
| eeacc56 | test(parallel): verify Runnable execution and worker failure handling |
| 5c95e38 | test(parallel): verify Thread workers and lifecycle states |
| 1318b79 | test(parallel): verify concurrent startup joining and interruption cleanup |
| 69fd9dc | test(parallel): verify result reduction and cross-partition detection |
| 3d8515e | test(parallel): verify sequential equivalence and cross-partition threats |
| deb0d66 | docs(parallel): define Phase 3 integration interfaces and ownership |

At capture, Git showed an unstaged deletion of `java/src/test/java/com/dsla/parallel/LogPartitioner.java` and this implementation document as untracked. The deletion must be reviewed and committed separately if it removes an accidentally tracked duplicate. A clean build passed in the observed working tree, which does not establish that the committed tree alone builds. Final cleanup, authorship review, regression testing, push and PR merge are not yet evidenced.

## 12. Limitations and conclusion

The 49 new tests and 43 existing tests passed, both worker modes matched core sequential statistics on observed datasets, and ten repeated runs passed. This supports the correctness-first implementation. It does not prove absence of all concurrency bugs or equality of every structured alert field. The final detector remains sequential, merged counts are separately exposed, and the demo performs the sequential run first. Controlled warmed-up trials, full alert-field comparisons, application integration and malformed-record accounting remain integration/benchmarking work. Screenshots were supplied for transcription but are not embedded in this documentation; repository screenshot evidence is deferred. The implementation is ready for final Git cleanup and review, not yet verified as merged.
