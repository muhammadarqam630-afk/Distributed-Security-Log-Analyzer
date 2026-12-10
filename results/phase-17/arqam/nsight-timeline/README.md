# Nsight Systems CUDA timeline

Both captures used the RTX 4050 Laptop GPU and Nsight Systems 2025.6.3. Build the CUDA engine at `c81cee0`. Create a native protocol input with header `DSLA_CUDA_V1 600000 1 1` and 600,000 lines of `1 2 0 0`. Run the following from the repository root with Nsight Systems on PATH.

~~~powershell
nsys profile --trace=cuda --output=two-streams native/cuda/build/dsla_cuda.exe input.txt 256 0 2
nsys profile --trace=cuda --output=one-stream native/cuda/build/dsla_cuda.exe input.txt 256 0 1
nsys stats --report cuda_gpu_trace --format csv --output=two-streams two-streams.nsys-rep
nsys stats --report cuda_gpu_trace --format csv --output=one-stream one-stream.nsys-rep
~~~

In the two-stream capture, the last upload on stream 13 overlapped the kernel running on stream 14 for 9,760 ns. The one-stream capture serializes the uploads and kernels. These are single traces. Compare the repeated [unprofiled trials](../stream-comparison/trials.csv) for latency measurements.
