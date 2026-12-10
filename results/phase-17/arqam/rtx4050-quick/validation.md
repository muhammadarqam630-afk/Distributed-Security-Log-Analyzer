# Phase 17 CUDA validation

- Source commit: f522d103ac1062e2c1c8fa16ddaaca3ad7c3c03c
- Executable SHA-256: 48988F8124680525E27FBDC1FB0FBAAEC7CBDC89F658A3DAA4B563DDFFB136AA
- GPU and driver: NVIDIA GeForce RTX 4050 Laptop GPU, 610.91
- Maven suite: 836 passed, 0 failures, 0 errors, 0 skipped.
- Native CPU reference: 40 successful comparisons and 6 rejected inputs.

The quick benchmark used 18 configurations and 90 measured CPU/GPU pairs. Every warm-up and measured result matched the sequential reference. Each GPU invocation started a native process. CPU end-to-end medians were lower in every tested configuration.

Nsight Compute connected to the process but returned ERR_NVGPUCTRPERM. Device-event timings are included in the CSV files. Hardware counter measurements require GPU performance-counter access.

Benchmark command: `java -Xmx6g -cp java/target/classes com.dsla.cuda.CudaBenchmark native/cuda/build/dsla_cuda.exe native/cuda/build/phase17-quick quick`

Profiler command from the repository root after enabling performance-counter access: `ncu --target-processes all --set basic --csv native/cuda/build/dsla_cuda.exe PATH_TO_DSLA_CUDA_V1_INPUT 256 0`
