# Phase 5 Fork/Join Performance Report

Configurations: 4

All exported measurements passed security result equivalence validation.

## Selected Thresholds

| Dataset | Records | Parallelism | Threshold | Fork/Join median ms | Speedup |
|---|---:|---:|---:|---:|---:|
| datasets/sample/auth_sample.csv | 112 | 1 | 128 | 2.746900 | 0.253340 |
| datasets/sample/auth_sample.csv | 112 | 2 | 128 | 1.832150 | 0.178834 |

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
