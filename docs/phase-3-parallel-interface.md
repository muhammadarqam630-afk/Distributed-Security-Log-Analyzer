# Phase 3 — Parallel Analysis Interface Contract

## Project

Distributed Security Log Analyzer (DSLA)

## Purpose

Define the interfaces between the core multithreading implementation and application integration, validation and performance benchmarking.

## Ownership

Muhammad Arqam owns the core `com.dsla.parallel` implementation, including partitioning, workers, partial results, thread lifecycle management and result merging.

Mahnoor Fatima owns application-level integration, additional validation, benchmarking and related documentation, according to the agreed Phase 3 task division.

## Package

`com.dsla.parallel`

## Public Analyzer Interface

Import:

```java
import com.dsla.parallel.MultithreadedAnalyzer;
```

Create a Runnable-based analyzer:

```java
MultithreadedAnalyzer analyzer =
    new MultithreadedAnalyzer(
        4,
        MultithreadedAnalyzer.WorkerMode.RUNNABLE
    );
```

Create a Thread-based analyzer:

```java
MultithreadedAnalyzer analyzer =
    new MultithreadedAnalyzer(
        4,
        MultithreadedAnalyzer.WorkerMode.THREAD
    );
```

Analyze security logs:

```java
AnalysisResult result = analyzer.analyze(logs);
```

Analyze using a custom failure threshold:

```java
AnalysisResult result = analyzer.analyze(logs, 5);
```

Retrieve merged parallel statistics:

```java
ResultMerger.MergedStatistics statistics =
    analyzer.analyzeStatistics(logs);
```

Retrieve individual worker results:

```java
List<PartialAnalysisResult> partials =
    analyzer.analyzePartials(logs);
```

Determine the actual number of workers:

```java
int actualWorkers =
    analyzer.getActualThreadCount(logs.size());
```

## Input Contract

The analyzer accepts a list of existing `LogEntry` objects.

Input records should be produced by the existing Phase 2 LogReader. Null records are not supported. The input collection and its entries must not be modified while the analyzer is taking its snapshot.

## Output Contract

The complete analyzer returns the existing Phase 2 `AnalysisResult`.

The statistics-only method returns merged worker counters, failure maps and ordered records.

The current implementation retains original record order and delegates final threat detection to the existing sequential detector.

## Supported Worker Modes

- `RUNNABLE`
- `THREAD`

Both modes perform equivalent analysis.

## Error Handling

A non-positive requested thread count is rejected.

Worker execution failures prevent the analyzer from returning an incomplete successful result.

InterruptedException must be propagated or handled at the application boundary.

## Compatibility Requirements

- Existing sequential execution must remain available.
- Phase 2 threat detection rules must remain unchanged.
- Existing report generation interfaces must remain functional.
- Cross-partition failures must not be lost.
- Time-dependent detection must preserve the existing detector's input semantics.
- Malformed-record reporting remains the responsibility of the existing reader and detector integration.

## Performance Measurement

Measure file reading, partitioning, worker execution, merging and global detection separately when possible.

Do not present the statistics-only processing time as the execution time of complete threat detection.

The full compatibility pipeline includes repeated sequential detection and may be slower than the original sequential implementation.

## Integration Agreement

Core parallel classes should not be independently rewritten by both contributors.

Changes to shared interfaces must be coordinated before merging.