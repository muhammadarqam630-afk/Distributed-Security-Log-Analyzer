# Phase 7 — MPI security log analysis (Mahnoor Fatima)

## Architecture and ownership
Phase 7 adds a separate `com.dsla.mpi` package and an optional MPJ entry point under `java/src/mpi/java`. No existing Phase 1–6 Java file, Maven POM or application entry point is changed. Phase 9 will own application dispatch/process integration; coordinate Main.java changes with Arqam before merging that phase.

Rank 0 reads CSV with `LogReader`, retaining its reader-invalid count. `RankPlan` reuses `WorkloadAllocator` and `TaskPartitioner` to create contiguous, nonoverlapping rank allocations, split into at most 4096 records per task. Equal capacities are the default; explicitly supplied positive rank weights allow unequal allocation. They are experimental weights, not measured hardware calibration. Empty ranks still participate in collectives.

MPI.Init/Finalize establish the communicator; Rank/Size identify participants. Bcast announces setup status and iteration configuration; Scatter sends per-rank task counts; Send/Recv transport length-prefixed binary task and response frames; Gather collects per-rank record/compute/payload counters and host/PID evidence; Reduce verifies the total processed records; Barrier synchronizes timing boundaries. Rank 0 also computes its assigned tasks. Each round sends one task per active non-root rank before root processing and receives a response from each. Blocking calls are deliberate: this is a bounded, reproducible baseline, not an asynchronous MPI optimization.

Rank-local computation uses `WorkerAnalyzer(1)`. The same `MessageCodec`, `DistributedTask`, `TaskResponse`, `PartialStatistics`, and `DistributedResultAggregator` used by the Phase 6 socket engine are reused. Root retains the immutable original task records: the existing aggregator combines global counts/maps and replays failed-event history using the original ThreatDetector. Cross-rank brute force, distributed attack and password spraying are not inferred from local alert totals. `ResultValidator` checks all counts/maps/alerts against the sequential reference; SHA-256 of canonical security fields excludes time and execution mode. Reader-invalid rows are counted exactly once, at root. Root refuses missing, mismatched or out-of-order responses and validates rank record totals. Phase 6's bounded protocol string/record/frame limits also apply here; datasets exceeding those limits fail rather than silently truncate.

## Build and run on Windows
From the repo root, with Java 17, Maven and MPJ Express 0.44 (`MPJ_HOME=C:\mpj`):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/phase7/build.ps1
python scripts/phase7/launch.py --dataset datasets/sample/auth_sample.csv --output results/phase-07/sample-r4 --ranks 4 --warmups 1 --runs 2
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/phase7/validate.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/phase7/benchmark.ps1
```

The launcher checks result markers, dataset digest, actual rank count, security fingerprint, and evidence cardinalities. It refuses to overwrite a run directory or prior launcher log; for retries choose a new output path or archive the failed run outside the analysis tree. A launcher timeout attempts to terminate the local Windows process tree; remote daemons/processes need manual cleanup. MPI cannot automatically recover from a failed rank in this implementation. Do not confuse this with Phase 6 TCP retry logic.

## Multicore versus real LAN
`multicore` uses MPJ's shared-memory/thread-based rank emulation in one JVM. It is a real MPJ API run but not independent physical computers or genuine network-distributed memory. For a two-host `niodev` run, prepare both PCs with the same MPJ version, Java and optional compiled class tree at the same absolute directory path (e.g. C:\DSLA-MPI); use a trusted private lab network and MPJ's documented daemon and launcher configuration. Ensure the first machine is the coordinator and that root can read the dataset/write the result path. Follow the MPJ 0.44 distribution's README/user guide for starting daemons and required firewall ports; verify host addresses and scope any rules to the two lab PCs. Do not disable the firewall globally. A local machine-file and launcher/daemon setup are not evidence of successful LAN execution. The launcher requires two distinct hostnames for `niodev` and stores host/PID per rank. Example after both machines are correctly deployed, from identical deployment directory:

```powershell
python scripts/phase7/launch.py --dataset datasets/sample/auth_sample.csv --output results/phase-07/lan-r4 --ranks 4 --device niodev --machines machines --warmups 1 --runs 2 --timeout 300
```

Machine file syntax and daemon startup must be verified against the installed MPJ release. Microsoft MPI's native runtime is not a Java MPI binding; it is not substituted for MPJ. If Java 17 runtime compatibility fails, preserve the exact launcher output before changing Java or MPJ; do not silently downgrade the existing Java 17 Maven project.

## Measurements
`raw.csv`: measured iterations only, rank count, total records including reader-invalid rows, root MPI elapsed nanoseconds (partition plan through final aggregation), sequential baseline nanoseconds (same loaded input and threshold), max summed per-rank computation, non-compute residual, application point-to-point payload bytes including 4-byte length prefixes, security fingerprint and equivalence flag. CSV load, initial reference, final correctness comparison, output writing, JVM launch/finalize are excluded from engine times. Sequential baseline precedes MPI each iteration; order/cache bias is a limitation. `ranks.csv`: one row per measured rank per iteration; point-to-point call time includes waiting and is not network-only latency. Payload excludes collectives and transport headers. Residual = max(0, elapsed - max rank computation), includes partitioning, serialization, waiting, coordination and global detection; it is not pure communication overhead. `deployment.csv` is host/PID evidence. `run-metadata.csv` stores launcher wall time (includes startup, validation, file export and launcher completion), dataset SHA-256 and settings. `summary.csv` uses medians; speedup = median sequential / median MPI; rank efficiency = speedup / ranks; throughput = total records / median MPI seconds. Compare LAN separately from same-machine runs. Benchmark default uses 1K/10K/100K, 1/2/4 ranks, equal and synthetic weighted settings (one-rank equal only), two warmups and five measured iterations. These are proposed settings, not measured results until run.

## Evidence and limitations
The source archive contains 106 production classes and 79 test files, plus an archived 703-test passing Maven report. The added dependency-free source compiled with `javac --release 17` under JDK 21 in the package preparation environment. The dependency-free core check exercised eight archived security fixtures across 1/2/4/8 allocations and chunk sizes 1/3/1024 (96 checks). These are not MPI communication tests. The new JUnit tests, Windows PowerShell scripts, MPJ-specific source compilation and actual rank execution must be run on Mahnoor's PC; the preparation environment has no Maven or MPJ installation. No benchmark output or screenshots have been fabricated. The supplied archive is a working tree snapshot, not Git history; commit count and SHA must be verified with Git locally.

## Verified MPI Multicore Execution Results

The Phase 7 MPI implementation was executed using MPJ Express 0.44 and Java 17 on Mahnoor Fatima's computer.

### Hardware Environment

- Processor: Intel Core i5-8350U
- Physical cores: 4
- Logical processors: 8
- RAM: 8 GB
- Operating system: Windows 11

### Benchmark Coverage

| Measurement | Verified coverage |
|---|---:|
| Dataset sizes | 1,000; 10,000; 100,000 |
| MPI rank counts | 1, 2, 4, 8 |
| Workload allocation | Equal and configured weighted |
| Benchmark configurations | 21 |
| Measured executions | 105 |
| Warm-up executions | 42 |
| Security result mismatches | 0 |

The implementation reuses the existing DSLA worker analysis, binary message encoding, global result aggregation and threat detection components.

Actual MPI communication includes initialization, finalization, point-to-point communication, collective broadcast, scatter, gather, reduction and synchronization.

### Execution Evidence

![MPI regression tests](screenshots/phase-07/mahnoor-mpi-regression.png)

![MPI core validation](screenshots/phase-07/mahnoor-mpi-core-check.png)

![Four-rank MPI execution](screenshots/phase-07/mahnoor-mpi-four-ranks.png)

![Eight-rank MPI execution](screenshots/phase-07/mahnoor-mpi-eight-ranks.png)

![MPI benchmark results](screenshots/phase-07/mahnoor-mpi-benchmark-summary.png)

![MPI security equivalence](screenshots/phase-07/mahnoor-mpi-security-equivalence.png)

### Performance Evidence

- [Default benchmark summary](../results/phase-07/benchmark/summary.csv)
- [Eight-rank benchmark summary](../results/phase-07/benchmark-r8/summary.csv)
- [Combined MPI benchmark summary](../results/phase-07/combined-summary.csv)

### Deployment Limitation

The verified experiments use the MPJ Express multicore device. Although MPI communication semantics and rank-based processing were exercised, this deployment does not establish genuine two-computer MPI communication.

Network-distributed MPI execution using the niodev device remains unverified.
