# Mahnoor — post-implementation quality enhancement

Baseline: merged Phase 12 revision d3b721f. No GPU, CUDA compiler or Visual Studio is required.

## Evidence quality changes

- Audit the exact CudaBenchmark raw and median headers rather than relying on approximate field-name matching. Recompute CPU/GPU medians, speedup, throughput, median H2D+D2H and median transfer fraction; verify run coverage, launch grid and original equivalence markers. These are audits of Arqam's recorded data, not new CUDA runs.
- Canonicalize numeric configuration identifiers; require matching record count in the sequential baseline; reject unknown unit types and inconsistent MPI rank telemetry.
- Tighten CSV parsing for MPI adapter evidence and explicitly check rank ownership before global aggregation.
- Clean-input benchmark validation rejects invalid timestamps rather than silently treating them as clean.

## Validation

`mvn -f java/pom.xml clean test`

`python -m unittest discover -s scripts/mahnoor -p test_evidence.py`

`python -m unittest discover -s scripts/mahnoor -p test_quality_evidence.py`

`python scripts/quality/mahnoor/audit_archive.py`

The last command audits existing files only; it independently recomputes MPI security fingerprints when the exact SHA-256 input can be recovered, including reproducible seed-42 reconstruction. Review `results/quality/mahnoor/audit-*/audit.md`, `cuda-median-audit.csv` and `mpi-audit.csv` before committing a genuine audit report. Missing evidence and differences must remain visible. An audit of source markers and numerical aggregates is not independent proof of hardware execution or complete global security equivalence. The matched seven-engine workflow belongs on Arqam's GPU machine; genuine two-host MPI, omitted Phase 6 manual faults and the 1,000-commit threshold remain separately tracked.

After Arqam publishes a completed `matched-*` run, independently recompute its security references and compare normalized raw sources using:

`python scripts/quality/mahnoor/audit_matched.py results/phase-10/arqam/matched-ACTUAL-ID results/quality/mahnoor/matched-audit-ACTUAL-ID`

Replace ACTUAL-ID with the real completed directory name. This audit requires only compiled Java classes and existing evidence; it does not execute the GPU.
