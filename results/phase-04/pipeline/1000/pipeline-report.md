# Phase 4 Producer-Consumer Benchmark

- Java: 17.0.21.1
- Logical processors: 8
- Timing: entire analysis method
- File reading excluded
- Result validation excluded from timing
- Every measured and warmup result validated

| Dataset | Consumers | Capacity | Sequential ms | Phase 3 ms | Pipeline ms | Speedup | Worker efficiency | Records/s |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| datasets/generated/auth_1000.csv | 1 | 16 | 2.3064 | 3.5110 | 5.0253 | 0.4590 | 22.95% | 198993.09 |
| datasets/generated/auth_1000.csv | 1 | 128 | 1.4953 | 3.6768 | 3.8317 | 0.3902 | 19.51% | 260980.77 |
| datasets/generated/auth_1000.csv | 1 | 1024 | 1.5337 | 3.4106 | 4.8323 | 0.3174 | 15.87% | 206940.79 |
| datasets/generated/auth_1000.csv | 1 | 8192 | 1.3370 | 2.4787 | 3.8774 | 0.3448 | 17.24% | 257904.78 |
| datasets/generated/auth_1000.csv | 2 | 16 | 1.8642 | 3.2325 | 7.5402 | 0.2472 | 8.24% | 132622.48 |
| datasets/generated/auth_1000.csv | 2 | 128 | 1.7732 | 3.0019 | 4.9529 | 0.3580 | 11.93% | 201901.92 |
| datasets/generated/auth_1000.csv | 2 | 1024 | 1.6079 | 2.9485 | 3.8376 | 0.4190 | 13.97% | 260579.53 |
| datasets/generated/auth_1000.csv | 2 | 8192 | 1.1610 | 2.7484 | 3.3200 | 0.3497 | 11.66% | 301204.82 |
| datasets/generated/auth_1000.csv | 4 | 16 | 1.5661 | 3.5235 | 9.5650 | 0.1637 | 3.27% | 104547.83 |
| datasets/generated/auth_1000.csv | 4 | 128 | 1.7475 | 3.0615 | 4.5233 | 0.3863 | 7.73% | 221077.53 |
| datasets/generated/auth_1000.csv | 4 | 1024 | 1.4519 | 2.7667 | 3.5393 | 0.4102 | 8.20% | 282541.75 |
| datasets/generated/auth_1000.csv | 4 | 8192 | 1.2851 | 2.7585 | 3.2409 | 0.3965 | 7.93% | 308556.27 |
| datasets/generated/auth_1000.csv | 8 | 16 | 1.1876 | 3.0466 | 12.4662 | 0.0953 | 1.06% | 80216.91 |
| datasets/generated/auth_1000.csv | 8 | 128 | 0.7528 | 2.5932 | 3.8107 | 0.1975 | 2.19% | 262418.98 |
| datasets/generated/auth_1000.csv | 8 | 1024 | 0.7855 | 2.1684 | 3.4327 | 0.2288 | 2.54% | 291315.87 |
| datasets/generated/auth_1000.csv | 8 | 8192 | 0.7829 | 2.4696 | 2.8223 | 0.2774 | 3.08% | 354320.94 |

## Validation

Completed configurations: 16

All exported configurations passed sequential result equivalence checks.

Speedup below one represents a slowdown.

Efficiency including one producer is calculated using consumers + 1 workers.
