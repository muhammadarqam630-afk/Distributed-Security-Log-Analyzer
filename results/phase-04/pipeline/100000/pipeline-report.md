# Phase 4 Producer-Consumer Benchmark

- Java: 17.0.21.1
- Logical processors: 8
- Timing: entire analysis method
- File reading excluded
- Result validation excluded from timing
- Every measured and warmup result validated

| Dataset | Consumers | Capacity | Sequential ms | Phase 3 ms | Pipeline ms | Speedup | Worker efficiency | Records/s |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| datasets/generated/auth_100000.csv | 1 | 16 | 78.3591 | 93.1913 | 217.3761 | 0.3605 | 18.02% | 460032.17 |
| datasets/generated/auth_100000.csv | 1 | 128 | 76.1805 | 83.1887 | 102.9497 | 0.7400 | 37.00% | 971348.14 |
| datasets/generated/auth_100000.csv | 1 | 1024 | 77.2114 | 87.9435 | 108.5407 | 0.7114 | 35.57% | 921313.39 |
| datasets/generated/auth_100000.csv | 1 | 8192 | 74.0931 | 83.3531 | 101.3013 | 0.7314 | 36.57% | 987154.16 |
| datasets/generated/auth_100000.csv | 2 | 16 | 74.6532 | 80.3511 | 280.7313 | 0.2659 | 8.86% | 356212.51 |
| datasets/generated/auth_100000.csv | 2 | 128 | 75.5371 | 84.6587 | 109.9960 | 0.6867 | 22.89% | 909123.97 |
| datasets/generated/auth_100000.csv | 2 | 1024 | 72.9358 | 81.9894 | 95.5433 | 0.7634 | 25.45% | 1046645.87 |
| datasets/generated/auth_100000.csv | 2 | 8192 | 73.8349 | 80.0586 | 98.6665 | 0.7483 | 24.94% | 1013515.23 |
| datasets/generated/auth_100000.csv | 4 | 16 | 73.7210 | 80.2699 | 368.7628 | 0.1999 | 4.00% | 271177.03 |
| datasets/generated/auth_100000.csv | 4 | 128 | 74.6849 | 80.5454 | 119.7440 | 0.6237 | 12.47% | 835114.91 |
| datasets/generated/auth_100000.csv | 4 | 1024 | 73.1502 | 78.8843 | 99.7497 | 0.7333 | 14.67% | 1002509.28 |
| datasets/generated/auth_100000.csv | 4 | 8192 | 73.1022 | 79.1822 | 101.3105 | 0.7216 | 14.43% | 987064.52 |
| datasets/generated/auth_100000.csv | 8 | 16 | 74.2653 | 79.0405 | 561.7768 | 0.1322 | 1.47% | 178006.64 |
| datasets/generated/auth_100000.csv | 8 | 128 | 72.8638 | 80.5609 | 144.2787 | 0.5050 | 5.61% | 693103.00 |
| datasets/generated/auth_100000.csv | 8 | 1024 | 72.9774 | 78.4644 | 112.9080 | 0.6463 | 7.18% | 885676.83 |
| datasets/generated/auth_100000.csv | 8 | 8192 | 73.5106 | 79.1694 | 112.4593 | 0.6537 | 7.26% | 889210.59 |

## Validation

Completed configurations: 16

All exported configurations passed sequential result equivalence checks.

Speedup below one represents a slowdown.

Efficiency including one producer is calculated using consumers + 1 workers.
