# Phase 8 — Native CUDA security statistics (Muhammad Arqam)

## Architecture
The Java-facing protocol describes dense integer records, never raw CSV text. The native executable validates the version, size and identifier ranges. It allocates input and output buffers on GPU device 0, transfers records, launches a grid-stride kernel, and reads the counters back. It returns nonzero on errors rather than silently using a CPU implementation.

```mermaid
flowchart LR
 A[Encoded host records] --> B[cudaMalloc and cudaMemcpy]
 B --> C[Grid stride kernel]
 C --> D[Shared-memory block reduction]
 C --> E[Atomic IP and account histograms]
 D --> F[Global counters]
 E --> G[Device to host]
 F --> G
 G --> H[Versioned output]
```

## CUDA concepts
- Host and device memory: `std::vector<Record>` resides on the CPU; `Device<Record>` owns GPU global memory.
- Each row is 16 bytes, with a validity flag, status code and two dense identifiers. A thread visits its global index and then increments by `blockDim.x * gridDim.x`. E.g. 128 threads handle 257 rows by visiting indices 0–127, 128–255, and the final row 256.
- Shared memory: three per-block arrays hold thread-local counts. With 256 threads this uses 3,072 bytes; each reduction step combines pairs and calls `__syncthreads()`. All threads participate, even those with no input rows.
- `atomicAdd` prevents lost updates when multiple failed logins share a dense IP/account identifier, and when blocks merge totals. It may serialize hotspots.
- Block size is a power of two in 32–1024; grid size is 1–65535 or 0 for automatic selection, subject to hardware limits. Empty inputs launch no kernel. `cudaSetDevice(0)` and runtime property checks are explicit.
- RAII device/event objects clean up resources on exceptions. CUDA runtime calls and kernel launch/asynchronous completion are checked. Counts are bounded by 2,000,000 input records; no integer counter overflow within that limit.
- CUDA event intervals cover initialization, H2D copy, kernel, and D2H copy separately. They are device-timeline measurements with synchronous pageable transfers, not isolated PCIe bandwidth measurements. Native wall-clock timing includes input parsing, initialization, allocation, transfers, kernel and cleanup, but excludes process startup/output writing. Java adapter end-to-end timing includes all these plus host preprocessing, process launch, output parsing and global detection.

## Build and validation
From x64 Native Tools Command Prompt (VS 2026), enter the repo and run:

```bat
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/build-cuda.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts/validate-cuda-native.ps1
```

Python independently calculates expected totals and dense histograms for 35 workloads and checks six malformed-input/configuration rejections. Results are saved under `results/phase-08/arqam/<run-id>/`. Actual GPU tests are pending until this script passes on the target machine. No performance claim is made here.

## Evidence
Capture one screenshot of the already executed smoke test and one of the native validation summary; save under `docs/screenshots/phase-08/arqam/01-cuda-smoke-test.png` and `02-cuda-native-validation.png`. Add the actual run folder link once generated. Do not publish unverified timings.
