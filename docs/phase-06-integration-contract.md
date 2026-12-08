# Phase 6 — Production integration correction

Source basis: local interface report at commit `2b3b28991573896747b381832a8516f98fc1d871`, branch `mahnoor/phase-6-benchmarking`. This document describes the integration patch, not results from the students' computers.

## Architecture and compatibility

- `DistributedAdapter` builds ordered production `DistributedTask` objects from benchmark plans, uses the existing `DistributedScheduler`, `WorkerClient`, `MessageCodec`, and `DistributedResultAggregator`, and returns the Mahnoor `DistributedEngine.Execution` contract. It does not call the fixed-size `DistributedAnalyzer.execute()` wrapper because that wrapper constructs its own tasks and cannot preserve explicit weighted ranges. It does not replace the production TCP codec, worker processing, retry policy, result ledger, or threat detector.
- Each allocated worker range is split into tasks of at most 4096 records. Worker-local processing mode and thread count travel in each production request. For retries, the original task ID and processing configuration remain unchanged; the next worker in cyclic order receives the same task. Workers must support the requested parallelism, including recovery assignments.
- The scheduler's existing constructors retain the default round-robin policy. Its new constructor supports a preferred worker for each task UUID; submission interleaves preferred worker queues, and one exchange per worker is enforced by the existing semaphore. There can still be head-of-line waiting with unequal allocations. The new replay option is explicit, intended only for controlled duplicate validation, and disabled by all old constructors.
- `WorkerClient` exposes its existing socket factory constructor so the adapter can count bytes from the actual application streams while preserving production deadlines, watchdog, response validation and socket closure. No wire protocol revision is needed. All shared-core changes require Arqam's review before merge.
- Each reported task ID is a benchmark logical identifier mapped to a unique production UUID. The UUID remains stable across retries. Retry, reassignment and acceptance events are derived from actual scheduler attempt outcomes and ordered accepted results; no success or failure events are synthesized without observed evidence.

## Telemetry and timing

- `request_bytes` and `response_bytes` count bytes from application stream operations, including the 11-byte DSLA frame header but excluding TCP/IP headers and retransmissions. A failed write that could have been partially delivered is recorded as `-1` (unknown). Failed reads count bytes actually returned before failure. These are not link-layer traffic measurements.
- `rpc_ms` is the production scheduler exchange duration, excluding time waiting for a worker permit. `worker_compute_ms` comes from the decoded production response. For unavailable response telemetry use `-1`; accepted results must have valid measurements.
- `max_compute_ms` is now the maximum **sum of accepted task compute times on one worker**, not the maximum duration of one task. `max_rpc_ms` remains the largest single RPC duration. Communication/coordination residual = total elapsed time minus the largest cumulative worker compute time; it is not a pure network latency measurement. Load imbalance compares cumulative worker compute times, and efficiency counts distinct active workers and configured processing slots, not the number of chunks. Calibration uses the sum of compute times across a worker's chunks, then the median over repeated complete calibration runs.
- Normal benchmarks reject unexpected retries and validate the complete global security result against sequential analysis. Worker JVM startup, dataset loading, reference construction, and post-run export are outside the benchmark timer. Production RPC, chunk construction, scheduling, global aggregation and execution cleanup are included. Instrumentation adds some overhead.

## Fault experiment semantics

`FaultWorker` is a separate controlled test peer, not the production worker. It reads a real task frame and then closes the connection, withholds the response, or returns an invalid protocol frame. Run only on localhost or an authorized private coursework LAN. It must replace the chosen worker on the same configured port while another healthy worker remains available. Start healthy workers for the `DUPLICATE` experiment. The production scheduler replays one actual response at its actual acceptance ledger; this tests duplicate-result rejection, NOT delivery of an unsolicited second wire frame (protocol v1 reads one response per connection). For `ALL_UNAVAILABLE`, stop all configured workers. The scheduler's exception exposes the exhausted task's attempts, not every concurrently cancelled attempt. It returns no successful partial report.

Run `scripts/phase6/run-faults.ps1` after the standard benchmark matrices. The revised script prompts for each actual deployment state, so it does not silently manufacture faults. During LAN tests, replace the remote worker with the fault peer on the remote physical machine. The separate physical interruption test must use a healthy production worker that is actually stopped while processing a task; controlled peer evidence alone does not establish physical interruption.

## Verified worker command

`java -cp java/target/classes com.dsla.distributed.cli.WorkerMain <bindIPv4> <port> <workerId> 2 8 4 15000 30000 5000`

Use a unique worker ID matching the TSV exactly. Use `127.0.0.1` for local-only listeners, the actual private IPv4 for a remote worker, and the scoped firewall rule already documented. No TLS or peer authentication: use synthetic logs and an authorized laboratory LAN only.

## Local verification gate

Run `mvn -f java/pom.xml clean test "-Dtest=DistributedIntegrationTest"`, then the entire Maven regression suite. The new test class declares 20 tests. Do not treat these tests as passed until the real Maven run on the full DSLA repository confirms them. The provided patch was syntax-checked against the extracted Phase 6 sources with temporary stand-ins for omitted Phase 1–5 dependencies; a separate local TCP harness exercised production framing, scheduling, telemetry, controlled recovery, replay, exhaustion, and calibration chunking with those stand-ins. No real DSLA security correctness or student performance measurements were established by that harness.
