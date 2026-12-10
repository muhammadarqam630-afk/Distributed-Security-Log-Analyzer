# Phase 20 Advanced Performance Benchmarking

The profiling harness runs sequential, multithreaded, producer-consumer, Fork/Join, and optional CUDA analysis in separate JVMs. Each measured trial checks its complete security result against sequential analysis. The timing boundary runs from parsed records through global analysis. Dataset generation, CSV reading, result comparison, and export are outside that boundary. CUDA timing includes its native process startup and transfer overhead.

## Run and compare

~~~powershell
mvn -f java/pom.xml test
python scripts/profiling/run.py java/target/profile-baseline --environment rtx4050-windows-jdk17 --sizes 100000 1000000 --cuda native/cuda/build/dsla_cuda.exe
python scripts/profiling/report.py java/target/profile-baseline java/target/summary-baseline
python scripts/profiling/report.py java/target/profile-candidate java/target/summary-candidate
python scripts/profiling/guard.py java/target/summary-baseline/jvm-summary.csv java/target/summary-candidate/jvm-summary.csv --wall-percent 20 --heap-percent 25
~~~

Build the native CUDA executable before requesting GPU measurements. Omit `--cuda` for a CPU-only experiment. Record baseline and candidate on the same hardware under comparable load using the same generator seed, sizes, JVM, and sampling settings. The guard checks runtime metadata, case dimensions, input hashes, and security fingerprints. It exits with code 1 on a measured regression and code 2 when the comparison is invalid. Keep raw trials to distinguish persistent regressions from run-to-run variance.

## Exported tables

| File | Contents |
| --- | --- |
| `jvm-trials.csv` | Wall duration, JVM CPU time, normalized JVM CPU utilization, and memory samples |
| `gc-trials.csv` | JVM collector count and collection duration deltas per trial |
| `gpu-samples.csv` | Device-level utilization, memory use, and power during the CUDA JVM invocation |
| `network-trials.csv` | TCP loopback round-trip time and combined payload throughput |
| `*-summary.csv` | Per-case medians, selected percentiles, and sampled peaks |

Blank values represent unavailable metrics. CPU utilization is normalized by the JVM's available processors and excludes CPU work performed by the native CUDA child. JVM memory fields describe managed memory and non-heap pools. Sampled peaks can miss brief allocations, and device-wide telemetry can include other processes. The loopback probe characterizes local TCP and does not measure LAN throughput.

## Recorded results

The [RTX 4050 evidence](../results/phase-20/arqam/profile-rtx4050/) contains 30 measured engine trials on 100,000 and 1,000,000 records. All trials matched the sequential security result. At one million records, the sequential median was 450.368 ms, compared with 551.669 ms for multithreaded analysis and 1,672.094 ms for CUDA. The 1 MiB TCP loopback frames had a 1.415 ms median round-trip time across ten trials. These are measurements from the recorded host and workload.

The [compatibility run](../results/phase-20/arqam/compatibility/) independently compared all seven engines, including distributed execution and MPI.
