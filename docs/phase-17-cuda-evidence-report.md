# Phase 17 CUDA evidence report

Run from the repository root with Python 3.

```powershell
python scripts/cuda-evidence-report.py results/phase-17/arqam cuda-evidence.html --gpu-summary results/phase-20/arqam/profile-rtx4050/gpu-summary.csv --stream-csv cuda-stream-medians.csv
python -m unittest discover -s scripts -p test_cuda_evidence_report.py
```

Open the generated HTML in a browser. It summarizes Arqam's published
RTX 4050 Laptop GPU execution, including matched stream trials, transfers
in both directions, kernel times, six thread-block settings with automatic
grid selection, CPU/GPU timings, throughput and security equivalence.
The script checks that each stream trial has a pair and that matched
CPU/GPU comparisons share a dataset, timing scope, host and security
fingerprint. See the [source measurements and reproduction instructions](phase-17-cuda-optimization.md).

The report includes source file fingerprints, native record accounting,
actual grids observed during automatic tuning, and separate upload,
kernel, download and block throughput charts. The
[machine-readable stream medians](../results/phase-17/mahnoor/stream-medians.csv)
can be used to compare the same five paired trials per input size.

At one million records the median reported kernel event time was
0.2220 ms with one stream and 0.1889 ms with two. The stage timing
is accumulated across chunks. Inspect native process medians and the
published Nsight trace when discussing end-to-end performance and overlap.
The two-stream capture recorded 9.760 microseconds of copy and kernel overlap.
The report calculates this interval from the event trace. It also
identifies pinned host memory in both transfer directions. Native process
medians at one million records were 713.050 ms with one stream and
719.566 ms with two. That measurement includes host work and does not
follow directly from CUDA event times.

The optional Phase 20 profiling input supplies separate device-wide
utilization and memory snapshots. The peak sampled memory was 1,470 MiB
at one million records. Controlled pinned versus pageable transfers and
an isolated grid-size performance sweep require additional measurements
on an NVIDIA host.
Run Arqam's CUDA build and profiler commands on that host with GPU
counter access, and record memory type and explicit grid as separate
controlled variables.
