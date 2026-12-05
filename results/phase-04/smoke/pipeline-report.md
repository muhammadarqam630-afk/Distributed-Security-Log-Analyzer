# Phase 4 Producer-Consumer Benchmark

- Java: 17.0.21.1
- Logical processors: 8
- Timing: entire analysis method
- File reading excluded
- Result validation excluded from timing
- Every measured and warmup result validated

| Dataset | Consumers | Capacity | Sequential ms | Phase 3 ms | Pipeline ms | Speedup | Worker efficiency | Records/s |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| datasets/sample/auth_sample.csv | 1 | 1 | 1.5406 | 2.4517 | 7.4908 | 0.2057 | 10.28% | 14951.67 |
| datasets/sample/auth_sample.csv | 1 | 16 | 1.0468 | 3.0035 | 2.8685 | 0.3649 | 18.25% | 39044.80 |
| datasets/sample/auth_sample.csv | 2 | 1 | 0.7064 | 2.2756 | 5.3149 | 0.1329 | 4.43% | 21072.83 |
| datasets/sample/auth_sample.csv | 2 | 16 | 0.5569 | 2.3950 | 4.0765 | 0.1366 | 4.55% | 27474.55 |

## Validation

Completed configurations: 4

All exported configurations passed sequential result equivalence checks.

Speedup below one represents a slowdown.

Efficiency including one producer is calculated using consumers + 1 workers.
