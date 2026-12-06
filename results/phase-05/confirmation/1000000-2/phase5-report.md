# Phase 5 Fork/Join Performance Report

Configurations: 3

All exported measurements passed security result equivalence validation.

## Selected Thresholds

| Dataset | Records | Parallelism | Threshold | Fork/Join median ms | Speedup |
|---|---:|---:|---:|---:|---:|
| datasets/generated/auth_confirm_1000000.csv | 1000000 | 2 | 8192 | 1190.473400 | 0.691431 |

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
