# Final Comparative Benchmark Report

The final comparison ran all seven engines on identical seeded authentication datasets with 1,000, 10,000, and 100,000 records. Each engine and size had two warm-ups and five measured trials. All 105 measured results matched the sequential security fingerprint.

## Median analysis time

| Engine | 1,000 records (ms) | 10,000 records (ms) | 100,000 records (ms) |
| --- | ---: | ---: | ---: |
| Sequential | 1.448 | 5.709 | 38.747 |
| Multithreaded | 2.265 | 10.023 | 44.894 |
| Producer–consumer | 2.976 | 15.176 | 69.497 |
| Fork/Join | 3.366 | 9.896 | 54.356 |
| Distributed TCP | 22.091 | 30.598 | 146.507 |
| MPI | 6.587 | 22.730 | 115.123 |
| CUDA | 216.244 | 263.407 | 376.597 |

The measurements use the parsed-to-global timing scope recorded in the CSV. The host used Temurin JDK 17, an Intel Core i5-12450H, four local MPI ranks, two local TCP workers, and an NVIDIA GeForce RTX 4050 Laptop GPU. The recorded medians favor the sequential engine at all three sizes. At 100,000 records, multithreaded analysis was closest at 44.894 ms. Local workers and ranks share the host resources, and the CUDA wall time includes launching the native executable.

The [raw trials](../results/phase-22/arqam/seven-engine-raw.csv), [median export](../results/phase-22/arqam/seven-engine-summary.csv), and [environment record](../results/phase-22/arqam/environment.json) identify the input hashes, result fingerprints, and run settings. [Phase 20 profiles](../results/phase-20/arqam/profile-rtx4050/) separately measure CPU, heap, GC, GPU utilization, and TCP loopback behavior through one million records. The [archived two-computer MPI run](../results/phase-07/final-lan-20261209-071519/) documents physical LAN correctness from an earlier revision.

## Reproduce

Build Java, MPJ, and CUDA using the [installation guide](installation.md), then run the comparison from an isolated host without active test or benchmark jobs.

~~~powershell
python scripts/quality/arqam/seven_engines.py --sizes 1000 10000 100000 --warmups 2 --runs 5
~~~

Keep the emitted dataset hashes with the results. Compare only workloads with compatible scope and configuration. The final run used local communication and does not estimate two-host throughput.
