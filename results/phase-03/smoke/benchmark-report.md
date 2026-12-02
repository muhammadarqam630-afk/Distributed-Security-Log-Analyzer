# Phase 3 — Performance Benchmark Report

Contributor: Mahnoor Fatima

## Execution Environment

- Java: 17.0.21.1
- OS: Windows 11 amd64
- Available logical processors: 8
- Maximum JVM heap (MiB): 2014
- Generated at: 2026-12-02T18:11:24.327050Z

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
| datasets/sample/auth_sample.csv | 112 | RUNNABLE | 1 | 1 | 1 | 3 | 1.5307 | 2.6188 | 0.5845 | 58.45% | PASS |
| datasets/sample/auth_sample.csv | 112 | RUNNABLE | 2 | 2 | 1 | 3 | 1.0099 | 2.2213 | 0.4546 | 22.73% | PASS |
| datasets/sample/auth_sample.csv | 112 | RUNNABLE | 4 | 4 | 1 | 3 | 1.0054 | 3.1090 | 0.3234 | 8.08% | PASS |
| datasets/sample/auth_sample.csv | 112 | RUNNABLE | 8 | 8 | 1 | 3 | 0.3468 | 4.2601 | 0.0814 | 1.02% | PASS |
| datasets/sample/auth_sample.csv | 112 | THREAD | 1 | 1 | 1 | 3 | 0.3234 | 1.1875 | 0.2723 | 27.23% | PASS |
| datasets/sample/auth_sample.csv | 112 | THREAD | 2 | 2 | 1 | 3 | 0.3669 | 1.2802 | 0.2866 | 14.33% | PASS |
| datasets/sample/auth_sample.csv | 112 | THREAD | 4 | 4 | 1 | 3 | 0.5274 | 2.0113 | 0.2622 | 6.56% | PASS |
| datasets/sample/auth_sample.csv | 112 | THREAD | 8 | 8 | 1 | 3 | 0.4051 | 2.5806 | 0.1570 | 1.96% | PASS |

## Observations

- Total configurations: 8
- Parallel faster: 0
- Parallel slower: 8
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
