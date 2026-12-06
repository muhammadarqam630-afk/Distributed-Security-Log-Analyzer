# Phase 5 Fork/Join Performance Report

Configurations: 20

All exported measurements passed security result equivalence validation.

## Selected Thresholds

| Dataset | Records | Parallelism | Threshold | Fork/Join median ms | Speedup |
|---|---:|---:|---:|---:|---:|
| datasets/generated/auth_1000.csv | 1000 | 1 | 1024 | 2.683700 | 0.321459 |
| datasets/generated/auth_1000.csv | 1000 | 2 | 16384 | 2.010300 | 0.342237 |
| datasets/generated/auth_1000.csv | 1000 | 4 | 16384 | 1.983400 | 0.349652 |
| datasets/generated/auth_1000.csv | 1000 | 8 | 4096 | 1.910500 | 0.462392 |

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
