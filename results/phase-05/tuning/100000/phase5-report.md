# Phase 5 Fork/Join Performance Report

Configurations: 20

All exported measurements passed security result equivalence validation.

## Selected Thresholds

| Dataset | Records | Parallelism | Threshold | Fork/Join median ms | Speedup |
|---|---:|---:|---:|---:|---:|
| datasets/generated/auth_100000.csv | 100000 | 1 | 16384 | 139.555500 | 0.540845 |
| datasets/generated/auth_100000.csv | 100000 | 2 | 64 | 123.327700 | 0.620279 |
| datasets/generated/auth_100000.csv | 100000 | 4 | 16384 | 102.000500 | 0.741815 |
| datasets/generated/auth_100000.csv | 100000 | 8 | 16384 | 92.283800 | 0.800852 |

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
