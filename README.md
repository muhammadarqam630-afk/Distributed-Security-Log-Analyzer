# Distributed Security Log Analyzer (DSLA)

DSLA is a Parallel and Distributed Computing lab project by Muhammad Arqam and Mahnoor Fatima at Air University, Kharian Campus. It analyzes authentication logs, reports suspicious activity, and compares seven processing engines against a sequential reference.

The Java Swing desktop application includes a dashboard, threat filtering, report export, and live benchmarks. The desktop also provides live file monitoring, worker health views, TLS settings, and advanced threat correlation. The Java command-line tools remain available. [Live monitoring](docs/phase-18-realtime-monitoring.md) ? [TLS settings](docs/phase-19-desktop-security-settings.md) ? [Advanced analytics](docs/advanced-submission/advanced-analytics.md)

## Quick start

Install JDK 17 and Maven. From the repository root in Windows PowerShell, build the desktop application and run the tests.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/gui/build.ps1 -Test
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/gui/launch.ps1 -Jar
```

Open **Log analysis**, select **Use sample CSV**, and run an analysis. The bundled sample contains 112 records and produces nine alerts at threshold 5. Open **Benchmarks**, select the engines to compare, and run **Live comparison**. The sequential reference is included automatically.

## Processing engines

| Engine | How it runs |
| --- | --- |
| Sequential | Java reference implementation |
| Multithreaded | Contiguous partitions processed by Java workers |
| Producer–Consumer | Java workers connected by a bounded queue |
| Fork/Join | Recursive Java tasks that combine partial counts |
| Java TCP sockets | Local worker JVMs or external workers, with optional mutual TLS |
| MPI / MPJ Express | Windows multicore MPJ adapter with configurable ranks and a Python launcher |
| CUDA / NVIDIA | Java adapter and the native CUDA executable |

The five Java modes use the standard installation. For desktop MPI, install MPJ Express and Python 3, set `MPJ_HOME`, and launch with `-WithMpi`. The desktop checks the Python command before benchmarking and can fall back from `python` to `py` on Windows. For CUDA, build `native/cuda/build/dsla_cuda.exe` on an NVIDIA-capable host and select it in **Log analysis**. The repository build script targets `sm_89`. [Desktop user guide](docs/gui/user-guide.md) · [MPI setup](docs/phase-07-mpi.md) · [CUDA build and validation](docs/phase-08-arqam-cuda.md)

## Input and detection

The application reads UTF-8 authentication CSV. Timestamps use `YYYY-MM-DD HH:MM:SS`, and supported statuses are `SUCCESS` and `FAILED`.

```csv
timestamp,ip,username,status
2026-01-01 12:00:01,192.0.2.1,alice,FAILED
2026-01-01 12:00:09,192.0.2.1,alice,SUCCESS
```

The report counts successes, failures, and invalid rows. It flags repeated failures by source IP or account and bursts of failures for the same IP/account within an inclusive 60-second window. The default threshold is five.

For the seven standard benchmark engines, the desktop processes CSVs of at least 256 MiB in batches of up to 500,000 input rows. It verifies batches against the reference and keeps sorted failure history on disk so the final report can detect bursts across batch boundaries. To generate the synthetic scaling input used for the large-run check, run the following command. The 50-million-record CSV is about 2.47 GB.

```powershell
py -3 datasets/DSLA-Datasets/generate_datasets.py 50000000
```

## Benchmark results and validation

The integrated build passed **936 tests**. The earlier desktop scaling build passed 791 tests and the visible GUI smoke check. All seven engines processed **50,000,000 records** and returned the same security fingerprint and **1,700 alerts**. A separate 5-million-record comparison verified the Windows MPI launcher fix with the default GUI configuration.

| Engine | Analysis time | End-to-end time |
| --- | ---: | ---: |
| Sequential | 36.90 s | 52.86 s |
| Multithreaded | 33.88 s | 71.00 s |
| Producer–Consumer | 50.32 s | 86.45 s |
| Fork/Join | 42.94 s | 96.57 s |
| Java TCP sockets | 77.80 s | 109.37 s |
| MPI / MPJ Express | 99.07 s | 384.01 s |
| CUDA / NVIDIA | 92.51 s | 126.82 s |

The 50-million-record check used one measured run per engine, four Java threads, two local TCP workers, four local MPI ranks, and a CUDA block size of 256. Analysis time drives the chart and speedup. For large inputs it includes engine work and cross-batch aggregation. End-to-end time includes child launch, reading, and verification. The raw export labels both timing scopes. [100,000-record desktop export](results/desktop/benchmarks/desktop-100000-raw.csv) ? [2,000,000-record desktop export](results/desktop/benchmarks/desktop-2000000-raw.csv) [Archived Phase 10 seven-engine results](results/phase-10/arqam/matched-20261208T155622-6ab0054c/seven-engine-summary.csv) · [Separate two-computer MPI validation](results/phase-07/final-lan-20261209-071519/)

## Repository layout

| Path | Content |
| --- | --- |
| `java/` | Desktop application, CLI, analysis engines, and tests |
| `native/cuda/` | Native CUDA engine and protocol |
| `scripts/` | Build, launch, validation, and benchmark commands |
| `datasets/` | Sample fixtures and the synthetic scaling generator |
| `docs/` and `results/` | Architecture, deployment guides, and archived validation evidence |

[Installation and demo](docs/advanced-submission/install-and-demo.md) ? [Submission validation](docs/advanced-submission/final-validation.md) ? [Architecture](docs/architecture.md) · [Desktop backend](docs/gui/backend.md) · [Arqam’s finalization notes](docs/phase-12-arqam-finalization.md) · [Mahnoor’s contribution report](docs/phase-11-mahnoor-contribution.md)
