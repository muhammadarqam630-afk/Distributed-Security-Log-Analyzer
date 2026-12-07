# Phase 6 — Distributed Worker Implementation

**Contributor:** Muhammad Arqam  
**Project:** Distributed Security Log Analyzer  
**Development stage:** Steps 17–21

## 1. Objective

Implement independent Java worker processes capable of receiving versioned binary authentication-log analysis tasks through TCP sockets, processing assigned records and returning validated partial statistics.

## 2. Architecture

```mermaid
flowchart TD
    A[Incoming TCP connection] --> B[WorkerServer]
    B --> C[Bounded connection queue]
    C --> D[Concurrent request handlers]
    D --> E[MessageCodec]
    E --> F[WorkerAnalyzer]
    F --> G[Sequential analyzer]
    F --> H[Multithreaded analyzer]
    F --> I[ForkJoin analyzer]
    G --> J[PartialStatistics]
    H --> J
    I --> J
    J --> K[TaskResponse]
    K --> L[Binary response over TCP]
```

The worker accepts one distributed task per TCP connection. Connection reuse is not implemented in this stage.

## 3. WorkerAnalyzer

WorkerAnalyzer integrates the existing sequential, multithreaded and Fork/Join processing engines.

The sequential engine uses the original security analysis implementation.

The multithreaded engine separates strictly invalid records before processing valid records and restores the invalid-record count afterward.

The Fork/Join engine returns its validated recursive partial statistics.

The worker enforces a configurable maximum parallelism.

No processing mode silently substitutes a different engine for the requested mode.

## 4. WorkerRequestHandler

The request handler decodes one distributed task, invokes WorkerAnalyzer and sends one successful or failed TaskResponse.

Malformed protocol messages are rejected without constructing an unverified task identifier.

The handler closes its socket through try-with-resources.

Raw authentication records and internal exception details are not returned in error messages.

## 5. WorkerServer

The server uses ServerSocket to accept connections and a fixed-size ThreadPoolExecutor with a bounded ArrayBlockingQueue.

Excess connections are rejected and closed.

A separate scheduled executor enforces connection-lifetime deadlines.

Server telemetry records accepted connections, successful tasks, failed connections, rejected connections, malformed protocol messages, read timeouts, deadline closures, active handlers and peak handler counts.

## 6. Timeout behavior

Socket read timeouts limit inactivity during blocking reads.

Connection deadlines close sockets when their total allowed lifetime expires, including time spent waiting in the connection queue.

Closing sockets unblocks network operations but does not guarantee immediate cancellation of CPU-only processing.

## 7. Graceful shutdown

WorkerServer stops accepting new connections and allows previously submitted work to finish during the configured grace period.

Remaining sockets are subsequently closed, and the handler and deadline executors are stopped.

WorkerMain installs a JVM shutdown hook and reports the actual final resource state.

The automated process-startup script uses explicit process termination for cleanup. This is distinct from the manually demonstrated graceful shutdown.

## 8. Worker command-line usage

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain --help
```

Example:

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5001 arqam-worker-a 2 8 4 15000 30000 5000
```

The arguments specify the bind address, port, worker identifier, handler count, queue capacity, parallelism limit, read timeout, connection deadline and shutdown grace period.

## 9. Actual automated validation

See the generated [Worker Validation Results](phase-6-arqam-worker-validation.md) for actual Maven test reports, test durations, process identifiers, listening ports and TCP connectivity results.

### Worker processing tests

![Worker processing tests](screenshots/phase-06/arqam/05-worker-analyzer-tests.png)

### TCP request handler tests

![TCP request handler tests](screenshots/phase-06/arqam/06-request-handler-tests.png)

### Worker server tests

![Concurrent server tests](screenshots/phase-06/arqam/07-worker-server-tests.png)

### Combined regression tests

![Combined regression tests](screenshots/phase-06/arqam/08-worker-regression-tests.png)

## 10. Independent worker processes

### Worker startup

![Worker process startup](screenshots/phase-06/arqam/09-worker-startup.png)

### Multiple listening workers

![Independent worker JVMs](screenshots/phase-06/arqam/10-independent-worker-processes.png)

### TCP connectivity

![Localhost connectivity](screenshots/phase-06/arqam/11-localhost-connectivity.png)

## 11. Resource cleanup

![Graceful worker shutdown](screenshots/phase-06/arqam/12-graceful-worker-shutdown.png)

## 12. Automated practical validation

![Automated worker validation results](screenshots/phase-06/arqam/13-worker-validation-success.png)

## 13. Security limitations

Protocol version 1 is intended for synthetic authentication logs and controlled laboratory environments.

It does not implement TLS encryption or cryptographically authenticated peers.

Connection deadlines bound socket lifetimes, while interruption of CPU processing remains cooperative.

The server's resource termination indicator covers its owned listening socket, connected sockets and server executors; it is not a general JVM-wide thread audit.

## 14. Conclusion

The worker-side development stage establishes the processing and communication infrastructure required for the distributed coordinator.

The worker processing engines and actual TCP message exchange are tested locally.

Independent worker JVM startup and listening-port connectivity are separate from complete distributed task scheduling.

Coordinator-side retries, task reassignment, duplicate-result prevention, global threat aggregation and real two-computer LAN analysis remain subsequent development stages.

## Appendix A - Actual validation results

# Phase 6 - Worker Validation Results

**Contributor:** Muhammad Arqam

**Date:** 2026-12-07T10:23:37.5242349+05:00

**Branch:** arqam/phase-6-distributed

**Tested commit:** e7056c516fbd935ab2769d88eb7e463e3fd2aeda

## Automated tests and application packaging

```text
[INFO] Scanning for projects...
[INFO] 
[INFO] -------------< com.dsla:distributed-security-log-analyzer >-------------
[INFO] Building distributed-security-log-analyzer 1.0-SNAPSHOT
[INFO]   from pom.xml
[INFO] --------------------------------[ jar ]---------------------------------
[INFO] Loaded 24781 auto-discovered prefixes for remote repository central (prefixes-central.txt)
[INFO] 
[INFO] --- clean:3.5.0:clean (default-clean) @ distributed-security-log-analyzer ---
[INFO] Deleting C:\Users\arqam\Distributed-Security-Log-Analyzer\java\target
[INFO] 
[INFO] --- resources:3.5.0:resources (default-resources) @ distributed-security-log-analyzer ---
[INFO] skip non existing resourceDirectory C:\Users\arqam\Distributed-Security-Log-Analyzer\java\src\main\resources
[INFO] 
[INFO] --- compiler:3.13.0:compile (default-compile) @ distributed-security-log-analyzer ---
[INFO] Recompiling the module because of changed source code.
[INFO] Compiling 82 source files with javac [debug release 17] to target\classes
[INFO] 
[INFO] --- resources:3.5.0:testResources (default-testResources) @ distributed-security-log-analyzer ---
[INFO] skip non existing resourceDirectory C:\Users\arqam\Distributed-Security-Log-Analyzer\java\src\test\resources
[INFO] 
[INFO] --- compiler:3.13.0:testCompile (default-testCompile) @ distributed-security-log-analyzer ---
[INFO] Recompiling the module because of changed dependency.
[INFO] Compiling 59 source files with javac [debug release 17] to target\test-classes
[INFO] 
[INFO] --- surefire:3.2.5:test (default-test) @ distributed-security-log-analyzer ---
[INFO] Using auto detected provider org.apache.maven.surefire.junitplatform.JUnitPlatformProvider
[INFO] 
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.dsla.benchmark.BenchmarkCliTest

Benchmarking: C:\Users\arqam\AppData\Local\Temp\junit-5824590023666716694\test.csv
Records: 100
RUNNABLE | requested=1 | actual=1 | sequential=1.277 ms | parallel=13.174 ms | speedup=0.0970 | efficiency=9.70% | validation=PASS
RUNNABLE | requested=2 | actual=2 | sequential=0.835 ms | parallel=2.681 ms | speedup=0.3115 | efficiency=15.57% | validation=PASS
THREAD   | requested=1 | actual=1 | sequential=0.715 ms | parallel=2.454 ms | speedup=0.2913 | efficiency=29.13% | validation=PASS
THREAD   | requested=2 | actual=2 | sequential=0.586 ms | parallel=1.503 ms | speedup=0.3895 | efficiency=19.47% | validation=PASS

Benchmark configurations: 4
Reports saved to: C:\Users\arqam\AppData\Local\Temp\junit-5824590023666716694\reports
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.289 s -- in com.dsla.benchmark.BenchmarkCliTest
[INFO] Running com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.042 s -- in com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Running com.dsla.benchmark.BenchmarkResultTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.benchmark.BenchmarkResultTest
[INFO] Running com.dsla.benchmark.BenchmarkRunnerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.053 s -- in com.dsla.benchmark.BenchmarkRunnerTest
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
Execution Time: 1.715 ms
========================================

[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.280 s -- in com.dsla.benchmark.phase4.Phase4IntegrationTest
[INFO] Running com.dsla.benchmark.phase4.PipelineBenchmarkTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.070 s -- in com.dsla.benchmark.phase4.PipelineBenchmarkTest
[INFO] Running com.dsla.benchmark.phase4.SynchronizationBenchmarkTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.066 s -- in com.dsla.benchmark.phase4.SynchronizationBenchmarkTest
[INFO] Running com.dsla.benchmark.phase5.ForkJoinReportExporterTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.064 s -- in com.dsla.benchmark.phase5.ForkJoinReportExporterTest
[INFO] Running com.dsla.benchmark.phase5.FourModeBenchmarkTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.030 s -- in com.dsla.benchmark.phase5.FourModeBenchmarkTest
[INFO] Running com.dsla.benchmark.phase5.GranularityAnalyzerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.benchmark.phase5.GranularityAnalyzerTest
[INFO] Running com.dsla.benchmark.phase5.Phase5IntegrationTest
Records=1000 | p=2 | threshold=128 | ForkJoin=3.7168 ms | speedup=0.1172 | validation=PASS
Configurations completed: 1
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Fork/Join
Total Logs: 1000
Valid Logs: 1000
Successful Logins: 800
Failed Logins: 200
Invalid Logs: 0
Total Alerts: 15
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 198.51.100.1 | Failed attempts: 10 | Repeated failed logins from one IP
2. [HIGH] SUSPICIOUS_IP | Target: 198.51.100.2 | Failed attempts: 10 | Repeated failed logins from one IP
3. [HIGH] SUSPICIOUS_IP | Target: 198.51.100.3 | Failed attempts: 10 | Repeated failed logins from one IP
4. [HIGH] SUSPICIOUS_IP | Target: 198.51.100.4 | Failed attempts: 10 | Repeated failed logins from one IP
5. [HIGH] SUSPICIOUS_IP | Target: 198.51.100.5 | Failed attempts: 10 | Repeated failed logins from one IP
6. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.50 | Failed attempts: 50 | Repeated failed logins from one IP
7. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.77 | Failed attempts: 50 | Repeated failed logins from one IP
8. [HIGH] TARGETED_ACCOUNT | Target: admin | Failed attempts: 50 | Repeated failed logins against an account
9. [HIGH] TARGETED_ACCOUNT | Target: root | Failed attempts: 50 | Repeated failed logins against an account
10. [HIGH] TARGETED_ACCOUNT | Target: target_1 | Failed attempts: 10 | Repeated failed logins against an account
11. [HIGH] TARGETED_ACCOUNT | Target: target_2 | Failed attempts: 10 | Repeated failed logins against an account
12. [HIGH] TARGETED_ACCOUNT | Target: target_3 | Failed attempts: 10 | Repeated failed logins against an account
13. [HIGH] TARGETED_ACCOUNT | Target: target_4 | Failed attempts: 10 | Repeated failed logins against an account
14. [HIGH] TARGETED_ACCOUNT | Target: target_5 | Failed attempts: 10 | Repeated failed logins against an account
15. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.50 | admin | Failed attempts: 5 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 2.274 ms
========================================

Steal count: 3
Leaf tasks: 8
Security validation: PASS
Invalid records skipped: 1
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Fork/Join
Total Logs: 2
Valid Logs: 1
Successful Logins: 1
Failed Logins: 0
Invalid Logs: 1
Total Alerts: 0
----------------------------------------
SECURITY ALERTS
----------------------------------------
No suspicious activity detected.
----------------------------------------
Execution Time: 0.564 ms
========================================

Steal count: 1
Leaf tasks: 1
Security validation: PASS
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.258 s -- in com.dsla.benchmark.phase5.Phase5IntegrationTest
[INFO] Running com.dsla.benchmark.phase5.ScalingMetricsTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.benchmark.phase5.ScalingMetricsTest
[INFO] Running com.dsla.benchmark.phase5.ThresholdOptimizerTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.benchmark.phase5.ThresholdOptimizerTest
[INFO] Running com.dsla.benchmark.phase5.WorkStealingExperimentTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.036 s -- in com.dsla.benchmark.phase5.WorkStealingExperimentTest
[INFO] Running com.dsla.benchmark.ResultValidatorTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.benchmark.ResultValidatorTest
[INFO] Running com.dsla.concurrent.ConcurrentAnalysisResultTest
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.051 s -- in com.dsla.concurrent.ConcurrentAnalysisResultTest
[INFO] Running com.dsla.dataset.DatasetGeneratorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.092 s -- in com.dsla.dataset.DatasetGeneratorTest
[INFO] Running com.dsla.distributed.DistributedTaskTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.distributed.DistributedTaskTest
[INFO] Running com.dsla.distributed.MalformedMessageTest
[INFO] Tests run: 25, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.037 s -- in com.dsla.distributed.MalformedMessageTest
[INFO] Running com.dsla.distributed.MessageCodecTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.052 s -- in com.dsla.distributed.MessageCodecTest
[INFO] Running com.dsla.distributed.NetworkLogRecordTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0 s -- in com.dsla.distributed.NetworkLogRecordTest
[INFO] Running com.dsla.distributed.PartialStatisticsTest
[INFO] Tests run: 15, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.021 s -- in com.dsla.distributed.PartialStatisticsTest
[INFO] Running com.dsla.distributed.ProcessingModeTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.distributed.ProcessingModeTest
[INFO] Running com.dsla.distributed.ProtocolConstantsTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.distributed.ProtocolConstantsTest
[INFO] Running com.dsla.distributed.TaskResponseTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.distributed.TaskResponseTest
[INFO] Running com.dsla.distributed.WorkerAnalyzerTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.051 s -- in com.dsla.distributed.WorkerAnalyzerTest
[INFO] Running com.dsla.distributed.WorkerRequestHandlerTest
[WORKER test-worker] task=- PROTOCOL_REJECTED
[WORKER test-worker] task=- PROTOCOL_REJECTED
[WORKER test-worker] task=cb22d6d8-db99-4b5e-8c35-5e053ad236c3 mode=FORK_JOIN records=1 successful=false processingMs=0.028099
[WORKER test-worker] task=- PROTOCOL_REJECTED
[WORKER test-worker] task=ba00ebf7-8df5-4660-9d79-a3b642c06dd0 mode=MULTITHREADED records=1 successful=true processingMs=0.632999
[WORKER test-worker] task=ebd8a009-0d94-45cf-889e-618d1f2bad0c mode=SEQUENTIAL records=1 successful=true processingMs=0.062901
[WORKER test-worker] task=- CONNECTION_TIMEOUT
[WORKER test-worker] task=3adf215f-50e5-4a65-9ad0-704273c0c9ce mode=FORK_JOIN records=1 successful=true processingMs=0.4451
[WORKER test-worker] task=e8c76a3f-fe31-4b72-929b-af9386f7e5e7 mode=SEQUENTIAL records=1 successful=true processingMs=0.040601
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.308 s -- in com.dsla.distributed.WorkerRequestHandlerTest
[INFO] Running com.dsla.distributed.WorkerServerTest
[WORKER test-server] task=- CONNECTION_FAILED
[WORKER test-server] task=- CONNECTION_FAILED
[WORKER test-server] task=0258f24a-c4db-438d-b371-ae5996753a60 mode=SEQUENTIAL records=2 successful=true processingMs=0.0503
[WORKER test-server] task=bfe352e2-22dc-4a90-be49-8c64a9c7b8b8 mode=SEQUENTIAL records=2 successful=true processingMs=0.0942
[WORKER test-server] task=- PROTOCOL_REJECTED
[WORKER test-server] task=- PROTOCOL_REJECTED
[WORKER test-server] task=61a249a5-1377-4e22-92f4-1c40e55cc0c5 mode=SEQUENTIAL records=2 successful=true processingMs=0.0477
[WORKER test-server] task=- PROTOCOL_REJECTED
[WORKER test-server] task=bce6e87f-16f1-4e0a-9cd3-6324fa71df13 mode=SEQUENTIAL records=2 successful=true processingMs=0.0523
[WORKER test-server] task=83a2dcb3-8df9-49f6-b950-9d8d8806b844 mode=MULTITHREADED records=2 successful=true processingMs=0.5235
[WORKER test-server] task=0994181a-8a4e-4758-a91f-142b6619804f mode=FORK_JOIN records=2 successful=true processingMs=1.058
[WORKER test-server] task=- PROTOCOL_REJECTED
[WORKER test-server] task=7b94be55-2402-4292-9c39-bc3ee12a5748 mode=SEQUENTIAL records=2 successful=true processingMs=0.0464
[WORKER test-server] task=3aaae962-1b78-4dcc-813c-4843f2d5f3e8 mode=FORK_JOIN records=2 successful=true processingMs=0.618399
[WORKER test-server] task=fbc909d1-2b7a-4487-be60-362c63af1d88 mode=FORK_JOIN records=2 successful=true processingMs=0.8729
[WORKER test-server] task=32e5ebae-a8dc-483b-ad71-41e22b0690df mode=FORK_JOIN records=2 successful=true processingMs=0.609899
[WORKER test-server] task=09821b62-4bd4-4e13-b8a3-40a0dd7ae443 mode=FORK_JOIN records=2 successful=true processingMs=1.0889
[WORKER test-server] task=5b06d057-89d1-4d25-926e-9bf3eb83a90f mode=FORK_JOIN records=2 successful=true processingMs=0.9492
[WORKER test-server] task=72e1e31e-21a8-4099-aa95-3056ef273fc8 mode=FORK_JOIN records=2 successful=true processingMs=0.9388
[WORKER test-server] task=437f9533-84e4-43c5-a569-400f7d65751e mode=FORK_JOIN records=2 successful=true processingMs=1.123199
[WORKER test-server] task=d746d53d-bf22-45ae-8e42-56a679739ef8 mode=FORK_JOIN records=2 successful=true processingMs=1.1426
[WORKER test-server] task=62684b57-c35e-4e05-a547-b765622977e1 mode=SEQUENTIAL records=2 successful=true processingMs=0.0477
[WORKER test-server] task=25af5a19-850c-42d6-aa23-6b060e826aa4 mode=SEQUENTIAL records=2 successful=true processingMs=0.0721
[WORKER test-server] task=084508a1-c8d0-4ae5-a31e-76188e51bf63 mode=SEQUENTIAL records=2 successful=true processingMs=0.046199
[WORKER test-server] task=e4172611-519d-4a92-a42e-61d1b6c1281e mode=SEQUENTIAL records=2 successful=true processingMs=0.052399
[WORKER test-server] task=d006e0c6-4f7f-4b42-8db3-809b87b59333 mode=SEQUENTIAL records=2 successful=true processingMs=0.0433
[WORKER test-server] task=- CONNECTION_TIMEOUT
[INFO] Tests run: 18, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.441 s -- in com.dsla.distributed.WorkerServerTest
[INFO] Running com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.190 s -- in com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Running com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Running com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Running com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.019 s -- in com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Running com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Running com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.024 s -- in com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Running com.dsla.forkjoin.LogClassificationActionTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.022 s -- in com.dsla.forkjoin.LogClassificationActionTest
[INFO] Running com.dsla.metrics.ExecutionTimerTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.metrics.ExecutionTimerTest
[INFO] Running com.dsla.model.LogEntryTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.001 s -- in com.dsla.model.LogEntryTest
[INFO] Running com.dsla.parallel.AnalysisRunnableTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.parallel.AnalysisRunnableTest
[INFO] Running com.dsla.parallel.AnalysisThreadTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.parallel.AnalysisThreadTest
[INFO] Running com.dsla.parallel.LogPartitionerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.LogPartitionerTest
[INFO] Running com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.042 s -- in com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Running com.dsla.parallel.PartialAnalysisResultTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.PartialAnalysisResultTest
[INFO] Running com.dsla.parallel.ResultMergerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.parallel.ResultMergerTest
[INFO] Running com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.012 s -- in com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Running com.dsla.parser.LogParserTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.parser.LogParserTest
[INFO] Running com.dsla.Phase2IntegrationTest
Invalid records skipped: 1
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.Phase2IntegrationTest
[INFO] Running com.dsla.producerconsumer.BufferContractTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.022 s -- in com.dsla.producerconsumer.BufferContractTest
[INFO] Running com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.024 s -- in com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Running com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.256 s -- in com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Running com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Running com.dsla.producerconsumer.QueueMessageTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.producerconsumer.QueueMessageTest
[INFO] Running com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.016 s -- in com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Running com.dsla.reader.LogReaderTest
Invalid records skipped: 1
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.025 s -- in com.dsla.reader.LogReaderTest
[INFO] Running com.dsla.ReportGeneratorTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.013 s -- in com.dsla.ReportGeneratorTest
[INFO] Running com.dsla.sequential.SequentialAnalyzerTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.sequential.SequentialAnalyzerTest
[INFO] Running com.dsla.synchronization.ConcurrentFailureMapTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.036 s -- in com.dsla.synchronization.ConcurrentFailureMapTest
[INFO] Running com.dsla.synchronization.CounterTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.068 s -- in com.dsla.synchronization.CounterTest
[INFO] Running com.dsla.ThreatDetectorTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.ThreatDetectorTest
[INFO] 
[INFO] Results:
[INFO] 
[INFO] Tests run: 515, Failures: 0, Errors: 0, Skipped: 0
[INFO] 
[INFO] 
[INFO] --- jar:3.5.1:jar (default-jar) @ distributed-security-log-analyzer ---
[INFO] Building jar: C:\Users\arqam\Distributed-Security-Log-Analyzer\java\target\distributed-security-log-analyzer-1.0-SNAPSHOT.jar
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  12.654 s
[INFO] Finished at: 2026-12-07T10:23:51+05:00
[INFO] ------------------------------------------------------------------------
```

## Actual worker test summary

| Test class | Tests | Failures | Errors | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|
| WorkerAnalyzerTest | 16 | 0 | 0 | 0 | 0.051 |
| WorkerRequestHandlerTest | 10 | 0 | 0 | 0 | 0.308 |
| WorkerServerTest | 18 | 0 | 0 | 0 | 2.441 |

- Worker tests passed: 44
- Distributed tests passed: 137
- Combined tests passed: 515
- Failures: 0
- Errors: 0
- Skipped: 0

## Independent localhost worker processes

| Worker | Address | Port | Process ID | TCP connected |
|---|---|---:|---:|---|
| validation-worker-1 | 127.0.0.1 | 5001 | 40860 | True |
| validation-worker-2 | 127.0.0.1 | 5002 | 23164 | True |
| validation-worker-3 | 127.0.0.1 | 5003 | 39636 | True |

## Worker startup output

### validation-worker-1

```text
========================================
 DSLA PHASE 6 - DISTRIBUTED WORKER
========================================
Worker ID: validation-worker-1
Process ID: 40860
Protocol version: 1
Bind address: 127.0.0.1
Listening port: 5001
Concurrent handlers: 2
Queue capacity: 8
Maximum task parallelism: 4
Read timeout (ms): 15000
Connection deadline (ms): 30000
Shutdown grace period (ms): 5000
Supported modes: SEQUENTIAL, MULTITHREADED, FORK_JOIN
Security: trusted laboratory network only
Transport: TCP, no TLS or peer authentication
WORKER READY
Press Ctrl+C to stop the worker.
```

### validation-worker-2

```text
========================================
 DSLA PHASE 6 - DISTRIBUTED WORKER
========================================
Worker ID: validation-worker-2
Process ID: 23164
Protocol version: 1
Bind address: 127.0.0.1
Listening port: 5002
Concurrent handlers: 2
Queue capacity: 8
Maximum task parallelism: 4
Read timeout (ms): 15000
Connection deadline (ms): 30000
Shutdown grace period (ms): 5000
Supported modes: SEQUENTIAL, MULTITHREADED, FORK_JOIN
Security: trusted laboratory network only
Transport: TCP, no TLS or peer authentication
WORKER READY
Press Ctrl+C to stop the worker.
```

### validation-worker-3

```text
========================================
 DSLA PHASE 6 - DISTRIBUTED WORKER
========================================
Worker ID: validation-worker-3
Process ID: 39636
Protocol version: 1
Bind address: 127.0.0.1
Listening port: 5003
Concurrent handlers: 2
Queue capacity: 8
Maximum task parallelism: 4
Read timeout (ms): 15000
Connection deadline (ms): 30000
Shutdown grace period (ms): 5000
Supported modes: SEQUENTIAL, MULTITHREADED, FORK_JOIN
Security: trusted laboratory network only
Transport: TCP, no TLS or peer authentication
WORKER READY
Press Ctrl+C to stop the worker.
```

## Validation scope

- Real TCP request/response handling was verified by automated tests.
- Three independent localhost worker JVMs were started successfully.
- All three listening ports passed TCP connectivity checks.
- Independent-process distributed task scheduling is pending coordinator implementation.
- LAN validation has not yet been performed.
- The automatic process cleanup below uses process termination. Graceful shutdown is verified separately through server tests and manual Ctrl+C execution.

## Automatic process cleanup

- Processes created: 3
- Cleanup errors: 0
- Remaining listeners on selected ports: 0

**Validation status: PASS**

