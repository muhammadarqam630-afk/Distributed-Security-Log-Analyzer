# Phase 6 - Worker Validation Results

**Contributor:** Muhammad Arqam

**Date:** 2026-12-07T10:16:30.6837142+05:00

**Branch:** arqam/phase-6-distributed

**Tested commit:** 1583f8bd9c40899bc00faa7cb682898fc80405f0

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

Benchmarking: C:\Users\arqam\AppData\Local\Temp\junit-5962572300104667976\test.csv
Records: 100
RUNNABLE | requested=1 | actual=1 | sequential=2.046 ms | parallel=10.509 ms | speedup=0.1947 | efficiency=19.47% | validation=PASS
RUNNABLE | requested=2 | actual=2 | sequential=0.957 ms | parallel=1.808 ms | speedup=0.5292 | efficiency=26.46% | validation=PASS
THREAD   | requested=1 | actual=1 | sequential=0.677 ms | parallel=1.592 ms | speedup=0.4251 | efficiency=42.51% | validation=PASS
THREAD   | requested=2 | actual=2 | sequential=0.573 ms | parallel=1.227 ms | speedup=0.4669 | efficiency=23.35% | validation=PASS

Benchmark configurations: 4
Reports saved to: C:\Users\arqam\AppData\Local\Temp\junit-5962572300104667976\reports
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.314 s -- in com.dsla.benchmark.BenchmarkCliTest
[INFO] Running com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.034 s -- in com.dsla.benchmark.BenchmarkReportExporterTest
[INFO] Running com.dsla.benchmark.BenchmarkResultTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.benchmark.BenchmarkResultTest
[INFO] Running com.dsla.benchmark.BenchmarkRunnerTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.047 s -- in com.dsla.benchmark.BenchmarkRunnerTest
[INFO] Running com.dsla.benchmark.PerformanceMetricsTest
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.011 s -- in com.dsla.benchmark.PerformanceMetricsTest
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
Execution Time: 1.201 ms
========================================

[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.268 s -- in com.dsla.benchmark.phase4.Phase4IntegrationTest
[INFO] Running com.dsla.benchmark.phase4.PipelineBenchmarkTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.055 s -- in com.dsla.benchmark.phase4.PipelineBenchmarkTest
[INFO] Running com.dsla.benchmark.phase4.SynchronizationBenchmarkTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.078 s -- in com.dsla.benchmark.phase4.SynchronizationBenchmarkTest
[INFO] Running com.dsla.benchmark.phase5.ForkJoinReportExporterTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.064 s -- in com.dsla.benchmark.phase5.ForkJoinReportExporterTest
[INFO] Running com.dsla.benchmark.phase5.FourModeBenchmarkTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.034 s -- in com.dsla.benchmark.phase5.FourModeBenchmarkTest
[INFO] Running com.dsla.benchmark.phase5.GranularityAnalyzerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.benchmark.phase5.GranularityAnalyzerTest
[INFO] Running com.dsla.benchmark.phase5.Phase5IntegrationTest
Records=1000 | p=2 | threshold=128 | ForkJoin=2.7796 ms | speedup=0.1600 | validation=PASS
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
Execution Time: 2.884 ms
========================================

Steal count: 4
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
Execution Time: 0.539 ms
========================================

Steal count: 1
Leaf tasks: 1
Security validation: PASS
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.212 s -- in com.dsla.benchmark.phase5.Phase5IntegrationTest
[INFO] Running com.dsla.benchmark.phase5.ScalingMetricsTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.benchmark.phase5.ScalingMetricsTest
[INFO] Running com.dsla.benchmark.phase5.ThresholdOptimizerTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.benchmark.phase5.ThresholdOptimizerTest
[INFO] Running com.dsla.benchmark.phase5.WorkStealingExperimentTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.038 s -- in com.dsla.benchmark.phase5.WorkStealingExperimentTest
[INFO] Running com.dsla.benchmark.ResultValidatorTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.benchmark.ResultValidatorTest
[INFO] Running com.dsla.concurrent.ConcurrentAnalysisResultTest
[INFO] Tests run: 11, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.054 s -- in com.dsla.concurrent.ConcurrentAnalysisResultTest
[INFO] Running com.dsla.dataset.DatasetGeneratorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.091 s -- in com.dsla.dataset.DatasetGeneratorTest
[INFO] Running com.dsla.distributed.DistributedTaskTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.distributed.DistributedTaskTest
[INFO] Running com.dsla.distributed.MalformedMessageTest
[INFO] Tests run: 25, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.042 s -- in com.dsla.distributed.MalformedMessageTest
[INFO] Running com.dsla.distributed.MessageCodecTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.072 s -- in com.dsla.distributed.MessageCodecTest
[INFO] Running com.dsla.distributed.NetworkLogRecordTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.distributed.NetworkLogRecordTest
[INFO] Running com.dsla.distributed.PartialStatisticsTest
[INFO] Tests run: 15, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.014 s -- in com.dsla.distributed.PartialStatisticsTest
[INFO] Running com.dsla.distributed.ProcessingModeTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.distributed.ProcessingModeTest
[INFO] Running com.dsla.distributed.ProtocolConstantsTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.distributed.ProtocolConstantsTest
[INFO] Running com.dsla.distributed.TaskResponseTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.014 s -- in com.dsla.distributed.TaskResponseTest
[INFO] Running com.dsla.distributed.WorkerAnalyzerTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.072 s -- in com.dsla.distributed.WorkerAnalyzerTest
[INFO] Running com.dsla.distributed.WorkerRequestHandlerTest
[WORKER test-worker] task=- PROTOCOL_REJECTED
[WORKER test-worker] task=- PROTOCOL_REJECTED
[WORKER test-worker] task=fe0ec2aa-54dd-4310-bbbf-2f5078284911 mode=FORK_JOIN records=1 successful=false processingMs=0.0362
[WORKER test-worker] task=- PROTOCOL_REJECTED
[WORKER test-worker] task=d8a6bf52-c73d-4768-bf80-5181eb321349 mode=MULTITHREADED records=1 successful=true processingMs=0.6859
[WORKER test-worker] task=49cb070e-6e01-4ee4-9e22-8712f5a6c26c mode=SEQUENTIAL records=1 successful=true processingMs=0.0624
[WORKER test-worker] task=- CONNECTION_TIMEOUT
[WORKER test-worker] task=43c31b30-0c6b-4772-a100-0cbb2440d0ca mode=FORK_JOIN records=1 successful=true processingMs=1.0487
[WORKER test-worker] task=fa6376ec-72c2-4ca6-88e1-5a885ee7da9d mode=SEQUENTIAL records=1 successful=true processingMs=0.0897
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.310 s -- in com.dsla.distributed.WorkerRequestHandlerTest
[INFO] Running com.dsla.distributed.WorkerServerTest
[WORKER test-server] task=- CONNECTION_FAILED
[WORKER test-server] task=- CONNECTION_FAILED
[WORKER test-server] task=1ae8bb08-08e1-4b35-ad99-82db3c80a5da mode=SEQUENTIAL records=2 successful=true processingMs=0.048599
[WORKER test-server] task=99d2266d-2290-4a32-9a2e-90be88577c28 mode=SEQUENTIAL records=2 successful=true processingMs=0.0513
[WORKER test-server] task=- PROTOCOL_REJECTED
[WORKER test-server] task=- PROTOCOL_REJECTED
[WORKER test-server] task=6c584ab2-f4ca-4f20-b9fa-20b36c657b2b mode=SEQUENTIAL records=2 successful=true processingMs=0.0581
[WORKER test-server] task=- PROTOCOL_REJECTED
[WORKER test-server] task=f1acc1ae-e3a5-463e-a793-c39f6574c2b8 mode=SEQUENTIAL records=2 successful=true processingMs=0.0664
[WORKER test-server] task=7ca09f70-ceb5-4536-a275-0d539be50ab5 mode=MULTITHREADED records=2 successful=true processingMs=0.4584
[WORKER test-server] task=aaf9a08e-ff1c-4172-b371-ab8282400b42 mode=FORK_JOIN records=2 successful=true processingMs=0.681101
[WORKER test-server] task=- PROTOCOL_REJECTED
[WORKER test-server] task=9591455c-6026-4754-a66f-35c10ea68340 mode=SEQUENTIAL records=2 successful=true processingMs=0.0467
[WORKER test-server] task=75ea9cfe-b517-4a03-b6fb-4ebed3ecee94 mode=FORK_JOIN records=2 successful=true processingMs=0.6777
[WORKER test-server] task=251d2cd3-c3a1-4d46-a9bd-bb7751a6782c mode=FORK_JOIN records=2 successful=true processingMs=0.8121
[WORKER test-server] task=e39b5f52-c5fa-406e-a26d-a0af952326d1 mode=FORK_JOIN records=2 successful=true processingMs=0.692399
[WORKER test-server] task=8348f3ea-e2ba-45c9-b067-9a3549252381 mode=FORK_JOIN records=2 successful=true processingMs=0.921
[WORKER test-server] task=bc011554-9bbc-4ffd-8a04-26074b3cfc26 mode=FORK_JOIN records=2 successful=true processingMs=1.6919
[WORKER test-server] task=3b0e561c-5b43-481d-b9f8-f99ada9d5fa5 mode=FORK_JOIN records=2 successful=true processingMs=1.0974
[WORKER test-server] task=abb14f76-1177-4184-a756-2c5618715a5e mode=FORK_JOIN records=2 successful=true processingMs=1.435
[WORKER test-server] task=9a3a5043-6d6a-44c4-838e-35d5ee9d8af0 mode=FORK_JOIN records=2 successful=true processingMs=1.764799
[WORKER test-server] task=5dcabb6b-1897-41fb-838b-71338a41f94a mode=SEQUENTIAL records=2 successful=true processingMs=0.0795
[WORKER test-server] task=a66618a6-9b31-422f-8ff5-042002c31c38 mode=SEQUENTIAL records=2 successful=true processingMs=0.0491
[WORKER test-server] task=9d0ffcfc-2891-42a3-ba57-d6970a66e980 mode=SEQUENTIAL records=2 successful=true processingMs=0.0657
[WORKER test-server] task=86dc391e-6ab4-4e68-8c0c-68e02841aaa4 mode=SEQUENTIAL records=2 successful=true processingMs=0.041201
[WORKER test-server] task=a018735e-0879-4efd-9b75-42ce742ef335 mode=SEQUENTIAL records=2 successful=true processingMs=0.0366
[WORKER test-server] task=- CONNECTION_TIMEOUT
[INFO] Tests run: 18, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.534 s -- in com.dsla.distributed.WorkerServerTest
[INFO] Running com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Tests run: 28, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.191 s -- in com.dsla.forkjoin.ForkJoinAnalyzerTest
[INFO] Running com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.forkjoin.ForkJoinConfigurationTest
[INFO] Running com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.012 s -- in com.dsla.forkjoin.ForkJoinPartialResultTest
[INFO] Running com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.023 s -- in com.dsla.forkjoin.ForkJoinPoolManagerTest
[INFO] Running com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.012 s -- in com.dsla.forkjoin.ForkJoinTaskStatisticsTest
[INFO] Running com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.026 s -- in com.dsla.forkjoin.LogAnalysisTaskTest
[INFO] Running com.dsla.forkjoin.LogClassificationActionTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.021 s -- in com.dsla.forkjoin.LogClassificationActionTest
[INFO] Running com.dsla.metrics.ExecutionTimerTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.metrics.ExecutionTimerTest
[INFO] Running com.dsla.model.LogEntryTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.001 s -- in com.dsla.model.LogEntryTest
[INFO] Running com.dsla.parallel.AnalysisRunnableTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.009 s -- in com.dsla.parallel.AnalysisRunnableTest
[INFO] Running com.dsla.parallel.AnalysisThreadTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.parallel.AnalysisThreadTest
[INFO] Running com.dsla.parallel.LogPartitionerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.007 s -- in com.dsla.parallel.LogPartitionerTest
[INFO] Running com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Tests run: 13, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.040 s -- in com.dsla.parallel.MultithreadedAnalyzerTest
[INFO] Running com.dsla.parallel.PartialAnalysisResultTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.PartialAnalysisResultTest
[INFO] Running com.dsla.parallel.ResultMergerTest
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.005 s -- in com.dsla.parallel.ResultMergerTest
[INFO] Running com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.013 s -- in com.dsla.parallel.ThreadLifecycleManagerTest
[INFO] Running com.dsla.parser.LogParserTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.003 s -- in com.dsla.parser.LogParserTest
[INFO] Running com.dsla.Phase2IntegrationTest
Invalid records skipped: 1
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.006 s -- in com.dsla.Phase2IntegrationTest
[INFO] Running com.dsla.producerconsumer.BufferContractTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.022 s -- in com.dsla.producerconsumer.BufferContractTest
[INFO] Running com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.025 s -- in com.dsla.producerconsumer.BufferCoordinationTest
[INFO] Running com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Tests run: 31, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.238 s -- in com.dsla.producerconsumer.ProducerConsumerAnalyzerTest
[INFO] Running com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.008 s -- in com.dsla.producerconsumer.ProducerConsumerWorkerTest
[INFO] Running com.dsla.producerconsumer.QueueMessageTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.producerconsumer.QueueMessageTest
[INFO] Running com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.010 s -- in com.dsla.producerconsumer.WorkerCoordinatorTest
[INFO] Running com.dsla.reader.LogReaderTest
Invalid records skipped: 1
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.022 s -- in com.dsla.reader.LogReaderTest
[INFO] Running com.dsla.ReportGeneratorTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.014 s -- in com.dsla.ReportGeneratorTest
[INFO] Running com.dsla.sequential.SequentialAnalyzerTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.sequential.SequentialAnalyzerTest
[INFO] Running com.dsla.synchronization.ConcurrentFailureMapTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.036 s -- in com.dsla.synchronization.ConcurrentFailureMapTest
[INFO] Running com.dsla.synchronization.CounterTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.052 s -- in com.dsla.synchronization.CounterTest
[INFO] Running com.dsla.ThreatDetectorTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.004 s -- in com.dsla.ThreatDetectorTest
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
[INFO] Total time:  12.505 s
[INFO] Finished at: 2026-12-07T10:16:44+05:00
[INFO] ------------------------------------------------------------------------
```

## Actual worker test summary

| Test class | Tests | Failures | Errors | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|
| WorkerAnalyzerTest | 16 | 0 | 0 | 0 | 0.072 |
| WorkerRequestHandlerTest | 10 | 0 | 0 | 0 | 0.31 |
| WorkerServerTest | 18 | 0 | 0 | 0 | 2.534 |

- Worker tests passed: 44
- Distributed tests passed: 137
- Combined tests passed: 515
- Failures: 0
- Errors: 0
- Skipped: 0

## Independent localhost worker processes

| Worker | Address | Port | Process ID | TCP connected |
|---|---|---:|---:|---|
| validation-worker-1 | 127.0.0.1 | 5001 | 33568 | True |
| validation-worker-2 | 127.0.0.1 | 5002 | 10876 | True |
| validation-worker-3 | 127.0.0.1 | 5003 | 18868 | True |

## Worker startup output

### validation-worker-1

```text
========================================
 DSLA PHASE 6 - DISTRIBUTED WORKER
========================================
Worker ID: validation-worker-1
Process ID: 33568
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
[WORKER validation-worker-1] task=- PROTOCOL_REJECTED
```

### validation-worker-2

```text
========================================
 DSLA PHASE 6 - DISTRIBUTED WORKER
========================================
Worker ID: validation-worker-2
Process ID: 10876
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
[WORKER validation-worker-2] task=- PROTOCOL_REJECTED
```

### validation-worker-3

```text
========================================
 DSLA PHASE 6 - DISTRIBUTED WORKER
========================================
Worker ID: validation-worker-3
Process ID: 18868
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
[WORKER validation-worker-3] task=- PROTOCOL_REJECTED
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
