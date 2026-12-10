# Phase 17 Advanced CUDA Optimization

The native CUDA analyzer preserves the existing request and result protocol. The Java analyzer still runs the global threat rules against the complete input. The GPU computes the same status and failure counters used by those rules.

For large inputs, two non-blocking streams alternate fixed-size record chunks. Each stream owns one pinned upload buffer and one device record buffer. The host waits for the previous upload on a stream before refilling its pinned buffer. Both streams update shared device counters through atomic operations. The download stream waits for the final analysis on the second stream before reading the counters into pinned output memory.

The kernel reduces status counters within warps before combining them across the block. Threads that update the same IP or user within a warp combine their failure counts into one atomic update. The native input parser normalizes validity during decoding, leaving a 12-byte layout shared by the host and device.

Automatic grid sizing uses kernel occupancy and device limits. Explicit grid sizes apply to every chunk. The native executable accepts an optional fourth argument of `1` or `2` streams for profiling. The Java adapter keeps the original three-argument invocation and default settings.

Per-stage CUDA event measurements are accumulated across chunks. Those measurements can overlap and should be reported alongside end-to-end latency.

## Reproduce validation

Use an x64 Visual Studio developer shell for the CUDA build and set `MPJ_HOME` to the MPJ Express installation for the seven-engine comparison. Run these commands from the repository root.

~~~powershell
mvn -f java/pom.xml test
powershell -NoProfile -File scripts/build-cuda.ps1
powershell -NoProfile -File scripts/phase7/build.ps1
python scripts/test-cuda-native.py --pipeline-boundaries --output native/cuda/build/phase17-native.csv
python scripts/quality/arqam/seven_engines.py --sizes 1000 10000 100000 --runs 3 --warmups 1
java -Xmx6g -cp java/target/classes com.dsla.cuda.CudaBenchmark native/cuda/build/dsla_cuda.exe native/cuda/build/block-tuning block-tuning
~~~

The [native and quick benchmark evidence](../results/phase-17/arqam/rtx4050-quick/) records measurements from the RTX 4050 Laptop GPU. The [seven-engine comparison](../results/phase-17/arqam/seven-engines/) matched the complete sequential security fingerprint at 1,000, 10,000 and 100,000 records using local MPI and distributed workers.

The final implementation passed [838 Maven tests, 42 native CPU-reference comparisons, 11 rejected-input checks, and the seven-engine comparison](../results/phase-17/arqam/final-validation/). [Nsight Systems](../results/phase-17/arqam/nsight-timeline/) captured 9.760 microseconds of overlap between one host-to-device copy and a kernel on the other stream. The [paired native trials](../results/phase-17/arqam/stream-comparison/) did not show a consistent end-to-end advantage across the three tested input sizes.

Nsight Compute returned `ERR_NVGPUCTRPERM`. Run the profiler command in the [validation record](../results/phase-17/arqam/rtx4050-quick/validation.md) from an account with access to the GPU performance counters.

## Block-size tuning

The [one-million-record experiment](../results/phase-17/arqam/block-tuning/) tested six block sizes with automatic grid selection and five measured trials per size. The fastest GPU end-to-end median was 1,309.000 ms at 1,024 threads per block. The median at 256 threads was 1,311.688 ms. The small difference on this workload did not justify changing the default. CPU end-to-end medians remained lower in all six settings.
