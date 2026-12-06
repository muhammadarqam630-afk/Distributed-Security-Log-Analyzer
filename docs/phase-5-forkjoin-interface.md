# Phase 5 — Fork/Join Interface Contract

**Project:** Distributed Security Log Analyzer (DSLA)  
**Core contributor:** Muhammad Arqam  
**Optimization contributor:** Mahnoor Fatima

## 1. Ownership

Arqam owns the core implementation under `com.dsla.forkjoin`.

Mahnoor is responsible for optimization, controlled benchmarking, granularity evaluation, locality experiments, application integration and additional integration testing.

Existing sequential, multithreaded and producer–consumer functionality must be preserved.

## 2. Analyzer configuration

```java
ForkJoinConfiguration configuration =
    new ForkJoinConfiguration(4, 1024, 5);

ForkJoinAnalyzer analyzer =
    new ForkJoinAnalyzer(configuration);
```

The parameters represent:

- Pool parallelism.
- Maximum recursive leaf-task size.
- Security failure threshold.

The task threshold and security threshold are independent.

## 3. Complete analysis

```java
ForkJoinExecutionResult execution =
    analyzer.execute(logs, readerInvalidRecords);
```

Alternatively:

```java
AnalysisResult result =
    analyzer.analyze(logs, readerInvalidRecords);
```

The additional method argument represents malformed records rejected by LogReader, not the security failure threshold.

## 4. Public execution interface

| Method | Description |
|---|---|
| configuration() | Selected analyzer configuration |
| partialResult() | Recursively aggregated statistics |
| taskStatistics() | Immutable task-statistics snapshot |
| poolExecution() | Pool monitoring and execution information |
| securityResult() | Existing AnalysisResult object |
| estimatedStealCount() | Estimated completed work-stealing count |
| participatingWorkers() | Workers that completed leaf tasks |
| totalInvalidRecords() | Reader and analysis invalid records |
| recursiveExecutionMilliseconds() | Recursive processing and pool management duration |
| globalDetectionMilliseconds() | Existing global detection duration |
| totalExecutionMilliseconds() | Complete execution duration |
| poolTerminated() | Verified pool termination |

The execution wrapper contains a mutable AnalysisResult component. Consumers should not modify that result concurrently.

## 5. RecursiveAction interface

```java
int[] classifications =
    analyzer.classify(logs);
```

For detailed statistics:

```java
var result =
    analyzer.classifyWithStatistics(logs);
```

Classification values:

- 1 = successful authentication.
- -1 = failed authentication.
- 0 = invalid record.

Array positions preserve original input order.

Classification uses an independent ForkJoinPool execution.

## 6. Task statistics

The task-statistics snapshot exposes:

- Total tasks.
- Leaf tasks.
- Split tasks.
- Processed records.
- Maximum recursion depth.
- Minimum, maximum and average leaf sizes.
- Records processed by each worker.
- Leaf tasks completed by each worker.
- Participating worker count.

A completed binary decomposition tree must satisfy:

- Total tasks = leaf tasks + split tasks.
- Total tasks = 2 × leaf tasks − 1.
- Sum of worker record counts = input-list size.

## 7. Security equivalence

Use the existing `com.dsla.benchmark.ResultValidator`:

```java
var differences =
    new ResultValidator().compare(
        sequentialResult,
        forkJoinResult
    );
```

An empty differences list indicates equivalent results according to the existing complete security comparison contract.

Optimization must preserve invalid-record accounting, failure maps, suspicious entities and structured alert contents.

## 8. Optimization responsibilities

The optimization implementation should investigate:

- Parallelism selection.
- Static and adaptive task thresholds.
- Fine-grained versus coarse-grained decomposition.
- Task creation overhead.
- Worker workload distribution.
- Estimated work stealing.
- Contiguous versus alternative data access patterns.
- Pool lifecycle and monitoring overhead.
- JVM warm-up and repeated measured iterations.
- Full application performance and security equivalence.

## 9. Current limitations

The core implementation creates dedicated pools for individual operations. Final global detection reuses the existing sequential analyzer.

Consequently, recursive statistics processing is parallel, but complete threat detection is not fully parallelized.

The core demonstration records single-run measurements. Optimization benchmarks must use controlled repeated measurements.

## 10. Validation evidence

Actual execution measurements and verification results will be recorded in:

[Arqam Phase 5 Validation Results](phase-5-arqam-validation-results.md)

Implementation details and screenshots will be recorded in:

[Arqam Phase 5 Implementation](phase-5-arqam-implementation.md)