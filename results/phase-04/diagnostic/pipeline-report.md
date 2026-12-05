# Phase 4 Producer-Consumer Benchmark

- Java: 17.0.21.1
- Logical processors: 8
- Timing: entire analysis method
- File reading excluded
- Result validation excluded from timing
- Every measured and warmup result validated

| Dataset | Consumers | Capacity | Sequential ms | Phase 3 ms | Pipeline ms | Speedup | Worker efficiency | Records/s |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| datasets/generated/auth_1000.csv | 1 | 16 | 2.9097 | 3.8887 | 6.8103 | 0.4272 | 21.36% | 146836.41 |
| datasets/generated/auth_1000.csv | 2 | 16 | 2.8455 | 6.1096 | 9.3922 | 0.3030 | 10.10% | 106471.89 |
| datasets/generated/auth_1000.csv | 4 | 16 | 2.7387 | 3.6737 | 8.8755 | 0.3086 | 6.17% | 112670.34 |
| datasets/generated/auth_1000.csv | 8 | 16 | 1.7692 | 5.5452 | 12.1864 | 0.1452 | 1.61% | 82058.69 |

## Validation

Completed configurations: 4

All exported configurations passed sequential result equivalence checks.

Speedup below one represents a slowdown.

Efficiency including one producer is calculated using consumers + 1 workers.
