# Distributed Security Log Analyzer (DSLA)

DSLA analyzes authentication logs for repeated failures, suspicious sources and accounts, and time-window correlations. It provides seven batch engines, a real-time file monitor, and an optional Swing desktop application. Batch engines can be checked against the sequential security result, while benchmark exports record the cost of each execution mode.

## Quick start

Install a JDK 17 or later and Maven. From the repository root, build and run the sample:

~~~powershell
mvn -B -ntp -f java/pom.xml clean verify
$jar = 'java/target/distributed-security-log-analyzer-1.0-SNAPSHOT.jar'
java -jar $jar datasets/sample/auth_sample.csv
java -jar $jar parallel datasets/sample/auth_sample.csv 4 RUNNABLE
java -jar $jar monitor datasets/sample/auth_sample.csv --threshold 5 --run-seconds 2
~~~

For prerequisites, hardware builds, or ZIP installation, see the [installation guide](docs/installation.md) and [release guide](docs/release-guide.md).

## Input

DSLA accepts UTF-8 authentication CSV with the following header. Timestamps use the source log's local time and the status is `SUCCESS` or `FAILED`.

~~~csv
timestamp,ip,username,status
2026-12-10 08:00:00,192.0.2.1,alice,FAILED
2026-12-10 08:00:10,192.0.2.1,alice,SUCCESS
~~~

See [input validation, rule scopes, and advanced detection](docs/detection-reference.md).

## Execution modes

| Engine | Entry point |
| --- | --- |
| Sequential | `java -jar $jar DATASET` |
| Multithreaded | `java -jar $jar parallel DATASET THREADS RUNNABLE`. Also supports `THREAD` |
| Producer–consumer | `java -jar $jar producer-consumer DATASET CONSUMERS QUEUE_CAPACITY` |
| Fork/Join | `java -jar $jar forkjoin DATASET PARALLELISM TASK_THRESHOLD` |
| Distributed TCP or TLS | `WorkerMain` and `CoordinatorMain` in separate processes |
| MPI | MPJ Express runtime and the Python launcher |
| CUDA | Java adapter with the compiled native CUDA executable |

The [execution guide](docs/execution-guide.md) shows complete commands for all seven engines. See [architecture and component responsibilities](docs/architecture.md).

## Monitoring, security, and desktop

- **Advanced detection** correlates successful logins after repeated failures, password spraying, distributed brute force, and unusual login times with configurable windows and risk scoring. [Rule documentation](docs/phase-13-advanced-detection.md)
- **Live monitoring** follows appends and rotation, evaluates bounded batches in parallel, and exposes alerts and snapshots to backend callers. [Monitoring guide](docs/phase-18-realtime-monitoring.md)
- **Distributed reliability and transport security** provide health probes, task reassignment, checkpoint recovery, and mutual TLS. Set `DSLA_REQUIRE_TLS=true` on both endpoints to require it. [Deployment guide](docs/distributed-operations.md)
- **Desktop Security Operations Center** provides analysis views, report exports, and benchmark visualization. Start it with `powershell -NoProfile -File scripts/gui/launch.ps1`. [Desktop user guide](docs/gui/user-guide.md)

## Validation and performance

The final clean Maven build passed **902 tests**, both coverage floors, and the configured SpotBugs check. The packaged Java artifact passed batch and live-monitor smoke tests. A separate hardware run verified **105 measured batch trials** against sequential fingerprints on 1,000, 10,000, and 100,000 records. Sequential analysis had the lowest median on those workloads. [Final validation](docs/phase-22-final-validation.md) · [Comparative results](docs/final-benchmark-report.md)

The profiling toolkit records JVM CPU, memory and GC data, GPU device telemetry, and TCP loopback response times and throughput. It exports machine-readable tables and checks regressions across comparable runs. [Profiling guide](docs/phase-20-performance-profiling.md) · [Build and release automation](docs/phase-21-automated-quality.md)

The final MPI comparison used local ranks. The earlier [two-computer MPI report](results/phase-07/final-lan-20261209-071519/) has separate physical LAN evidence. [Execution screenshots](docs/execution-screenshots.md) identify what each archived capture shows and which final demonstration captures remain manual.

## Repository layout

| Path | Content |
| --- | --- |
| `java/` | Application, analyzers, and regression tests |
| `native/cuda/` | Native CUDA engine and protocol |
| `scripts/` | Runtime launchers, profiling, validation, and release tools |
| `datasets/` | Example and validation authentication logs |
| `results/` | Recorded experimental and execution evidence |
| `docs/` | Design, phase reports, and operator guides |

## Contributors

Muhammad Arqam and Mahnoor Fatima contributed the implementation, validation, and evidence recorded in this repository. See the [individual contribution record](docs/contributions.md), [Phase 13–22 traceability matrix](docs/requirements-traceability.md), and [troubleshooting guide](docs/troubleshooting.md). The [historical project overview](https://github.com/muhammadarqam630-afk/Distributed-Security-Log-Analyzer/blob/7c625e8781fdfa7863eadce51b77ac9bf5c2ae40/README.md) preserves the earlier milestone narratives.
