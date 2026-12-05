# Phase 4 — Producer–Consumer Architecture and Thread Coordination

**Project:** Distributed Security Log Analyzer (DSLA)  
**Contributor:** Muhammad Arqam  
**Branch:** `arqam/phase-4-producer-consumer`  
**Validation date:** December 5, 2026

## 1. Problem and objectives

Phase 3 partitions logs statically. Phase 4 introduces dynamic distribution through a bounded FIFO queue, with one producer and multiple consumers. The objectives are to coordinate access to the queue, prevent lost or duplicate records, preserve existing detection behavior, and terminate workers safely.

## 2. Implementation

All new Java classes belong to `com.dsla.producerconsumer`.

| Class | Responsibility |
|---|---|
| QueueMessage | Indexed record or poison pill |
| LogBuffer | Common interruptible queue contract |
| ManualBoundedBuffer | ArrayDeque protected by synchronized methods, wait and notifyAll |
| BlockingQueueBuffer | ArrayBlockingQueue adapter |
| ConsumerResult | Immutable worker-local statistics |
| LogProducer | Publishes records and one termination message per consumer |
| LogConsumer | Retrieves records and maintains private counters and maps |
| WorkerCoordinator | Starts and joins workers; cancels peers on failure |
| ProducerConsumerResult | Merges statistics and reconstructs input order |
| ProducerConsumerAnalyzer | Configurable analysis pipeline |
| ProducerConsumerDemo | Independent execution and correctness demonstration |

```mermaid
flowchart TD
 A[CSV reader] --> B[Producer]
 B --> C[Bounded FIFO buffer]
 C --> D[Consumer 1]
 C --> E[Consumer 2]
 C --> F[Consumer N]
 D --> G[Merge immutable results]
 E --> G
 F --> G
 G --> H[Restore input order]
 H --> I[Existing sequential detector]
 I --> J[AnalysisResult]
```

## 3. Thread coordination and correctness

The manual buffer uses synchronized methods to provide mutual exclusion. A producer waits when full and a consumer waits when empty. `wait()` releases the monitor; `notifyAll()` wakes waiting threads to recheck conditions in while loops. The built-in buffer delegates these operations to ArrayBlockingQueue. Capacity limits queued messages and provides backpressure.

Consumers dynamically take available records and publish immutable results after completion. One poison pill per consumer is inserted after all data messages. The coordinator joins workers and uses cooperative interruption to cancel peers on failure. Record indices permit linear-time reconstruction and checks for duplicate, missing or invalid indices. Produced and consumed counts, login totals and failure-map sums must agree. The original sequential detector processes the restored input to retain global detection behavior.

## 4. Execution

Run from the repository root in PowerShell:

```powershell
mvn -f java/pom.xml clean package
java -cp java/target/classes com.dsla.producerconsumer.ProducerConsumerDemo datasets/sample/auth_sample.csv 4 16 MANUAL
java -cp java/target/classes com.dsla.producerconsumer.ProducerConsumerDemo datasets/sample/auth_sample.csv 4 16 BLOCKING_QUEUE
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\validate-phase4-arqam.ps1
```

Arguments are dataset, consumer count, queue capacity and buffer mode. One additional producer thread is used.

## 5. Observed results and interpretation

All 76 new tests and 128 existing tests passed, with zero failures, errors or skips. All 24 recorded configurations, 20 repeated executions and four invalid configuration checks passed. The sample yielded 112 records, 77 successes, 35 failures, four suspicious IPs, four suspicious usernames and nine structured alerts. The synthetic 100,000-record dataset yielded 80,000 successes, 20,000 failures, 40 suspicious IPs, 100 suspicious usernames and 140 alerts. Both empty-input runs terminated correctly.

The sample capacity-one runs took 29.3197 ms (manual) and 21.1023 ms (BlockingQueue), compared with 18.0940 and 16.5546 ms respectively at capacity 16 and four consumers. Dynamic worker workloads were uneven, as expected. In the four large-dataset configurations, observed speedup ranged from 0.7013 to 0.8998; all were slower than their respective sequential baseline. Queue coordination, worker startup, reduction and sequential final detection are plausible contributors. More consumers did not improve measured large-dataset performance in these runs.

Speedup is sequential analysis time divided by full pipeline time. Worker-normalized efficiency divides speedup by one producer plus the number of consumers, multiplied by 100. CSV reading is measured separately. These are single-run observations with sequential execution first, not warmed-up statistical benchmarks.

## 6. Validation provenance and limitations

The original validation attempt rejected a successful Java run. Process capture and diagnostics were corrected, and a subsequent validation produced the report below. The report records HEAD `5706d9d` because the script correction was not yet committed when it ran; the subsequent correction commit shown in the terminal was `b822f86`. The original recorded commit is retained, not rewritten.

The input is loaded into memory before queue processing; this is not a fully streaming implementation. Final threat detection remains sequential. Core equivalence includes alert counts, not independent verification of every structured alert field. Cancellation depends on cooperating workers. Mahnoor's synchronization, application integration and controlled benchmarking remain separate responsibilities. Screenshot evidence and post-merge tests are not established by this report.

See [interface contract](phase-4-producer-consumer-interface.md) and [original validation report](phase-4-arqam-validation-results.md).

## 7. Complete actual execution evidence

The following is the supplied validation report, reproduced with its original measurements and history intact.

﻿# Phase 4 - Arqam Validation Results

**Project:** Distributed Security Log Analyzer
**Contributor:** Muhammad Arqam
**Validation timestamp:** 2026-12-05T14:10:44.6617969+05:00
**Branch:** arqam/phase-4-producer-consumer
**Source commit at execution:** 5706d9d45413aac21d1eec0f3eea2c8d742360e4

Timings below are observed single-run measurements.
They are not warmed-up statistical benchmarks.


### Phase 4 targeted tests

```text
[INFO] Compiling 36 source files with javac [debug release 17] to target\classes
[INFO] Compiling 28 source files with javac [debug release 17] to target\test-classes
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.106 s -- in com.dsla.producerconsumer.BufferContractTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.035 s -- in com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.412 s -- in com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.016 s -- in com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.producerconsumer.QueueMessageTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.015 s -- in com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Tests run: 76, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  4.306 s
[INFO] Finished at: 2026-12-05T14:10:50+05:00
```

### Complete regression suite

```text
[INFO] Compiling 36 source files with javac [debug release 17] to target\classes
[INFO] Compiling 28 source files with javac [debug release 17] to target\test-classes
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.284 s -- in com.dsla.benchmark.BenchmarkCliTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.064 s -- in com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.benchmark.BenchmarkResultTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.057 s -- in com.dsla.benchmark.BenchmarkRunnerTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.benchmark.PerformanceMetricsTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.benchmark.ResultValidatorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.101 s -- in com.dsla.dataset.DatasetGeneratorTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.metrics.ExecutionTimerTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.model.LogEntryTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.parallel.AnalysisRunnableTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.AnalysisThreadTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.LogPartitionerTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.043 s -- in com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.PartialAnalysisResultTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.parallel.ResultMergerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.parser.LogParserTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.Phase2IntegrationTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.060 s -- in com.dsla.producerconsumer.BufferContractTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.035 s -- in com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.375 s -- in com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.producerconsumer.QueueMessageTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.012 s -- in com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.018 s -- in com.dsla.reader.LogReaderTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.ReportGeneratorTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.sequential.SequentialAnalyzerTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.ThreatDetectorTest
[INFO] Tests run: 204, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  4.764 s
[INFO] Finished at: 2026-12-05T14:10:56+05:00
```

### Application packaging

```text
[INFO] Compiling 36 source files with javac [debug release 17] to target\classes
[INFO] Compiling 28 source files with javac [debug release 17] to target\test-classes
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.298 s -- in com.dsla.benchmark.BenchmarkCliTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.038 s -- in com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.benchmark.BenchmarkResultTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.043 s -- in com.dsla.benchmark.BenchmarkRunnerTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.012 s -- in com.dsla.benchmark.PerformanceMetricsTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.014 s -- in com.dsla.benchmark.ResultValidatorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.114 s -- in com.dsla.dataset.DatasetGeneratorTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.metrics.ExecutionTimerTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.model.LogEntryTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.008 s -- in com.dsla.parallel.AnalysisRunnableTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.parallel.AnalysisThreadTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.LogPartitionerTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.041 s -- in com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.parallel.PartialAnalysisResultTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.ResultMergerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.parser.LogParserTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.Phase2IntegrationTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.052 s -- in com.dsla.producerconsumer.BufferContractTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.028 s -- in com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.404 s -- in com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.012 s -- in com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.producerconsumer.QueueMessageTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.021 s -- in com.dsla.reader.LogReaderTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.ReportGeneratorTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.sequential.SequentialAnalyzerTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.ThreatDetectorTest
[INFO] Tests run: 204, Failures: 0, Errors: 0, Skipped: 0
[INFO] Building jar: C:\Users\arqam\Distributed-Security-Log-Analyzer\java\target\distributed-security-log-analyzer-1.0-SNAPSHOT.jar
[INFO] BUILD SUCCESS
[INFO] Total time:  5.306 s
[INFO] Finished at: 2026-12-05T14:11:02+05:00
```

## Automated test summary

| Category | Actual result |
|---|---:|
| New Phase 4 tests passed | 76 |
| Other existing tests passed | 128 |
| Combined tests passed | 204 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Build | BUILD SUCCESS |

**Sample SHA-256:** 0BF1215B55FB5AF744B6BF1D6B037340C8FE0CDD8C9B2CB565A3FABED4EB6AD8

Independent CSV check of nonempty required fields and supported statuses:

- CSV rows: 112
- Rows passing basic field/status check: 112
- Successful: 77
- Failed: 35

The basic CSV check does not reproduce every parser validation rule.

### Sample - MANUAL - 1 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 1
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=112, success=77, failed=35, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 8.5586 ms
Sequential analysis: 20.0583 ms
Queue processing and merging: 13.4279 ms
Global detection: 2.1212 ms
Total pipeline: 15.5493 ms
Observed speedup: 1.2900
Worker-normalized efficiency: 64.50%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Sample - MANUAL - 2 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 2
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=70, success=44, failed=26, other=0
Consumer 1: total=42, success=33, failed=9, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 17.6519 ms
Sequential analysis: 33.5929 ms
Queue processing and merging: 19.9141 ms
Global detection: 4.0594 ms
Total pipeline: 23.9738 ms
Observed speedup: 1.4012
Worker-normalized efficiency: 46.71%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Sample - MANUAL - 4 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 4
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=40, success=21, failed=19, other=0
Consumer 1: total=22, success=18, failed=4, other=0
Consumer 2: total=26, success=21, failed=5, other=0
Consumer 3: total=24, success=17, failed=7, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 9.5050 ms
Sequential analysis: 21.2147 ms
Queue processing and merging: 15.8141 ms
Global detection: 2.2797 ms
Total pipeline: 18.0940 ms
Observed speedup: 1.1725
Worker-normalized efficiency: 23.45%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Sample - MANUAL - 8 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 8
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=29, success=20, failed=9, other=0
Consumer 1: total=22, success=19, failed=3, other=0
Consumer 2: total=6, success=5, failed=1, other=0
Consumer 3: total=19, success=8, failed=11, other=0
Consumer 4: total=8, success=7, failed=1, other=0
Consumer 5: total=15, success=10, failed=5, other=0
Consumer 6: total=2, success=0, failed=2, other=0
Consumer 7: total=11, success=8, failed=3, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 8.5321 ms
Sequential analysis: 42.3285 ms
Queue processing and merging: 22.7808 ms
Global detection: 2.7495 ms
Total pipeline: 25.5306 ms
Observed speedup: 1.6580
Worker-normalized efficiency: 18.42%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Capacity test - MANUAL - 4 consumers - capacity 1

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 4
Queue capacity: 1

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=29, success=20, failed=9, other=0
Consumer 1: total=21, success=12, failed=9, other=0
Consumer 2: total=42, success=34, failed=8, other=0
Consumer 3: total=20, success=11, failed=9, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 10.7122 ms
Sequential analysis: 30.2306 ms
Queue processing and merging: 26.0429 ms
Global detection: 3.2765 ms
Total pipeline: 29.3197 ms
Observed speedup: 1.0311
Worker-normalized efficiency: 20.62%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Capacity test - MANUAL - 4 consumers - capacity 4

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 4
Queue capacity: 4

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=20, success=16, failed=4, other=0
Consumer 1: total=27, success=20, failed=7, other=0
Consumer 2: total=57, success=35, failed=22, other=0
Consumer 3: total=8, success=6, failed=2, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 9.6870 ms
Sequential analysis: 21.8642 ms
Queue processing and merging: 15.3249 ms
Global detection: 2.4304 ms
Total pipeline: 17.7555 ms
Observed speedup: 1.2314
Worker-normalized efficiency: 24.63%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Capacity test - MANUAL - 4 consumers - capacity 64

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 4
Queue capacity: 64

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=35, success=28, failed=7, other=0
Consumer 1: total=10, success=6, failed=4, other=0
Consumer 2: total=33, success=24, failed=9, other=0
Consumer 3: total=34, success=19, failed=15, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 9.7163 ms
Sequential analysis: 21.7590 ms
Queue processing and merging: 15.9296 ms
Global detection: 2.3341 ms
Total pipeline: 18.2640 ms
Observed speedup: 1.1914
Worker-normalized efficiency: 23.83%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Capacity test - MANUAL - 4 consumers - capacity 256

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 4
Queue capacity: 256

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=10, success=9, failed=1, other=0
Consumer 1: total=17, success=8, failed=9, other=0
Consumer 2: total=53, success=36, failed=17, other=0
Consumer 3: total=32, success=24, failed=8, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 9.7830 ms
Sequential analysis: 21.4457 ms
Queue processing and merging: 17.9911 ms
Global detection: 2.0608 ms
Total pipeline: 20.0522 ms
Observed speedup: 1.0695
Worker-normalized efficiency: 21.39%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Sample - BLOCKING_QUEUE - 1 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 1
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=112, success=77, failed=35, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 9.6591 ms
Sequential analysis: 20.8393 ms
Queue processing and merging: 14.7034 ms
Global detection: 2.1619 ms
Total pipeline: 16.8655 ms
Observed speedup: 1.2356
Worker-normalized efficiency: 61.78%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Sample - BLOCKING_QUEUE - 2 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 2
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=57, success=45, failed=12, other=0
Consumer 1: total=55, success=32, failed=23, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 8.3046 ms
Sequential analysis: 20.1924 ms
Queue processing and merging: 14.1174 ms
Global detection: 2.1589 ms
Total pipeline: 16.2766 ms
Observed speedup: 1.2406
Worker-normalized efficiency: 41.35%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Sample - BLOCKING_QUEUE - 4 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 4
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=38, success=29, failed=9, other=0
Consumer 1: total=13, success=11, failed=2, other=0
Consumer 2: total=6, success=4, failed=2, other=0
Consumer 3: total=55, success=33, failed=22, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 8.1656 ms
Sequential analysis: 19.8199 ms
Queue processing and merging: 14.4132 ms
Global detection: 2.1412 ms
Total pipeline: 16.5546 ms
Observed speedup: 1.1972
Worker-normalized efficiency: 23.94%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Sample - BLOCKING_QUEUE - 8 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 8
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=29, success=20, failed=9, other=0
Consumer 1: total=29, success=12, failed=17, other=0
Consumer 2: total=6, success=5, failed=1, other=0
Consumer 3: total=13, success=10, failed=3, other=0
Consumer 4: total=3, success=2, failed=1, other=0
Consumer 5: total=21, success=20, failed=1, other=0
Consumer 6: total=7, success=5, failed=2, other=0
Consumer 7: total=4, success=3, failed=1, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 8.4265 ms
Sequential analysis: 19.9210 ms
Queue processing and merging: 15.5374 ms
Global detection: 2.1887 ms
Total pipeline: 17.7263 ms
Observed speedup: 1.1238
Worker-normalized efficiency: 12.49%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Capacity test - BLOCKING_QUEUE - 4 consumers - capacity 1

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 4
Queue capacity: 1

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=31, success=20, failed=11, other=0
Consumer 1: total=26, success=22, failed=4, other=0
Consumer 2: total=25, success=17, failed=8, other=0
Consumer 3: total=30, success=18, failed=12, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 8.5559 ms
Sequential analysis: 25.5621 ms
Queue processing and merging: 19.2699 ms
Global detection: 1.8322 ms
Total pipeline: 21.1023 ms
Observed speedup: 1.2113
Worker-normalized efficiency: 24.23%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Capacity test - BLOCKING_QUEUE - 4 consumers - capacity 4

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 4
Queue capacity: 4

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=37, success=23, failed=14, other=0
Consumer 1: total=44, success=28, failed=16, other=0
Consumer 2: total=10, success=8, failed=2, other=0
Consumer 3: total=21, success=18, failed=3, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 8.4369 ms
Sequential analysis: 20.0183 ms
Queue processing and merging: 17.2907 ms
Global detection: 2.1572 ms
Total pipeline: 19.4481 ms
Observed speedup: 1.0293
Worker-normalized efficiency: 20.59%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Capacity test - BLOCKING_QUEUE - 4 consumers - capacity 64

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 4
Queue capacity: 64

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=26, success=15, failed=11, other=0
Consumer 1: total=28, success=19, failed=9, other=0
Consumer 2: total=25, success=18, failed=7, other=0
Consumer 3: total=33, success=25, failed=8, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 8.6041 ms
Sequential analysis: 22.0476 ms
Queue processing and merging: 16.5403 ms
Global detection: 2.3398 ms
Total pipeline: 18.8804 ms
Observed speedup: 1.1678
Worker-normalized efficiency: 23.36%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Capacity test - BLOCKING_QUEUE - 4 consumers - capacity 256

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 4
Queue capacity: 256

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=42, success=28, failed=14, other=0
Consumer 1: total=60, success=41, failed=19, other=0
Consumer 2: total=7, success=6, failed=1, other=0
Consumer 3: total=3, success=2, failed=1, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 8.1899 ms
Sequential analysis: 19.9548 ms
Queue processing and merging: 14.7315 ms
Global detection: 2.4637 ms
Total pipeline: 17.1954 ms
Observed speedup: 1.1605
Worker-normalized efficiency: 23.21%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Packaged JAR - MANUAL - 4 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 4
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=10, success=3, failed=7, other=0
Consumer 1: total=18, success=12, failed=6, other=0
Consumer 2: total=52, success=45, failed=7, other=0
Consumer 3: total=32, success=17, failed=15, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 4.3702 ms
Sequential analysis: 18.2961 ms
Queue processing and merging: 13.5249 ms
Global detection: 2.1179 ms
Total pipeline: 15.6429 ms
Observed speedup: 1.1696
Worker-normalized efficiency: 23.39%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Packaged JAR - BLOCKING_QUEUE - 4 consumers - capacity 16

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: datasets/sample/auth_sample.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 4
Queue capacity: 16

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=29, success=22, failed=7, other=0
Consumer 1: total=27, success=19, failed=8, other=0
Consumer 2: total=41, success=24, failed=17, other=0
Consumer 3: total=15, success=12, failed=3, other=0

===== MERGED STATISTICS =====
Produced records: 112
Consumed records: 112
Successful logins: 77
Failed logins: 35
Other statuses: 0
Failures by IP: {10.0.0.21=5, 10.0.0.23=5, 10.0.0.31=2, 10.0.0.32=2, 172.16.0.8=2, 192.168.1.20=2, 198.51.100.11=1, 198.51.100.12=1, 198.51.100.13=1, 198.51.100.14=1, 198.51.100.15=1, 203.0.113.50=6, 203.0.113.77=6}
Failures by username: {admin=6, admin2=1, ali=5, backup=1, bilal=2, fatima=7, guest=1, hamza=2, mahnoor=1, operator=1, root=5, service=1, test=1, usman=1}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {10.0.0.21=5, 10.0.0.23=5, 203.0.113.50=6, 203.0.113.77=6}
Suspicious usernames: {admin=6, ali=5, fatima=7, root=5}
Structured alert count: 9

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 4.4408 ms
Sequential analysis: 18.3482 ms
Queue processing and merging: 13.2795 ms
Global detection: 2.1800 ms
Total pipeline: 15.4598 ms
Observed speedup: 1.1868
Worker-normalized efficiency: 23.74%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Empty dataset - MANUAL - 4 consumers - capacity 1

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase4-06b7aed7be0a4df1b17d7233899b9b09\empty.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 4
Queue capacity: 1

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=0, success=0, failed=0, other=0
Consumer 1: total=0, success=0, failed=0, other=0
Consumer 2: total=0, success=0, failed=0, other=0
Consumer 3: total=0, success=0, failed=0, other=0

===== MERGED STATISTICS =====
Produced records: 0
Consumed records: 0
Successful logins: 0
Failed logins: 0
Other statuses: 0
Failures by IP: {}
Failures by username: {}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {}
Suspicious usernames: {}
Structured alert count: 0

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 7.0160 ms
Sequential analysis: 6.0656 ms
Queue processing and merging: 15.8470 ms
Global detection: 0.0091 ms
Total pipeline: 15.8564 ms
Observed speedup: 0.3825
Worker-normalized efficiency: 7.65%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### Empty dataset - BLOCKING_QUEUE - 4 consumers - capacity 1

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase4-06b7aed7be0a4df1b17d7233899b9b09\empty.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 4
Queue capacity: 1

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=0, success=0, failed=0, other=0
Consumer 1: total=0, success=0, failed=0, other=0
Consumer 2: total=0, success=0, failed=0, other=0
Consumer 3: total=0, success=0, failed=0, other=0

===== MERGED STATISTICS =====
Produced records: 0
Consumed records: 0
Successful logins: 0
Failed logins: 0
Other statuses: 0
Failures by IP: {}
Failures by username: {}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {}
Suspicious usernames: {}
Structured alert count: 0

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 7.4322 ms
Sequential analysis: 6.2032 ms
Queue processing and merging: 15.4990 ms
Global detection: 0.0102 ms
Total pipeline: 15.5094 ms
Observed speedup: 0.4000
Worker-normalized efficiency: 8.00%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

**Synthetic dataset SHA-256:** B3F609DFCCF281927C1DE8BCE6A6E4D4B205150E38B283F0D3D2BA511BBE7605

### 100k synthetic - MANUAL - 4 consumers - capacity 64

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase4-06b7aed7be0a4df1b17d7233899b9b09\auth-100k.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 4
Queue capacity: 64

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=26992, success=21617, failed=5375, other=0
Consumer 1: total=22949, success=18357, failed=4592, other=0
Consumer 2: total=26083, success=20868, failed=5215, other=0
Consumer 3: total=23976, success=19158, failed=4818, other=0

===== MERGED STATISTICS =====
Produced records: 100000
Consumed records: 100000
Successful logins: 80000
Failed logins: 20000
Other statuses: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 68.5163 ms
Sequential analysis: 173.3277 ms
Queue processing and merging: 118.8578 ms
Global detection: 73.7652 ms
Total pipeline: 192.6234 ms
Observed speedup: 0.8998
Worker-normalized efficiency: 18.00%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### 100k synthetic - MANUAL - 8 consumers - capacity 64

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase4-06b7aed7be0a4df1b17d7233899b9b09\auth-100k.csv
Buffer mode: MANUAL
Producer threads: 1
Consumer threads: 8
Queue capacity: 64

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=11745, success=9380, failed=2365, other=0
Consumer 1: total=11814, success=9503, failed=2311, other=0
Consumer 2: total=11988, success=9556, failed=2432, other=0
Consumer 3: total=13042, success=10444, failed=2598, other=0
Consumer 4: total=12009, success=9638, failed=2371, other=0
Consumer 5: total=12772, success=10205, failed=2567, other=0
Consumer 6: total=14049, success=11263, failed=2786, other=0
Consumer 7: total=12581, success=10011, failed=2570, other=0

===== MERGED STATISTICS =====
Produced records: 100000
Consumed records: 100000
Successful logins: 80000
Failed logins: 20000
Other statuses: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 70.6944 ms
Sequential analysis: 175.6109 ms
Queue processing and merging: 132.7135 ms
Global detection: 78.1396 ms
Total pipeline: 210.8536 ms
Observed speedup: 0.8329
Worker-normalized efficiency: 9.25%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### 100k synthetic - BLOCKING_QUEUE - 4 consumers - capacity 64

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase4-06b7aed7be0a4df1b17d7233899b9b09\auth-100k.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 4
Queue capacity: 64

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=29394, success=23549, failed=5845, other=0
Consumer 1: total=24027, success=19158, failed=4869, other=0
Consumer 2: total=17157, success=13758, failed=3399, other=0
Consumer 3: total=29422, success=23535, failed=5887, other=0

===== MERGED STATISTICS =====
Produced records: 100000
Consumed records: 100000
Successful logins: 80000
Failed logins: 20000
Other statuses: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 80.4095 ms
Sequential analysis: 178.9772 ms
Queue processing and merging: 142.1086 ms
Global detection: 57.1159 ms
Total pipeline: 199.2254 ms
Observed speedup: 0.8984
Worker-normalized efficiency: 17.97%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

### 100k synthetic - BLOCKING_QUEUE - 8 consumers - capacity 64

```text
========================================
DSLA - PHASE 4 PRODUCER-CONSUMER DEMO
========================================
Dataset: C:\Users\arqam\AppData\Local\Temp\dsla-phase4-06b7aed7be0a4df1b17d7233899b9b09\auth-100k.csv
Buffer mode: BLOCKING_QUEUE
Producer threads: 1
Consumer threads: 8
Queue capacity: 64

===== INDIVIDUAL CONSUMER RESULTS =====
Consumer 0: total=8163, success=6517, failed=1646, other=0
Consumer 1: total=9381, success=7533, failed=1848, other=0
Consumer 2: total=9057, success=7224, failed=1833, other=0
Consumer 3: total=14364, success=11509, failed=2855, other=0
Consumer 4: total=9391, success=7502, failed=1889, other=0
Consumer 5: total=14168, success=11340, failed=2828, other=0
Consumer 6: total=17915, success=14330, failed=3585, other=0
Consumer 7: total=17561, success=14045, failed=3516, other=0

===== MERGED STATISTICS =====
Produced records: 100000
Consumed records: 100000
Successful logins: 80000
Failed logins: 20000
Other statuses: 0
Failures by IP: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Failures by username: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}

===== FINAL SECURITY RESULT =====
Suspicious IPs: {192.168.1.1=500, 192.168.1.101=500, 192.168.1.106=500, 192.168.1.11=500, 192.168.1.111=500, 192.168.1.116=500, 192.168.1.121=500, 192.168.1.126=500, 192.168.1.131=500, 192.168.1.136=500, 192.168.1.141=500, 192.168.1.146=500, 192.168.1.151=500, 192.168.1.156=500, 192.168.1.16=500, 192.168.1.161=500, 192.168.1.166=500, 192.168.1.171=500, 192.168.1.176=500, 192.168.1.181=500, 192.168.1.186=500, 192.168.1.191=500, 192.168.1.196=500, 192.168.1.21=500, 192.168.1.26=500, 192.168.1.31=500, 192.168.1.36=500, 192.168.1.41=500, 192.168.1.46=500, 192.168.1.51=500, 192.168.1.56=500, 192.168.1.6=500, 192.168.1.61=500, 192.168.1.66=500, 192.168.1.71=500, 192.168.1.76=500, 192.168.1.81=500, 192.168.1.86=500, 192.168.1.91=500, 192.168.1.96=500}
Suspicious usernames: {user0=200, user10=200, user100=200, user105=200, user110=200, user115=200, user120=200, user125=200, user130=200, user135=200, user140=200, user145=200, user15=200, user150=200, user155=200, user160=200, user165=200, user170=200, user175=200, user180=200, user185=200, user190=200, user195=200, user20=200, user200=200, user205=200, user210=200, user215=200, user220=200, user225=200, user230=200, user235=200, user240=200, user245=200, user25=200, user250=200, user255=200, user260=200, user265=200, user270=200, user275=200, user280=200, user285=200, user290=200, user295=200, user30=200, user300=200, user305=200, user310=200, user315=200, user320=200, user325=200, user330=200, user335=200, user340=200, user345=200, user35=200, user350=200, user355=200, user360=200, user365=200, user370=200, user375=200, user380=200, user385=200, user390=200, user395=200, user40=200, user400=200, user405=200, user410=200, user415=200, user420=200, user425=200, user430=200, user435=200, user440=200, user445=200, user45=200, user450=200, user455=200, user460=200, user465=200, user470=200, user475=200, user480=200, user485=200, user490=200, user495=200, user5=200, user50=200, user55=200, user60=200, user65=200, user70=200, user75=200, user80=200, user85=200, user90=200, user95=200}
Structured alert count: 140

Worker statistics match sequential: true
Final core results match sequential: true
Graceful shutdown: true

===== PERFORMANCE =====
CSV reading: 76.5264 ms
Sequential analysis: 174.6371 ms
Queue processing and merging: 175.8876 ms
Global detection: 73.1399 ms
Total pipeline: 249.0283 ms
Observed speedup: 0.7013
Worker-normalized efficiency: 7.79%
Timing note: sequential execution runs first; single-run results are illustrative.
Phase 4 demonstration completed.

```

## Repeated execution validation

| Mode | Run | Actual status |
|---|---:|---|
| MANUAL | 1 | PASS |
| MANUAL | 2 | PASS |
| MANUAL | 3 | PASS |
| MANUAL | 4 | PASS |
| MANUAL | 5 | PASS |
| MANUAL | 6 | PASS |
| MANUAL | 7 | PASS |
| MANUAL | 8 | PASS |
| MANUAL | 9 | PASS |
| MANUAL | 10 | PASS |
| BLOCKING_QUEUE | 1 | PASS |
| BLOCKING_QUEUE | 2 | PASS |
| BLOCKING_QUEUE | 3 | PASS |
| BLOCKING_QUEUE | 4 | PASS |
| BLOCKING_QUEUE | 5 | PASS |
| BLOCKING_QUEUE | 6 | PASS |
| BLOCKING_QUEUE | 7 | PASS |
| BLOCKING_QUEUE | 8 | PASS |
| BLOCKING_QUEUE | 9 | PASS |
| BLOCKING_QUEUE | 10 | PASS |

## Invalid configuration validation

### PASS - MANUAL - Consumer count must be positive

```text

Exception in thread "main" java.lang.IllegalArgumentException: Consumer count must be positive
at com.dsla.producerconsumer.ProducerConsumerAnalyzer.<init>(ProducerConsumerAnalyzer.java:44)
at com.dsla.producerconsumer.ProducerConsumerDemo.main(ProducerConsumerDemo.java:49)

```

### PASS - MANUAL - Queue capacity must be positive

```text

Exception in thread "main" java.lang.IllegalArgumentException: Queue capacity must be positive
at com.dsla.producerconsumer.ProducerConsumerAnalyzer.<init>(ProducerConsumerAnalyzer.java:51)
at com.dsla.producerconsumer.ProducerConsumerDemo.main(ProducerConsumerDemo.java:49)

```

### PASS - BLOCKING_QUEUE - Consumer count must be positive

```text

Exception in thread "main" java.lang.IllegalArgumentException: Consumer count must be positive
at com.dsla.producerconsumer.ProducerConsumerAnalyzer.<init>(ProducerConsumerAnalyzer.java:44)
at com.dsla.producerconsumer.ProducerConsumerDemo.main(ProducerConsumerDemo.java:49)

```

### PASS - BLOCKING_QUEUE - Queue capacity must be positive

```text

Exception in thread "main" java.lang.IllegalArgumentException: Queue capacity must be positive
at com.dsla.producerconsumer.ProducerConsumerAnalyzer.<init>(ProducerConsumerAnalyzer.java:51)
at com.dsla.producerconsumer.ProducerConsumerDemo.main(ProducerConsumerDemo.java:49)

```

## Actual performance summary

| Dataset | Buffer | Consumers | Capacity | Produced | Consumed | Success | Failed | Other | Read | Sequential | Queue + merge | Detection | Pipeline | Speedup | Efficiency | Validation |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Sample | MANUAL | 1 | 16 | 112 | 112 | 77 | 35 | 0 | 8.5586 ms | 20.0583 ms | 13.4279 ms | 2.1212 ms | 15.5493 ms | 1.2900 | 64.50% | PASS |
| Sample | MANUAL | 2 | 16 | 112 | 112 | 77 | 35 | 0 | 17.6519 ms | 33.5929 ms | 19.9141 ms | 4.0594 ms | 23.9738 ms | 1.4012 | 46.71% | PASS |
| Sample | MANUAL | 4 | 16 | 112 | 112 | 77 | 35 | 0 | 9.5050 ms | 21.2147 ms | 15.8141 ms | 2.2797 ms | 18.0940 ms | 1.1725 | 23.45% | PASS |
| Sample | MANUAL | 8 | 16 | 112 | 112 | 77 | 35 | 0 | 8.5321 ms | 42.3285 ms | 22.7808 ms | 2.7495 ms | 25.5306 ms | 1.6580 | 18.42% | PASS |
| Capacity test | MANUAL | 4 | 1 | 112 | 112 | 77 | 35 | 0 | 10.7122 ms | 30.2306 ms | 26.0429 ms | 3.2765 ms | 29.3197 ms | 1.0311 | 20.62% | PASS |
| Capacity test | MANUAL | 4 | 4 | 112 | 112 | 77 | 35 | 0 | 9.6870 ms | 21.8642 ms | 15.3249 ms | 2.4304 ms | 17.7555 ms | 1.2314 | 24.63% | PASS |
| Capacity test | MANUAL | 4 | 64 | 112 | 112 | 77 | 35 | 0 | 9.7163 ms | 21.7590 ms | 15.9296 ms | 2.3341 ms | 18.2640 ms | 1.1914 | 23.83% | PASS |
| Capacity test | MANUAL | 4 | 256 | 112 | 112 | 77 | 35 | 0 | 9.7830 ms | 21.4457 ms | 17.9911 ms | 2.0608 ms | 20.0522 ms | 1.0695 | 21.39% | PASS |
| Sample | BLOCKING_QUEUE | 1 | 16 | 112 | 112 | 77 | 35 | 0 | 9.6591 ms | 20.8393 ms | 14.7034 ms | 2.1619 ms | 16.8655 ms | 1.2356 | 61.78% | PASS |
| Sample | BLOCKING_QUEUE | 2 | 16 | 112 | 112 | 77 | 35 | 0 | 8.3046 ms | 20.1924 ms | 14.1174 ms | 2.1589 ms | 16.2766 ms | 1.2406 | 41.35% | PASS |
| Sample | BLOCKING_QUEUE | 4 | 16 | 112 | 112 | 77 | 35 | 0 | 8.1656 ms | 19.8199 ms | 14.4132 ms | 2.1412 ms | 16.5546 ms | 1.1972 | 23.94% | PASS |
| Sample | BLOCKING_QUEUE | 8 | 16 | 112 | 112 | 77 | 35 | 0 | 8.4265 ms | 19.9210 ms | 15.5374 ms | 2.1887 ms | 17.7263 ms | 1.1238 | 12.49% | PASS |
| Capacity test | BLOCKING_QUEUE | 4 | 1 | 112 | 112 | 77 | 35 | 0 | 8.5559 ms | 25.5621 ms | 19.2699 ms | 1.8322 ms | 21.1023 ms | 1.2113 | 24.23% | PASS |
| Capacity test | BLOCKING_QUEUE | 4 | 4 | 112 | 112 | 77 | 35 | 0 | 8.4369 ms | 20.0183 ms | 17.2907 ms | 2.1572 ms | 19.4481 ms | 1.0293 | 20.59% | PASS |
| Capacity test | BLOCKING_QUEUE | 4 | 64 | 112 | 112 | 77 | 35 | 0 | 8.6041 ms | 22.0476 ms | 16.5403 ms | 2.3398 ms | 18.8804 ms | 1.1678 | 23.36% | PASS |
| Capacity test | BLOCKING_QUEUE | 4 | 256 | 112 | 112 | 77 | 35 | 0 | 8.1899 ms | 19.9548 ms | 14.7315 ms | 2.4637 ms | 17.1954 ms | 1.1605 | 23.21% | PASS |
| Packaged JAR | MANUAL | 4 | 16 | 112 | 112 | 77 | 35 | 0 | 4.3702 ms | 18.2961 ms | 13.5249 ms | 2.1179 ms | 15.6429 ms | 1.1696 | 23.39% | PASS |
| Packaged JAR | BLOCKING_QUEUE | 4 | 16 | 112 | 112 | 77 | 35 | 0 | 4.4408 ms | 18.3482 ms | 13.2795 ms | 2.1800 ms | 15.4598 ms | 1.1868 | 23.74% | PASS |
| Empty dataset | MANUAL | 4 | 1 | 0 | 0 | 0 | 0 | 0 | 7.0160 ms | 6.0656 ms | 15.8470 ms | 0.0091 ms | 15.8564 ms | 0.3825 | 7.65% | PASS |
| Empty dataset | BLOCKING_QUEUE | 4 | 1 | 0 | 0 | 0 | 0 | 0 | 7.4322 ms | 6.2032 ms | 15.4990 ms | 0.0102 ms | 15.5094 ms | 0.4000 | 8.00% | PASS |
| 100k synthetic | MANUAL | 4 | 64 | 100000 | 100000 | 80000 | 20000 | 0 | 68.5163 ms | 173.3277 ms | 118.8578 ms | 73.7652 ms | 192.6234 ms | 0.8998 | 18.00% | PASS |
| 100k synthetic | MANUAL | 8 | 64 | 100000 | 100000 | 80000 | 20000 | 0 | 70.6944 ms | 175.6109 ms | 132.7135 ms | 78.1396 ms | 210.8536 ms | 0.8329 | 9.25% | PASS |
| 100k synthetic | BLOCKING_QUEUE | 4 | 64 | 100000 | 100000 | 80000 | 20000 | 0 | 80.4095 ms | 178.9772 ms | 142.1086 ms | 57.1159 ms | 199.2254 ms | 0.8984 | 17.97% | PASS |
| 100k synthetic | BLOCKING_QUEUE | 8 | 64 | 100000 | 100000 | 80000 | 20000 | 0 | 76.5264 ms | 174.6371 ms | 175.8876 ms | 73.1399 ms | 249.0283 ms | 0.7013 | 7.79% | PASS |

Efficiency uses producer + consumer worker count.
The coordinator and JVM internal threads are excluded.
All full-pipeline timings include sequential final detection.

## Git contribution history

### Recorded branch commits

```text
5706d9d Muhammad Arqam test(validation): automate producer-consumer testing and Markdown result capture
e57de6c Muhammad Arqam test(analyzer): validate producer-consumer equivalence and exact-once processing
dd9a05b Muhammad Arqam test(shutdown): verify worker failures cooperative cancellation and interruption
20c1338 Muhammad Arqam test(workers): verify production consumption termination and immutable results
9c34648 Muhammad Arqam test(coordination): verify full empty and interrupted buffer operations
3cf4b32 Muhammad Arqam test(buffer): verify FIFO capacity and message contracts in both modes
909807b Muhammad Arqam test(messages): validate indexed records and poison pill contracts
9b6d719 Muhammad Arqam feat(demo): demonstrate manual and blocking producer-consumer execution
51755af Muhammad Arqam feat(analyzer): implement configurable producer-consumer analysis pipeline
428952b Muhammad Arqam feat(results): merge consumer statistics and reconstruct original record order
8f74316 Muhammad Arqam feat(coordination): coordinate workers and cancel peers on failure
1e7ac75 Muhammad Arqam feat(consumer): process queued security records with local statistics
42c171e Muhammad Arqam feat(producer): publish indexed records and consumer termination signals
8dea97c Muhammad Arqam feat(results): add immutable indexed consumer statistics
cfd9330 Muhammad Arqam feat(buffer): implement ArrayBlockingQueue adapter
e03ca4c Muhammad Arqam feat(buffer): implement synchronized bounded buffer using wait and notifyAll
2ced8a0 Muhammad Arqam feat(buffer): define interchangeable bounded queue interface
50b0bb1 Muhammad Arqam feat(producer-consumer): add indexed log messages and termination signals
```

## Validation conclusion

All captured Maven operations succeeded.
All 24 recorded execution configurations passed.
All 20 additional repeated executions passed.
All four invalid configuration checks passed.
Large-dataset record counts matched the generator.
Core sequential equivalence and graceful shutdown were verified.
Structured alert-field equivalence and warmed-up benchmarking remain separate integration tasks.
