# Phase 5 Fork/Join Performance Report

Configurations: 20

All exported measurements passed security result equivalence validation.

## Selected Thresholds

| Dataset | Records | Parallelism | Threshold | Fork/Join median ms | Speedup |
|---|---:|---:|---:|---:|---:|
| datasets/generated/auth_1000000.csv | 1000000 | 1 | 16384 | 1462.899100 | 0.565253 |
| datasets/generated/auth_1000000.csv | 1000000 | 2 | 256 | 1267.381000 | 0.641476 |
| datasets/generated/auth_1000000.csv | 1000000 | 4 | 16384 | 1118.231000 | 0.743292 |
| datasets/generated/auth_1000000.csv | 1000000 | 8 | 1024 | 1025.205300 | 0.778714 |

## Methodology and Limitations

- Identical preloaded input for all modes.
- External elapsed-time measurement.
- Analyzer startup and finalization included.
- Validation and report generation excluded.
- Median-based speedup and efficiency.
- Amdahl fractions of 10%, 20% and 30% are theoretical scenarios.
- Karp-Flatt is undefined for one worker.
- NA indicates unavailable or undefined data.
- Granularity predictions assume binary splitting.
- Steal counts are scheduler-dependent estimates.
- Selected thresholds are best observed candidates.
