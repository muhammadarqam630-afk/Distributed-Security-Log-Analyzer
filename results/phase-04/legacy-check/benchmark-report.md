# Phase 3 — Performance Benchmark Report

Contributor: Mahnoor Fatima

## Execution Environment

- Java: 17.0.21.1
- OS: Windows 11 amd64
- Available logical processors: 8
- Maximum JVM heap (MiB): 2014
- Generated at: 2026-12-05T16:51:42.630870Z

## Benchmark Methodology

- Analysis method timing using System.nanoTime().
- Input loading and reporting are excluded.
- Thread creation, joining and merging are included.
- Warm-up executions are excluded.
- Median execution times determine performance metrics.
- Every measured result is checked against a sequential reference.

## Performance Results

| Dataset | Records | Mode | Requested | Actual | Warmups | Runs | Sequential ms | Parallel ms | Speedup | Efficiency | Match |
|---|---:|---|---:|---:|---:|---:|---:|---:|---:|---:|---|
| datasets/sample/auth_sample.csv | 112 | RUNNABLE | 2 | 2 | 0 | 1 | 2.9896 | 14.8945 | 0.2007 | 10.04% | PASS |
| datasets/sample/auth_sample.csv | 112 | RUNNABLE | 4 | 4 | 0 | 1 | 2.9482 | 6.6772 | 0.4415 | 11.04% | PASS |

## Observations

- Total configurations: 2
- Parallel faster: 0
- Parallel slower: 2
- Equal measured performance: 0
- Speedup below one indicates a slowdown.
- Efficiency uses actual worker count.
- Efficiency is not measured CPU utilization.
- Small differences may reflect timing variability.
- The current analyzer retains a sequential detection stage.
- Performance depends on hardware, JVM and workload.

## Measurement Files

- [Summary CSV](benchmark-summary.csv)
- [Raw measurements CSV](benchmark-raw.csv)
