### Exhausted independent-JVM experiment

Date: 2026-12-07T21:22:31.5880637+05:00
Run ID: 20261207-211938-44f60844
Source commit: a3d103f0e3dc25d0058a1ee00d42696bb5115036
Fingerprint: 7D2C7512812353E3D9CD8022D6B727B36282D0DA97CAE7EC921F88E6FE72EB54
Registry: arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003

| Listening address | Port | PID |
|---|---:|---:|
No listening workers on the selected ports.

#### cross-fork_join

Exit code: 1
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/phase6_cross_worker.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 1
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 1
Task=d9d2efa9-7d3c-4a14-af50-444406a7205e Index=1 Attempt=1 Worker=arqam-worker-b Outcome=IO_ERROR ExchangeMs=9.8509
Task=d9d2efa9-7d3c-4a14-af50-444406a7205e Index=1 Attempt=2 Worker=arqam-worker-c Outcome=IO_ERROR ExchangeMs=0.9712
Task=d9d2efa9-7d3c-4a14-af50-444406a7205e Index=1 Attempt=3 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=0.8161
Exhausted task: d9d2efa9-7d3c-4a14-af50-444406a7205e
DISTRIBUTED ANALYSIS FAILED: retry budget exhausted
```
Standard error:
```text
Invalid records skipped: 1
Exception in thread "main" com.dsla.distributed.scheduler.TaskExecutionException: Task d9d2efa9-7d3c-4a14-af50-444406a7205e exhausted 3 attempt(s)
	at com.dsla.distributed.scheduler.DistributedScheduler.executeTask(DistributedScheduler.java:196)
	at com.dsla.distributed.scheduler.DistributedScheduler.lambda$submit$1(DistributedScheduler.java:142)
	at java.base/java.util.concurrent.FutureTask.run(FutureTask.java:264)
	at java.base/java.util.concurrent.Executors$RunnableAdapter.call(Executors.java:539)
	at java.base/java.util.concurrent.FutureTask.run(FutureTask.java:264)
	at java.base/java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1136)
	at java.base/java.util.concurrent.ThreadPoolExecutor$Worker.run(ThreadPoolExecutor.java:635)
	at java.base/java.lang.Thread.run(Thread.java:840)
Caused by: java.net.ConnectException: Connection refused: getsockopt
	at java.base/sun.nio.ch.Net.pollConnect(Native Method)
	at java.base/sun.nio.ch.Net.pollConnectNow(Net.java:684)
	at java.base/sun.nio.ch.NioSocketImpl.timedFinishConnect(NioSocketImpl.java:547)
	at java.base/sun.nio.ch.NioSocketImpl.connect(NioSocketImpl.java:602)
	at java.base/java.net.SocksSocketImpl.connect(SocksSocketImpl.java:351)
	at java.base/java.net.Socket.connect(Socket.java:633)
	at com.dsla.distributed.coordinator.WorkerClient.exchange(WorkerClient.java:225)
	at com.dsla.distributed.coordinator.WorkerClient.exchange(WorkerClient.java:107)
	at com.dsla.distributed.scheduler.DistributedScheduler.executeTask(DistributedScheduler.java:163)
	... 7 more
```

Completed configurations: 1
**Scenario status: PASS**
