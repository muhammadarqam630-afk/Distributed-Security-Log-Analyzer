# Phase 4 — Producer–Consumer Interface Contract

**Core contributor:** Muhammad Arqam  
**Integration contributor:** Mahnoor Fatima

## Ownership

Arqam owns `com.dsla.producerconsumer`. Mahnoor owns alternative synchronized accumulators, synchronization demonstrations, application integration and benchmarking. Coordinate shared interface changes before merging.

## Analyzer API

```java
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import com.dsla.producerconsumer.ProducerConsumerResult;

ProducerConsumerAnalyzer analyzer = new ProducerConsumerAnalyzer(
    4, 16, ProducerConsumerAnalyzer.BufferMode.MANUAL);
```

Use `BufferMode.BLOCKING_QUEUE` for ArrayBlockingQueue. The two-argument constructor defaults to BlockingQueue. Counts and capacities must be positive. Each execution creates one producer and the configured consumers.

```java
ProducerConsumerResult stats = analyzer.analyzeStatistics(logs);
// Alternatively, for the existing security reporting interface:
AnalysisResult result = analyzer.analyze(logs);
// Custom threshold: analyzer.analyze(logs, 5);
```

Import `com.dsla.model.AnalysisResult` when using the existing result type. The input `logs` is a `List<LogEntry>` from the existing reader. The two analysis methods perform separate executions; do not add their timings as if they represented one pipeline.

| ProducerConsumerResult accessor | Meaning |
|---|---|
| producedCount() | Data messages published |
| totalLogs() | Records consumed and reconstructed |
| successfulLogins() | Successful count |
| failedLogins() | Failed count |
| otherRecords() | Other statuses |
| failuresByIp() | Failure counts per IP |
| failuresByUsername() | Failure counts per username |
| orderedRecords() | Original input order |
| consumers() | Immutable list of ConsumerResult |

ConsumerResult exposes `consumerId()`, `messages()`, `totalLogs()`, `successfulLogins()`, `failedLogins()`, `otherRecords()`, `failuresByIp()` and `failuresByUsername()`. Worker results are published after successful termination. Workloads may differ.

## Buffer and shutdown contract

`LogBuffer.put(QueueMessage)` and `take()` are interruptible blocking operations. `size()` returns the current occupancy; `capacity()` returns the fixed limit. Data messages carry original indices. Poison pills carry no log and must not affect counters. One poison pill per consumer follows all data messages. Join workers before reading results. Failure cancels peers; incomplete results must not be returned as successful. Handle or propagate InterruptedException; restore interrupt status when catching it at application boundaries.

## Synchronization agreement

Alternative shared accumulators must preserve exact-once counts, failure maps, original ordering where required, immutable final snapshots and compatibility with AnalysisResult. Preserve failure propagation and interruption. Use worker-local reduction as the reference. Keep sequential and Phase 3 modes available. Verify complete structured alert fields during integration.

## Verified milestone

On December 5, 2026, the supplied report recorded 76 new and 204 total passing tests, 24 successful configurations, 20 successful repeated executions and four correctly rejected invalid configurations. Both buffer modes preserved core sequential results and processed 100,000 synthetic records. Final detection is sequential and the full dataset is retained in memory. Timings are illustrative; controlled benchmarking remains separate.

See [actual results](phase-4-arqam-validation-results.md) and [implementation](phase-4-arqam-implementation.md).
