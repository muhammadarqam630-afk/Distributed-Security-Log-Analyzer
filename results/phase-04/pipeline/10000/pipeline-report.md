# Phase 4 Producer-Consumer Benchmark

- Java: 17.0.21.1
- Logical processors: 8
- Timing: entire analysis method
- File reading excluded
- Result validation excluded from timing
- Every measured and warmup result validated

| Dataset | Consumers | Capacity | Sequential ms | Phase 3 ms | Pipeline ms | Speedup | Worker efficiency | Records/s |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| datasets/generated/auth_10000.csv | 1 | 16 | 12.2487 | 16.6174 | 25.8427 | 0.4740 | 23.70% | 386956.47 |
| datasets/generated/auth_10000.csv | 1 | 128 | 15.6017 | 24.9670 | 27.1484 | 0.5747 | 28.73% | 368345.83 |
| datasets/generated/auth_10000.csv | 1 | 1024 | 7.8446 | 9.8038 | 11.8316 | 0.6630 | 33.15% | 845194.23 |
| datasets/generated/auth_10000.csv | 1 | 8192 | 8.1471 | 10.3455 | 12.1635 | 0.6698 | 33.49% | 822131.79 |
| datasets/generated/auth_10000.csv | 2 | 16 | 7.0545 | 8.2014 | 28.6863 | 0.2459 | 8.20% | 348598.46 |
| datasets/generated/auth_10000.csv | 2 | 128 | 7.1709 | 8.6291 | 12.1451 | 0.5904 | 19.68% | 823377.33 |
| datasets/generated/auth_10000.csv | 2 | 1024 | 7.0706 | 8.8586 | 10.5831 | 0.6681 | 22.27% | 944902.72 |
| datasets/generated/auth_10000.csv | 2 | 8192 | 7.7476 | 8.9495 | 12.5335 | 0.6182 | 20.61% | 797861.73 |
| datasets/generated/auth_10000.csv | 4 | 16 | 6.8461 | 8.2447 | 37.5321 | 0.1824 | 3.65% | 266438.60 |
| datasets/generated/auth_10000.csv | 4 | 128 | 7.0555 | 8.6375 | 15.1907 | 0.4645 | 9.29% | 658297.51 |
| datasets/generated/auth_10000.csv | 4 | 1024 | 7.3105 | 8.9456 | 11.2142 | 0.6519 | 13.04% | 891726.56 |
| datasets/generated/auth_10000.csv | 4 | 8192 | 7.5086 | 8.6884 | 10.7536 | 0.6982 | 13.96% | 929921.14 |
| datasets/generated/auth_10000.csv | 8 | 16 | 8.2302 | 9.8070 | 68.7539 | 0.1197 | 1.33% | 145446.29 |
| datasets/generated/auth_10000.csv | 8 | 128 | 6.9726 | 8.5172 | 16.5289 | 0.4218 | 4.69% | 605000.94 |
| datasets/generated/auth_10000.csv | 8 | 1024 | 7.6357 | 9.0674 | 11.9194 | 0.6406 | 7.12% | 838968.40 |
| datasets/generated/auth_10000.csv | 8 | 8192 | 7.1535 | 8.4950 | 11.3445 | 0.6306 | 7.01% | 881484.42 |

## Validation

Completed configurations: 16

All exported configurations passed sequential result equivalence checks.

Speedup below one represents a slowdown.

Efficiency including one producer is calculated using consumers + 1 workers.
