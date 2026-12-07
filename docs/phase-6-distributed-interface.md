# Phase 6 — Distributed Java Interface Contract

**Project:** Distributed Security Log Analyzer  
**Core implementation:** Muhammad Arqam  
**Optimization and integration:** Mahnoor Fatima

## 1. Ownership

Arqam is responsible for the distributed protocol, task models, worker server, coordinator client, worker registry, scheduler, aggregation, failure handling and core distributed analyzer.

Mahnoor is responsible for controlled benchmarking, distributed optimization, communication overhead analysis, scalability evaluation, application integration and additional integration testing.

Existing Phase 1–5 functionality must be preserved.

## 2. Current implementation status

The communication models and binary codec are implemented in the distributed package.

The worker server, coordinator client and distributed scheduler are subsequent development components.

The public interfaces in Sections 3–8 are the implemented protocol foundation. Section 9 describes the intended integration interfaces, which are subject to final implementation verification.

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