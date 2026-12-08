# Phase 6 — Distributed computing optimization and network benchmarking

Contributor: Mahnoor Fatima. Branch: `mahnoor/phase-6-benchmarking`.

## Objective and architecture

Compare the production Java socket distributed analyzer with the four existing local modes. Preserve global threat detection, count reader-invalid rows exactly once, and demonstrate bounded recovery and exact-once acceptance. Arqam owns the wire protocol and coordinator/worker implementation. Mahnoor owns measurement, allocation, validation, integration and evidence.

```mermaid
flowchart TD
 A[Preloaded authentication records] --> B[Equal or weighted contiguous allocation]
 B --> C[Production coordinator]
 C --> D[Worker A]
 C --> E[Worker B or additional processes]
 D --> F[Task ID validation and global aggregation]
 E --> F
 F --> G[Complete security findings]
 G --> H[Sequential reference comparison]
 H --> I[Timing, bytes, attempts and reports]
```

## Methodology

The independent TCP echo probe uses a persistent connection, validated round-trip payloads, bounded frames and monotonic timing. The probe is not the production protocol. Round-trip payload Mbps counts bytes sent and received, excluding headers; it is not one-way line rate. Production RPC and worker compute times are durations, never differences between remote timestamps. Per-attempt residual RPC minus compute includes serialization, networking, waiting and response handling; the elapsed minus maximum compute residual includes coordination and final aggregation, and is not pure network delay. Parallel RPC durations overlap and must not be summed as wall time.

Five-mode timing excludes file reading, reference construction, validation and exports. Includes analyzer construction, allocation, processing, connection establishment as implemented, aggregation and per-execution cleanup. Worker server JVMs are prestarted; process launch is excluded and documented. Rotate five modes and exclude two warmups; retain five measured runs. Worker efficiency divides speedup by active assigned worker processes. Thread efficiency divides by nominal processing slots, including one coordinator for distributed and one producer for producer-consumer; this is not CPU utilization. Local baseline uses four workers (producer-consumer adds a producer), independent of remote thread count. Strong scaling holds records and mode/strategy fixed while varying worker count. Same coordinator hardware is used for paired baselines.

Equal allocation uses largest remainder with unit weights. Weighted allocation uses independent calibration data, median worker compute duration and records per second, not CPU core counts. Zero-length partitions are skipped. Calibration is per worker and local processing mode/thread configuration, and is not included in timed analysis. Record actual partition sizes and worker compute times in attempt reports. Compare maximum/mean compute duration for imbalance; different hardware, shared resources and network effects remain confounders.

## Deployment and configuration

Use Java 17, Maven, PowerShell, and the same merged code revision on both computers. Only use synthetic data on a trusted private LAN. Bind the production worker to loopback for localhost or the selected private interface for LAN. Use the actual worker main class and arguments from the agreed protocol. Firewall rules must be scoped to the other PC and removed after testing; do not disable the firewall. Record worker process placement, ports, JVM heap, connection settings, link type and actual local thread modes. See `scripts/phase6` and the accompanying implementation guide.

## Fault scenarios

Use production fault hooks or controlled test peers speaking the real protocol. Force a disconnect, read timeout, malformed response, and late duplicate; verify matching global findings, retry/reassignment for the first three and rejected duplicate for the fourth. Exhaust all workers and verify a bounded explicit failure with no successful partial report. These scenarios are distinct from independent echo probe tests. Preserve task/attempt IDs and event traces. Never count a scripted fault as passed unless actual coordinator behavior is verified.

## Limitations

Synthetic workload and two physical hosts cannot establish cluster-wide generalization. Additional localhost processes share hardware. TCP echo rate differs from production throughput. Warm-up, scheduling, JVM GC, memory limits, serialization, result replay, and network variability affect timings. Fixed calibration may become stale under concurrent load; weighted allocation is not guaranteed to outperform equal allocation. Retry is not exactly-once execution, only exact-once result acceptance. Production security/authentication/TLS is outside this trusted coursework LAN unless implemented separately. No performance claim is made until real data are collected.

Actual results are generated below only after validation. Raw files remain linked rather than reproduced in full.
