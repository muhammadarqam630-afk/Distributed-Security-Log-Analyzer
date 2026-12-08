# Phase 8 — GPU-independent CUDA evidence support

Owner: Mahnoor Fatima. Arqam owns CUDA C++/GPU execution and Java CUDA implementation. Mahnoor's Intel UHD 620 is not a CUDA GPU; no native CUDA is launched by this package.

`evidence.py` scans the merged Arqam result roots under phases 08, 09 and 10. It records original source paths, row counts, column names and SHA-256 hashes. Original `median.csv` numerical timing/transfer metrics retain their source names and units. When the raw and median headers establish a unique metric correspondence and common configuration keys, the audit recomputes medians; a mismatch is an investigation item, not proof of a failed GPU run. No field is converted or assigned a meaning merely because a column appears numeric.

## Optional strict exchange schema

For a CUDA row to enter the same normalized table as the other engines, use `raw.csv` with the fields in `scripts/mahnoor/evidence.py` (`FIELDS`). Each row identifies:

- engine `CUDA`, measured run (1..runs), record count and exact dataset SHA-256;
- threshold, actual GPU host/environment, timing scope (`parsed_to_global`, `end_to_end`, `kernel_only`, `native_pipeline`), warm-ups, repetitions, nominal units and unit type;
- elapsed nanoseconds (positive), optional non-compute residual nanoseconds and payload bytes (blank if not measured);
- SHA-256 of the complete existing Java `MpiSecurity.digest(AnalysisResult)` and actual complete `ResultValidator` match status.

Keep the original CUDA kernel, H2D, D2H, allocation and process-start timings in original source reports; do not label kernel-only times as end-to-end. On Mahnoor's PC, the importer recomputes the sequential reference using the exact dataset and checks the digest. An old benchmark CSV without the full identity/measurement contract remains in the source inventory and source-metric plots; it does not receive invented fingerprints or speedup. The same applies if the exact input is unavailable. A separate actual GPU export may be required on Arqam's PC to obtain fields not recorded by his original benchmark. This package does not modify Arqam's adapter or GPU benchmark.
