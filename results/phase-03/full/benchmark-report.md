# Phase 3 — Performance Benchmark Report

Contributor: Mahnoor Fatima

## Execution Environment

- Java: 17.0.21.1
- OS: Windows 11 amd64
- Available logical processors: 8
- Maximum JVM heap (MiB): 2048
- Generated at: 2026-12-02T18:17:30.460609900Z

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
| datasets/generated/auth_1000.csv | 1000 | RUNNABLE | 1 | 1 | 2 | 5 | 3.3628 | 4.1477 | 0.8108 | 81.08% | PASS |
| datasets/generated/auth_1000.csv | 1000 | RUNNABLE | 2 | 2 | 2 | 5 | 2.3993 | 3.6966 | 0.6491 | 32.45% | PASS |
| datasets/generated/auth_1000.csv | 1000 | RUNNABLE | 4 | 4 | 2 | 5 | 3.1462 | 5.1757 | 0.6079 | 15.20% | PASS |
| datasets/generated/auth_1000.csv | 1000 | RUNNABLE | 8 | 8 | 2 | 5 | 1.4990 | 4.6673 | 0.3212 | 4.01% | PASS |
| datasets/generated/auth_1000.csv | 1000 | THREAD | 1 | 1 | 2 | 5 | 2.2202 | 3.8861 | 0.5713 | 57.13% | PASS |
| datasets/generated/auth_1000.csv | 1000 | THREAD | 2 | 2 | 2 | 5 | 1.8757 | 2.9627 | 0.6331 | 31.66% | PASS |
| datasets/generated/auth_1000.csv | 1000 | THREAD | 4 | 4 | 2 | 5 | 1.2861 | 3.3483 | 0.3841 | 9.60% | PASS |
| datasets/generated/auth_1000.csv | 1000 | THREAD | 8 | 8 | 2 | 5 | 1.8124 | 3.2396 | 0.5595 | 6.99% | PASS |
| datasets/generated/auth_10000.csv | 10000 | RUNNABLE | 1 | 1 | 2 | 5 | 10.8210 | 13.7075 | 0.7894 | 78.94% | PASS |
| datasets/generated/auth_10000.csv | 10000 | RUNNABLE | 2 | 2 | 2 | 5 | 11.8388 | 17.6932 | 0.6691 | 33.46% | PASS |
| datasets/generated/auth_10000.csv | 10000 | RUNNABLE | 4 | 4 | 2 | 5 | 8.3856 | 9.9577 | 0.8421 | 21.05% | PASS |
| datasets/generated/auth_10000.csv | 10000 | RUNNABLE | 8 | 8 | 2 | 5 | 6.7230 | 8.1076 | 0.8292 | 10.37% | PASS |
| datasets/generated/auth_10000.csv | 10000 | THREAD | 1 | 1 | 2 | 5 | 6.9130 | 8.4454 | 0.8186 | 81.86% | PASS |
| datasets/generated/auth_10000.csv | 10000 | THREAD | 2 | 2 | 2 | 5 | 6.8616 | 8.4964 | 0.8076 | 40.38% | PASS |
| datasets/generated/auth_10000.csv | 10000 | THREAD | 4 | 4 | 2 | 5 | 6.7287 | 8.0366 | 0.8373 | 20.93% | PASS |
| datasets/generated/auth_10000.csv | 10000 | THREAD | 8 | 8 | 2 | 5 | 6.6981 | 8.1807 | 0.8188 | 10.23% | PASS |
| datasets/generated/auth_100000.csv | 100000 | RUNNABLE | 1 | 1 | 2 | 5 | 73.0818 | 83.5110 | 0.8751 | 87.51% | PASS |
| datasets/generated/auth_100000.csv | 100000 | RUNNABLE | 2 | 2 | 2 | 5 | 73.2307 | 80.6592 | 0.9079 | 45.40% | PASS |
| datasets/generated/auth_100000.csv | 100000 | RUNNABLE | 4 | 4 | 2 | 5 | 73.0937 | 78.7360 | 0.9283 | 23.21% | PASS |
| datasets/generated/auth_100000.csv | 100000 | RUNNABLE | 8 | 8 | 2 | 5 | 72.8925 | 79.0947 | 0.9216 | 11.52% | PASS |
| datasets/generated/auth_100000.csv | 100000 | THREAD | 1 | 1 | 2 | 5 | 73.0303 | 82.8473 | 0.8815 | 88.15% | PASS |
| datasets/generated/auth_100000.csv | 100000 | THREAD | 2 | 2 | 2 | 5 | 87.8883 | 96.1086 | 0.9145 | 45.72% | PASS |
| datasets/generated/auth_100000.csv | 100000 | THREAD | 4 | 4 | 2 | 5 | 74.2006 | 78.6333 | 0.9436 | 23.59% | PASS |
| datasets/generated/auth_100000.csv | 100000 | THREAD | 8 | 8 | 2 | 5 | 72.6749 | 78.0245 | 0.9314 | 11.64% | PASS |
| datasets/generated/auth_1000000.csv | 1000000 | RUNNABLE | 1 | 1 | 2 | 5 | 819.8858 | 928.1690 | 0.8833 | 88.33% | PASS |
| datasets/generated/auth_1000000.csv | 1000000 | RUNNABLE | 2 | 2 | 2 | 5 | 800.3175 | 889.6748 | 0.8996 | 44.98% | PASS |
| datasets/generated/auth_1000000.csv | 1000000 | RUNNABLE | 4 | 4 | 2 | 5 | 800.6243 | 870.7940 | 0.9194 | 22.99% | PASS |
| datasets/generated/auth_1000000.csv | 1000000 | RUNNABLE | 8 | 8 | 2 | 5 | 796.1737 | 857.2265 | 0.9288 | 11.61% | PASS |
| datasets/generated/auth_1000000.csv | 1000000 | THREAD | 1 | 1 | 2 | 5 | 797.9283 | 912.3218 | 0.8746 | 87.46% | PASS |
| datasets/generated/auth_1000000.csv | 1000000 | THREAD | 2 | 2 | 2 | 5 | 827.5015 | 911.1168 | 0.9082 | 45.41% | PASS |
| datasets/generated/auth_1000000.csv | 1000000 | THREAD | 4 | 4 | 2 | 5 | 844.0187 | 890.6749 | 0.9476 | 23.69% | PASS |
| datasets/generated/auth_1000000.csv | 1000000 | THREAD | 8 | 8 | 2 | 5 | 898.8197 | 1006.9996 | 0.8926 | 11.16% | PASS |

## Observations

- Total configurations: 32
- Parallel faster: 0
- Parallel slower: 32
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
