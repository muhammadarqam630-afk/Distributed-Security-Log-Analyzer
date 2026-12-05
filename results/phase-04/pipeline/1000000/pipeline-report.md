# Phase 4 Producer-Consumer Benchmark

- Java: 17.0.21.1
- Logical processors: 8
- Timing: entire analysis method
- File reading excluded
- Result validation excluded from timing
- Every measured and warmup result validated

| Dataset | Consumers | Capacity | Sequential ms | Phase 3 ms | Pipeline ms | Speedup | Worker efficiency | Records/s |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| datasets/generated/auth_1000000.csv | 1 | 16 | 871.1584 | 983.0749 | 2529.5386 | 0.3444 | 17.22% | 395329.01 |
| datasets/generated/auth_1000000.csv | 1 | 128 | 821.1870 | 976.0362 | 1175.8931 | 0.6984 | 34.92% | 850417.44 |
| datasets/generated/auth_1000000.csv | 1 | 1024 | 799.2750 | 942.8572 | 1156.5609 | 0.6911 | 34.55% | 864632.38 |
| datasets/generated/auth_1000000.csv | 1 | 8192 | 830.6075 | 972.1549 | 1159.7248 | 0.7162 | 35.81% | 862273.53 |
| datasets/generated/auth_1000000.csv | 2 | 16 | 853.9137 | 907.2443 | 3273.9599 | 0.2608 | 8.69% | 305440.52 |
| datasets/generated/auth_1000000.csv | 2 | 128 | 810.8296 | 906.0338 | 1202.2315 | 0.6744 | 22.48% | 831786.56 |
| datasets/generated/auth_1000000.csv | 2 | 1024 | 822.8356 | 895.3756 | 1126.4621 | 0.7305 | 24.35% | 887735.15 |
| datasets/generated/auth_1000000.csv | 2 | 8192 | 821.1929 | 892.7231 | 1104.1947 | 0.7437 | 24.79% | 905637.38 |
| datasets/generated/auth_1000000.csv | 4 | 16 | 826.7194 | 888.5109 | 3855.0710 | 0.2144 | 4.29% | 259398.59 |
| datasets/generated/auth_1000000.csv | 4 | 128 | 792.7306 | 879.9499 | 1291.2957 | 0.6139 | 12.28% | 774415.96 |
| datasets/generated/auth_1000000.csv | 4 | 1024 | 798.8238 | 890.5669 | 1164.0568 | 0.6862 | 13.72% | 859064.61 |
| datasets/generated/auth_1000000.csv | 4 | 8192 | 817.1850 | 886.6179 | 1141.8274 | 0.7157 | 14.31% | 875789.11 |
| datasets/generated/auth_1000000.csv | 8 | 16 | 816.6312 | 866.2480 | 5858.1420 | 0.1394 | 1.55% | 170702.59 |
| datasets/generated/auth_1000000.csv | 8 | 128 | 819.5972 | 866.4589 | 1584.8890 | 0.5171 | 5.75% | 630959.01 |
| datasets/generated/auth_1000000.csv | 8 | 1024 | 804.5421 | 862.7232 | 1270.5714 | 0.6332 | 7.04% | 787047.47 |
| datasets/generated/auth_1000000.csv | 8 | 8192 | 818.1720 | 851.9176 | 1252.0392 | 0.6535 | 7.26% | 798697.04 |

## Validation

Completed configurations: 16

All exported configurations passed sequential result equivalence checks.

Speedup below one represents a slowdown.

Efficiency including one producer is calculated using consumers + 1 workers.
