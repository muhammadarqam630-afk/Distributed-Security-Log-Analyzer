# Phase 6 — Distributed Java Interface Contract

**Project:** Distributed Security Log Analyzer  
**Core implementation:** Muhammad Arqam  
**Optimization and integration:** Mahnoor Fatima

## 1. Ownership

Arqam is responsible for the distributed protocol, task models, worker server, coordinator client, worker registry, scheduler, aggregation, failure handling and core distributed analyzer.

Mahnoor is responsible for controlled benchmarking, distributed optimization, communication overhead analysis, scalability evaluation, application integration and additional integration testing.

Existing Phase 1–5 functionality must be preserved.

## 2. Current implementation status

Arqam's TCP protocol, worker server, coordinator client, partitioner, scheduler, retry and result ledger, global aggregation, production analyzer and CLI are implemented. Saved validation covers localhost integration, large datasets and physical LAN execution and recovery. Existing public API sections are retained. Mahnoor's separate optimization and benchmarking integration remains subject to her own development and validation.

## 3. Network log conversion

```java
NetworkLogRecord networkRecord =
    NetworkLogRecord.fromLogEntry(log);

LogEntry restored =
    networkRecord.toLogEntry();
```

Null input records are represented explicitly as absent records.

## 4. Distributed task construction

```java
DistributedTask task = new DistributedTask(
    UUID.randomUUID(),
    startIndex,
    ProcessingMode.FORK_JOIN,
    parallelism,
    taskThreshold,
    failureThreshold,
    records
);
```

Available accessors:

- `taskId()`
- `startIndex()`
- `endExclusive()`
- `mode()`
- `parallelism()`
- `taskThreshold()`
- `failureThreshold()`
- `records()`
- `recordCount()`

Retries must preserve the same task identifier, range, processing settings and record contents.

## 5. Binary codec

```java
MessageCodec.writeTask(outputStream, task);

DistributedTask received =
    MessageCodec.readTask(inputStream);
```

Response communication:

```java
MessageCodec.writeResponse(
    outputStream,
    response
);

TaskResponse received =
    MessageCodec.readResponse(inputStream);
```

These operations may throw IOException or ProtocolException.

ProtocolException extends IOException.

The codec does not own or close the underlying streams.

## 6. Partial statistics

```java
PartialStatistics statistics =
    PartialStatistics.fromAnalysisResult(result);
```

For Phase 5 recursive processing:

```java
PartialStatistics statistics =
    PartialStatistics.fromForkJoinResult(
        execution.partialResult()
    );
```

Aggregation:

```java
PartialStatistics combined =
    first.merge(second);
```

Verification:

```java
boolean matches =
    combined.matches(
        securityResult,
        readerInvalidRecords
    );
```

Reader-invalid records must be added once at the coordinator, not independently by each worker.

## 7. Worker responses

Successful processing:

```java
TaskResponse response =
    TaskResponse.success(
        task,
        workerId,
        statistics,
        processingNanos
    );
```

Failed processing:

```java
TaskResponse response =
    TaskResponse.failure(
        task,
        workerId,
        "Processing failed",
        processingNanos
    );
```

Validate the response:

```java
boolean identityMatches =
    response.matchesTask(task);
```

A matching task identity does not establish successful processing. The successful flag and result invariants must also be checked.

## 8. Worker-side processing compatibility

Supported modes:

- SEQUENTIAL.
- MULTITHREADED.
- FORK_JOIN.

Sequential processing uses the existing SequentialAnalyzer.

Multithreaded processing must account for strict record validation before invoking the existing compatible multithreaded engine.

Fork/Join processing uses the existing ForkJoinAnalyzer and its verified partial statistics.

No worker mode may silently switch to another processing mode and report the original requested mode.

## 9. Intended integration interfaces

The upcoming worker and coordinator implementation will provide:

- A configurable worker server with explicit bind address and port.
- A worker-side task analysis operation.
- A coordinator client accepting a worker endpoint and task.
- Configurable connection, read and operation deadlines.
- A registry of explicitly configured worker endpoints.
- A scheduler returning accepted task responses and attempt information.
- A distributed analyzer returning an AnalysisResult with execution telemetry.

Exact method signatures for these components will be published after implementation and automated testing.

## 10. Global security equivalence

Partial statistics are not equivalent to complete global security reports.

Security threats can span multiple distributed partitions.

The coordinator must preserve the complete original record coverage and perform compatible global detection.

Use the existing ResultValidator for complete structured result comparison:

```java
new ResultValidator().requireMatch(
    sequentialResult,
    distributedResult
);
```

The initial design retains sequential global threat detection. This limitation must be reflected in performance conclusions.

## 11. Benchmark integration requirements

Mahnoor's benchmark implementation should distinguish:

- Dataset reading.
- Task construction and partitioning.
- Request encoding.
- Network communication.
- Worker processing.
- Response decoding.
- Retries.
- Partial result aggregation.
- Global threat detection.
- Complete distributed execution.

Worker processing durations must not be substituted for coordinator wall-clock duration.

Use repeated controlled measurements, warm-up runs and identical input datasets.

A successful distributed execution must contain no missing or duplicated accepted partitions.

## 12. Related documentation

- [Binary protocol specification](phase-6-distributed-protocol.md)
- [Actual protocol test results](phase-6-arqam-protocol-test-results.md)

Worker server and coordinator interface details will be added after their implementation is verified.

## 13. Implemented worker processing interface

```java
WorkerAnalyzer analyzer = new WorkerAnalyzer(4);

PartialStatistics statistics = analyzer.analyze(task);
```

The constructor argument specifies the maximum permitted task parallelism.

The analyze method may throw InterruptedException or reject unsupported task configurations.

The supported processing modes are SEQUENTIAL, MULTITHREADED and FORK_JOIN.

## 14. Implemented worker request handler

```java
WorkerRequestHandler handler =
    new WorkerRequestHandler(
        "worker-a",
        analyzer,
        15000
    );
```

The handler processes one task per connected socket:

```java
WorkerRequestHandler.Outcome outcome =
    handler.handle(socket);
```

The handler owns and closes the supplied socket.

Available outcomes are SUCCESS, TASK_FAILED, PROTOCOL_REJECTED, CONNECTION_TIMEOUT, CONNECTION_FAILED and INTERRUPTED.

## 15. Implemented worker server

```java
WorkerServer server = new WorkerServer(
    "worker-a",
    InetAddress.getLoopbackAddress(),
    5001,
    2,
    8,
    4,
    15000,
    30000,
    5000
);

server.start();
```

Constructor arguments:

| Argument | Meaning |
|---|---|
| Worker ID | Worker identifier returned in responses |
| Bind address | Explicit listening address |
| Port | TCP listening port; zero requests automatic allocation |
| Handler count | Maximum concurrent connection handlers |
| Queue capacity | Maximum queued connections |
| Maximum parallelism | Local task-processing limit |
| Read timeout | Socket read inactivity timeout in milliseconds |
| Connection deadline | Maximum socket lifetime in milliseconds |
| Shutdown grace | Graceful shutdown period in milliseconds |

Available lifecycle methods:

- `start()`
- `port()`
- `workerId()`
- `isRunning()`
- `awaitStopped()`
- `snapshot()`
- `close()`
- `isTerminated()`

WorkerServer implements AutoCloseable and is single-use.

The snapshot exposes accepted connections, successful tasks, failed connections, rejected connections, malformed protocol messages, read timeouts, deadline closures, active handlers, peak handlers, queued connections and open connections.

Snapshot counters are diagnostic and may be observed while updates are in progress.

## 16. Worker CLI

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5001 worker-a 2 8 4 15000 30000 5000
```

Independent workers must use different listening ports on the same computer.

For authorized LAN deployment, bind to the appropriate actual local network address.

Do not use public internet exposure.

## 17. Coordinator integration requirements

The coordinator must open a connection, send exactly one task frame, read exactly one response frame and close the connection.

It must validate the response UUID, assigned range, mode, success flag and result invariants.

The same task identifier must be preserved during retries.

Connection failure or deadline expiry must never be interpreted as successful analysis.

The coordinator's retry scheduler and duplicate-result prevention remain upcoming implementation components.

## 18. Worker validation evidence

- [Worker implementation documentation](phase-6-arqam-worker-implementation.md)
- [Actual worker validation results](phase-6-arqam-worker-validation.md)

## 19. Implemented coordinator socket client

**Package:** `com.dsla.distributed.coordinator`

The WorkerClient establishes TCP connections with independent worker processes, sends distributed tasks and receives validated responses.

### Client configuration

```java
WorkerClient client = new WorkerClient(
    2000,
    15000,
    30000
);
```

The constructor arguments specify:

1. Connection timeout in milliseconds.
2. Read inactivity timeout in milliseconds.
3. Overall operation deadline in milliseconds.

The default constructor uses the same configuration.

### Communication using a registered endpoint

```java
TaskResponse response =
    client.exchange(endpoint, task);
```

### Communication using a resolved socket address

```java
TaskResponse response =
    client.exchange(
        socketAddress,
        expectedWorkerId,
        task
    );
```

Both operations may throw IOException or InterruptedException.

ProtocolException and SocketTimeoutException are specialized IOException types.

A valid unsuccessful TaskResponse represents a structured remote processing failure.

The caller must inspect the successful flag before accepting the returned statistics.

WorkerClient does not automatically retry requests.

### Available configuration methods

- `connectTimeoutMs()`
- `readTimeoutMs()`
- `operationTimeoutMs()`

### Response validation

The client verifies:

- Task UUID.
- Original starting record index.
- Assigned record count.
- Requested processing mode.
- Expected worker identifier.
- Protocol-level response invariants.

Worker identity verification is an application-level consistency check rather than cryptographic authentication.

## 20. Worker endpoint configuration

**Package:** `com.dsla.distributed.model`

WorkerEndpoint represents an immutable and validated worker identity, IPv4 address and TCP port.

### Direct construction

```java
WorkerEndpoint endpoint =
    new WorkerEndpoint(
        "arqam-worker-a",
        "127.0.0.1",
        5001
    );
```

### Configuration parsing

```java
WorkerEndpoint endpoint =
    WorkerEndpoint.parse(
        "arqam-worker-a@127.0.0.1:5001"
    );
```

The supported configuration format is:

`worker-id@IPv4-address:port`

### Available methods

- `workerId()`
- `host()`
- `port()`
- `socketAddress()`
- `addressKey()`
- `toString()`

### Validation requirements

- Worker identifiers must contain between 1 and 64 permitted characters.
- IPv4 addresses must contain four valid numeric components.
- TCP ports must be between 1 and 65535.
- Unspecified and multicast addresses are rejected.
- Ambiguous IPv4 components with leading zeros are rejected.

The current implementation supports numeric IPv4 addresses.

Hostname-based and IPv6 configurations are not implemented in this stage.

The expected worker identifier must exactly match the identifier returned by WorkerMain.

## 21. Worker registry

**Package:** `com.dsla.distributed.coordinator`

WorkerRegistry maintains an immutable and ordered collection of configured worker endpoints.

### Registry creation

```java
WorkerRegistry registry =
    WorkerRegistry.parse(
        "arqam-worker-a@127.0.0.1:5001,"
        + "arqam-worker-b@127.0.0.1:5002,"
        + "arqam-worker-c@127.0.0.1:5003"
    );
```

Alternatively, construct the registry using a list of WorkerEndpoint objects.

```java
WorkerRegistry registry =
    new WorkerRegistry(endpoints);
```

### Available methods

| Method | Responsibility |
|---|---|
| `endpoints()` | Return immutable endpoint list |
| `size()` | Return registered worker count |
| `get(index)` | Retrieve worker by index |
| `containsWorker(workerId)` | Check registered worker identity |
| `requireWorker(workerId)` | Retrieve worker by identifier |
| `cyclicEndpoint(index)` | Select worker cyclically |

### Registry constraints

- Minimum registered workers: 1.
- Maximum registered workers: 64.
- Duplicate worker identifiers are rejected.
- Duplicate network endpoints are rejected.
- Registration order is preserved.
- External modification of the registry is prevented.

### Cyclic selection example

| Task index | Selected worker |
|---:|---|
| 0 | Worker A |
| 1 | Worker B |
| 2 | Worker C |
| 3 | Worker A |
| 4 | Worker B |
| 5 | Worker C |

Registry membership represents configuration rather than verified network availability.

Cyclic selection is not a complete dynamic load-balancing strategy.

## 22. Distributed task partitioning

**Package:** `com.dsla.distributed.scheduler`

TaskPartitioner divides authentication-log records into contiguous, non-overlapping distributed tasks.

### Creating distributed tasks

```java
List<DistributedTask> tasks =
    TaskPartitioner.partition(
        logs,
        1024,
        ProcessingMode.FORK_JOIN,
        4,
        128,
        5
    );
```

### Method parameters

| Parameter | Meaning |
|---|---|
| logs | Original input-list records |
| 1024 | Distributed partition size |
| ProcessingMode.FORK_JOIN | Worker processing mode |
| 4 | Worker-side parallelism |
| 128 | Recursive Fork/Join threshold |
| 5 | Security failure threshold |

### Partitioning guarantees

- Unique task identifiers.
- Contiguous record ranges.
- Preservation of original record ordering.
- No missing record positions.
- No overlapping record ranges.
- Preservation of null and malformed input-list records.
- Preservation of requested processing configuration.
- Immutable returned task list.

The maximum supported partition size is 4096 records.

Empty datasets produce no remote tasks.

Reader-rejected CSV records remain separately accounted for at the coordinator.

### Coverage verification

```java
TaskPartitioner.verifyCoverage(
    tasks,
    logs.size()
);
```

This verification checks complete ordered range coverage and unique task identifiers.

It rejects missing, duplicated, overlapping and incorrectly ordered task definitions.

### Partitioning example

For 112 input records and a partition size of 30:

| Task | Start index | Exclusive end index | Records |
|---|---:|---:|---:|
| 1 | 0 | 30 | 30 |
| 2 | 30 | 60 | 30 |
| 3 | 60 | 90 | 30 |
| 4 | 90 | 112 | 22 |
| Total | | | 112 |

## 23. Scheduler integration requirements

The upcoming production distributed scheduler must:

- Preserve original task identifiers and contents during retries.
- Execute distributed tasks using bounded concurrency.
- Apply bounded retry attempts.
- Distinguish remote processing failures from communication failures.
- Reassign eligible failed tasks to alternative workers.
- Prevent duplicate accepted responses.
- Validate successful responses before aggregation.
- Record actual worker assignments and attempt outcomes.
- Handle unavailable worker processes.
- Preserve complete record coverage.
- Release communication and scheduling resources.
- Fail explicitly when complete task coverage cannot be established.

Remote execution may occur more than once when communication fails after worker processing.

However, each task result must be accepted and aggregated at most once by the coordinator.

Cyclic worker selection must not be treated as a complete dynamic load-balancing or worker-health monitoring strategy.

The production scheduler and retry mechanisms remain subsequent development components.

## 24. Practical communication probe

An executable validation utility is available at:

`com.dsla.distributed.coordinator.WorkerClientProbe`

### Source file

`java/src/test/java/com/dsla/distributed/coordinator/WorkerClientProbe.java`

The probe is compiled into the Maven test classes directory.

### Application compilation

```powershell
mvn -f java/pom.xml clean package
```

Complete compilation before starting independent worker processes.

### Start Worker A

Execute in a separate PowerShell terminal:

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5001 arqam-worker-a
```

### Start Worker B

Execute in another PowerShell terminal:

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5002 arqam-worker-b
```

### Start Worker C

Execute in another PowerShell terminal:

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5003 arqam-worker-c
```

All workers must display WORKER READY before coordinator execution.

### Coordinator configuration

```powershell
$cp = "java/target/classes;java/target/test-classes"

$registry = "arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003"
```

### Sequential remote processing

```powershell
java -cp $cp com.dsla.distributed.coordinator.WorkerClientProbe datasets/sample/auth_sample.csv $registry SEQUENTIAL 16
```

### Multithreaded remote processing

```powershell
java -cp $cp com.dsla.distributed.coordinator.WorkerClientProbe datasets/sample/auth_sample.csv $registry MULTITHREADED 16
```

### Fork/Join remote processing

```powershell
java -cp $cp com.dsla.distributed.coordinator.WorkerClientProbe datasets/sample/auth_sample.csv $registry FORK_JOIN 16
```

### Automated practical validation

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\scripts\validate-phase6-coordinator.ps1"
```

### Validation responsibilities

The communication probe verifies:

- Complete original record coverage.
- Successful communication with independent worker JVMs.
- Correct task and worker identities.
- Unique accepted task responses.
- Individual remote partition statistics.
- Combined partial statistics.
- Equivalence with sequential statistical analysis.

The probe dispatches tasks sequentially.

It is not the production concurrent distributed coordinator.

Probe loop durations include local correctness verification and must not be interpreted as controlled distributed performance measurements.

Stop all independent worker processes using Ctrl+C after completing validation.

## 25. Coordinator validation evidence

### Implementation documentation

[Coordinator client and distributed task partitioning implementation](phase-6-arqam-coordinator-implementation.md)

### Actual execution results

[Actual coordinator validation results](phase-6-arqam-coordinator-validation.md)

### Automated test coverage

| Test class | Tests |
|---|---:|
| WorkerClientTest | 20 |
| WorkerEndpointTest | 10 |
| WorkerRegistryTest | 13 |
| TaskPartitionerTest | 18 |
| Total new coordinator tests | 61 |

The validation targets for this development stage are:

- 198 dedicated Phase 6 automated tests.
- 576 combined regression tests.
- Three independent localhost worker JVMs.
- Nine practical communication configurations.
- Complete partial statistical equivalence.
- Zero missing or duplicated accepted task responses in the probe.

Actual execution outcomes and measured durations are recorded in the linked validation report.

### Remaining implementation requirements

Production concurrent scheduling, bounded retries, task reassignment, worker failure handling, duplicate-result prevention, complete structured global security aggregation and real two-computer LAN validation remain upcoming development stages.

### Security limitations

Protocol version 1 does not provide TLS encryption or cryptographically authenticated worker identities.

Communication must remain restricted to localhost or authorized laboratory networks using synthetic authentication-log datasets.

## 26. Concurrent distributed scheduler

Package: `com.dsla.distributed.scheduler`.

```java
RetryPolicy policy = new RetryPolicy(3, 50);
DistributedScheduler scheduler = new DistributedScheduler(
    registry, new WorkerClient(), 3, policy
);
ScheduleResult result = scheduler.schedule(tasks, logs.size());
```

Imports: `WorkerClient` and `WorkerRegistry` are in `com.dsla.distributed.coordinator`. `DistributedScheduler`, `RetryPolicy`, `ScheduleResult`, `TaskAttempt`, `TaskExecutionException` and `TaskResultLedger` are in `com.dsla.distributed.scheduler`.

The schedule method accepts an ordered complete task list and the number of original input-list records (excluding reader-rejected CSV rows). It throws IOException or InterruptedException. TaskExecutionException extends IOException. Local configuration violations can throw IllegalArgumentException. One scheduling operation per instance may be active; sequential reuse is supported. The effective concurrency is capped at the number of registered endpoints and input tasks. Each endpoint has one in-flight exchange per run.

## 27. Retry policy and failure telemetry

`RetryPolicy(int maxAttempts, int retryDelayMs)` accepts 1-64 total attempts and 0-5000 ms retry delay. `defaults()` returns three attempts and 50 ms delay. The first attempt counts toward the budget.

Retries preserve the original task object, identifier and data, rotating through registered endpoints. Timeout, protocol error, other I/O error and explicit remote failure are eligible for retries. Interruption and local programming errors are not retried. Exhaustion throws `TaskExecutionException`; `taskId()` and `attempts()` expose the exhausted task and its completed attempts. No successful partial schedule is returned.

`TaskAttempt` provides `taskId()`, `taskIndex()`, `attemptNumber()`, `workerId()`, `outcome()`, `elapsedNanos()` and `elapsedMilliseconds()`. Outcomes are SUCCESS, TIMEOUT, PROTOCOL_ERROR, IO_ERROR and REMOTE_FAILURE.

## 28. Result ledger and successful schedule

`TaskResultLedger(List<DistributedTask> tasks, int expectedRecords)` validates complete partition coverage.

`accept(TaskResponse response, String expectedWorkerId)` is synchronized. It returns true for a first valid response, false for a consistent duplicate, throws IllegalArgumentException for an unacceptable response and IllegalStateException for conflicting duplicate statistics. The expected worker ID must come from the actual assigned endpoint, not the response itself.

`acceptedCount()`, `duplicateResponses()` and `finish()` expose acceptance state. `finish()` requires complete coverage and returns immutable ordered responses.

`ScheduleResult` exposes `responses()`, `attempts()`, `peakConcurrentExchanges()`, `duplicateResponses()`, `elapsedNanos()`, `elapsedMilliseconds()`, `retryAttempts()`, `failedAttempts()`, `reassignments()` and `successfulWorkers()`.

The scheduler returns responses in original task order; telemetry is ordered by task index and attempt number. Retry/reassignment metrics refer to completed attempts in a successful scheduling operation. Peak exchange concurrency is not remote CPU utilization. The next-stage aggregator must merge only `responses()`, never individual attempt records. Reader-invalid rows must be accounted for exactly once outside the remote task list. Full global security detection remains the next development stage.

## 29. Scheduler validation evidence

- [Scheduler implementation](phase-6-arqam-scheduler-implementation.md)
- [Actual scheduler validation](phase-6-arqam-scheduler-validation.md)

At-most-once result acceptance is run-local and in-memory. Remote computation may repeat after a lost response. No durable exactly-once execution, global scheduling deadline, heartbeat monitoring or cryptographic peer authentication is claimed. The independent-worker validation is restricted to authorized localhost experiments.

## 30. Distributed execution configuration

Package: `com.dsla.distributed.analysis`.

```java
DistributedConfiguration config = new DistributedConfiguration(
    1024, ProcessingMode.FORK_JOIN, 4, 128, 5, 3,
    new RetryPolicy(3, 50), 2000, 15000, 30000
);
```

Constructor order: partition size, worker processing mode, worker parallelism, recursive task threshold, security failure threshold, maximum coordinator concurrency, retry policy, connection timeout, read timeout and operation timeout. Timeouts are in milliseconds. Defaults are the values above. Registry endpoints must be configured separately. The security threshold belongs to configuration, not the reader-invalid argument.

## 31. Production distributed analyzer

Imports: `DistributedConfiguration`, `DistributedAnalyzer`, `DistributedExecutionResult` and `DistributedResultAggregator` are in `com.dsla.distributed.analysis`; `WorkerRegistry` is in `com.dsla.distributed.coordinator`; `ProcessingMode` is in `com.dsla.distributed.model`; `RetryPolicy` and `ScheduleResult` are in `com.dsla.distributed.scheduler`.

```java
WorkerRegistry registry = WorkerRegistry.parse(
    "arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002"
);
DistributedAnalyzer analyzer = new DistributedAnalyzer(config, registry);
DistributedExecutionResult execution = analyzer.execute(logs, readerInvalidRecords);
AnalysisResult result = execution.securityResult();
```

`execute(logs)` assumes zero reader-invalid rows. `analyze(logs)` and `analyze(logs, readerInvalidRecords)` return the existing AnalysisResult. All execution methods may throw IOException or InterruptedException. TaskExecutionException extends IOException and exposes exhausted task UUID and attempt history. Local configuration/invariant violations may throw unchecked exceptions. A successful partial analysis is not returned after exhaustion. Sequential reuse is supported; do not invoke the same analyzer concurrently.

## 32. Aggregation contract

```java
DistributedResultAggregator.Aggregation aggregation =
    new DistributedResultAggregator().aggregate(
        tasks, schedule.responses(), logs.size(), readerInvalidRecords, config.failureThreshold());
```

The input responses must be the complete successful scheduler response list in original task order. The aggregator rechecks complete partition coverage, successful response identities/ranges/modes, matching thresholds and record counts. It rejects repeated or missing response entries. Worker identity verification belongs to the scheduler/client. It merges remote counts/maps and uses the existing ThreatDetector on original failed-event history because protocol version 1 lacks timestamps. The detector's failed count and maps must match the remote reduction. Reader-invalid rows are added once. It exposes `securityResult()`, `mergedStatistics()`, `mergeNanos()` and `globalDetectionNanos()`.

## 33. Execution and benchmark telemetry

`DistributedExecutionResult` exposes:

- `configuration()`, `securityResult()`, `mergedStatistics()`, `schedule()`
- `readerInvalidRecords()`, `inputRecords()`, `taskCount()`
- `partitionNanos()`, `mergeNanos()`, `globalDetectionNanos()`, `totalExecutionNanos()`
- `partitionMilliseconds()`, `schedulingMilliseconds()`, `mergeMilliseconds()`, `globalDetectionMilliseconds()`, `aggregationMilliseconds()`, `totalExecutionMilliseconds()`

`execution.schedule()` provides actual retries, reassignments, failed attempts, successful worker IDs, peak concurrent exchanges, duplicate response count, accepted responses and attempt telemetry as documented in Sections 26-28. Input-record count excludes reader-rejected rows. AnalysisResult retains mutable methods for backward compatibility; treat completed results as read-only.

For comparable benchmarks, load the dataset once, keep the same input and threshold for all modes, time the complete execute operation, and use the existing ResultValidator outside the measured interval:

```java
AnalysisResult expected = new SequentialAnalyzer(config.failureThreshold()).analyze(logs, readerInvalidRecords);
new ResultValidator().requireMatch(expected, execution.securityResult());
```

Do not use worker processing duration alone as end-to-end runtime; do not merge individual attempt results. Optional sequential verification and report writing are outside the analyzer's execution timing. The coordinator's global failed-event pass is included. No speedup or exactly-once computation is implied by these APIs.

## 34. Production coordinator CLI

```powershell
$registry = "arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002"
java -cp java/target/classes com.dsla.distributed.cli.CoordinatorMain --dataset datasets/sample/auth_sample.csv --workers $registry --mode FORK_JOIN --partition-size 16 --verify --attempts
```

Workers must already be running with matching identities. Use `--help` for all settings. `--verify` enables full structured sequential equivalence verification; without it, the CLI does not claim a reference comparison. `--report <path>` exports the security report after successful analysis/verification. The CLI returns nonzero on uncaught failure and does not print the success marker. Use a fresh output path for failure tests so previous reports cannot be mistaken for new output.

## 35. Integration validation and limitations

- [Integration implementation](phase-6-arqam-integration-implementation.md)
- [Actual integration validation](phase-6-arqam-integration-validation.md)

The validation stage uses actual independent JVMs on localhost and compares all structured security fields. Run-local at-most-once result acceptance is preserved. Protocol v1 remains restricted to trusted laboratory networks; there is no TLS, cryptographic authentication or Byzantine-worker protection. Real LAN and large-dataset performance experiments remain pending.

<!-- BEGIN DSLA-ARQAM-LAN -->
## 36. Physical LAN validation and integration handoff

The existing configuration, scheduler, analyzer and coordinator APIs in Sections 19-35 remain unchanged. The Arqam implementation has recorded localhost large-dataset validation and two-computer LAN execution and recovery evidence. See [final implementation index](phase-6-arqam-final.md) and [LAN validation report](phase-6-arqam-lan-validation.md).

Mahnoor can use DistributedAnalyzer.execute(logs, readerInvalidRecords) and DistributedExecutionResult for controlled benchmarking. Compare equivalent timing boundaries, exclude optional reference verification from measured analyzer time, and retain the global detection cost. Fixed retry rotation and one exchange per endpoint are current scheduler constraints; adaptive allocation is not implied. Existing worker IDs must match the registry. Do not expose the unauthenticated protocol publicly.
<!-- END DSLA-ARQAM-LAN -->
