# Phase 3 — Parallel Analysis Interface Contract

**Project:** DSLA  
**Core contributor:** Muhammad Arqam  
**Integration contributor:** Mahnoor Fatima  
**Validation:** 2 December 2026

## Ownership and compatibility

Arqam owns `com.dsla.parallel`: partitioning, local analysis, workers, lifecycle, reduction and the demonstration. Mahnoor integrates execution modes, reporting, synchronization demonstrations and benchmarks at the application level. Coordinate changes to shared classes before merging; retain sequential execution and Phase 2 detection/reporting conventions.

## Public API

```java
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.parallel.PartialAnalysisResult;
import com.dsla.parallel.ResultMerger;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import java.util.List;
```

Given a `List<LogEntry> logs` from the existing reader:

```java
MultithreadedAnalyzer analyzer = new MultithreadedAnalyzer(4,
        MultithreadedAnalyzer.WorkerMode.RUNNABLE);
AnalysisResult result = analyzer.analyze(logs);
AnalysisResult custom = analyzer.analyze(logs, 5);
ResultMerger.MergedStatistics statistics = analyzer.analyzeStatistics(logs);
List<PartialAnalysisResult> partials = analyzer.analyzePartials(logs);
int actualWorkers = analyzer.getActualThreadCount(logs.size());
```

Use `WorkerMode.THREAD` for the Thread subclass; the one-argument constructor defaults to RUNNABLE. Each analysis call performs a fresh computation; do not time multiple calls as though they were one execution.

`MergedStatistics` exposes `totalLogs()`, `successfulLogins()`, `failedLogins()`, `otherRecords()`, `failuresByIp()`, `failuresByUsername()` and `records()`. `PartialAnalysisResult` exposes partition ID, local counts, failure maps and records via getters. Both preserve read-only collections. `ResultMerger.mergeStatistics(partials)` reduces results in partition-ID order. `ResultMerger.merge(partials)` and its threshold overload replay the existing sequential analyzer on ordered records to produce the compatible final result.

## Input and error contract

Supply non-null records and do not mutate the input or entries during analysis. Worker count and custom failure threshold must be positive. Worker count is capped by record count, with zero active workers for an empty dataset. Worker failures must not return a successful incomplete report. Handle InterruptedException at the caller boundary and restore the interrupt flag if catching it. Invalid input accounting remains with the existing reader and detector; `otherRecords` is not an invalid CSV count.

```java
try {
    AnalysisResult result = analyzer.analyze(logs);
    // Pass result to the existing report generator using its existing API.
} catch (InterruptedException e) {
    Thread.currentThread().interrupt();
    System.err.println("Parallel analysis interrupted.");
}
```

## Verified interface behavior

| Validation | Observed outcome |
|---|---|
| New core tests | 49/49 passed |
| Existing regression tests | 43/43 passed |
| Combined test suite | 92/92 passed; zero failures, errors or skips |
| Packaging | BUILD SUCCESS; 4.655 s |
| Sample Runnable workers | 1, 2, 4, 8: core equivalence true |
| Sample Thread workers | 4: core equivalence true |
| Sample totals | 112 records; 77 success; 35 failed; 0 other |
| Sample suspicious maps | 4 IPs and 4 usernames |
| Large dataset Runnable / Thread | 4 / 8 workers; both 100000 records, 80000 success, 20000 failed; core equivalence true |
| Repeated Runnable executions | 10/10 passed |
| Zero workers | IllegalArgumentException: Thread count must be positive |

## Benchmarking agreement

The complete pipeline includes partitioning, thread creation and execution, result merging and global sequential detection. CSV reading is outside the demo timing. Do not report statistics-only timings as full threat detection. Use warm-up runs, repeated measurements, comparable inputs, consistent timing boundaries and complete alert-field comparisons. The sample two-worker Runnable pipeline was observed at 10.5180 ms; large dataset pipelines at 119.4735 ms (4 Runnable) and 117.8990 ms (8 Thread). These single-run figures are functional demonstration measurements, not proof of scalable acceleration.

See [implementation and complete measured results](phase-3-arqam-implementation.md) for all timings, worker partitions, security findings and Git history. Integration of the existing Main/report generator and final PR review have not been verified by the supplied screenshots.
