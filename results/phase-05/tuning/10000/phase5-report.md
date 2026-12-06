# Phase 5 Fork/Join Performance Report

Configurations: 20

All exported measurements passed security result equivalence validation.

## Selected Thresholds

| Dataset | Records | Parallelism | Threshold | Fork/Join median ms | Speedup |
|---|---:|---:|---:|---:|---:|
| datasets/generated/auth_10000.csv | 10000 | 1 | 16384 | 14.118200 | 0.512856 |
| datasets/generated/auth_10000.csv | 10000 | 2 | 4096 | 11.310600 | 0.623380 |
| datasets/generated/auth_10000.csv | 10000 | 4 | 1024 | 10.718500 | 0.652871 |
| datasets/generated/auth_10000.csv | 10000 | 8 | 4096 | 10.394300 | 0.673504 |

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
