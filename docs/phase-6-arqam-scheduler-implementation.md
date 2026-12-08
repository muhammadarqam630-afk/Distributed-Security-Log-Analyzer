# Phase 6 - Concurrent Distributed Scheduler and Fault Tolerance

**Contributor:** Muhammad Arqam  
**Development stage:** Steps 26-28  
**Project:** Distributed Security Log Analyzer (DSLA)

## 1. Objective

Execute remote log partitions concurrently, enforce bounded retries, reassign failed tasks and accept each valid task result at most once per scheduling operation.

## 2. Architecture

```mermaid
flowchart TD
    A[TaskPartitioner] --> B[DistributedScheduler]
    C[WorkerRegistry] --> B
    B --> D[Bounded in-flight window]
    D --> E[WorkerClient A]
    D --> F[WorkerClient B]
    D --> G[WorkerClient C]
    E --> H{Response validated?}
    F --> H
    G --> H
    H -->|Success| I[TaskResultLedger]
    H -->|Failure| J{Retry budget remains?}
    J -->|Yes: same UUID| D
    J -->|No| K[TaskExecutionException]
    I --> L[Complete ordered responses]
```

## 3. Implemented classes

| Class | Responsibility |
|---|---|
| RetryPolicy | Maximum total attempts and fixed retry delay |
| TaskAttempt | Per-attempt outcome, task ID, worker ID and duration |
| TaskExecutionException | Explicit exhausted-task failure and its completed attempts |
| TaskResultLedger | Atomic validated acceptance and ordered completion |
| ScheduleResult | Immutable successful responses and telemetry |
| DistributedScheduler | Bounded dispatch, retry rotation, cancellation and cleanup |

All six classes are in `com.dsla.distributed.scheduler`.

## 4. Scheduling strategy

The scheduler uses a fixed-size executor, bounded submission window and one fair semaphore per registered endpoint. The effective window is the minimum of the configured concurrency, task count and registry size. Initial worker choice is cyclic by task index. A retry rotates to the next configured worker and retains the original immutable task object, UUID, record range and contents. After all endpoints are tried, rotation can revisit the first worker if the configured budget permits.

The default retry policy allows three total attempts, including the initial attempt, with a 50 ms delay before retries. No permanent worker blacklist, heartbeat service or adaptive load balancing is implemented. At most one exchange per endpoint is active per scheduling operation; multiple independent coordinators are not globally limited by this local mechanism.

## 5. Failure handling

The scheduler distinguishes timeout, protocol error, other I/O error and explicit remote processing failure. All are eligible for bounded retries. Local programming/configuration exceptions and interruption are not retried. Exhaustion throws TaskExecutionException, cancels outstanding futures and never returns a successful partial schedule. The exception describes the exhausted task, not a complete transcript of all concurrently cancelled tasks.

The existing WorkerClient enforces per-attempt connection, read and communication deadlines. Semaphore waiting and retry delay are separate, and there is no single global scheduling deadline. Cancellation and CPU termination are cooperative; executor cleanup waits up to five seconds and reports failure if the executor does not terminate. Remote computation may finish after the coordinator times out.

## 6. Result acceptance

TaskResultLedger verifies UUID, range, mode, expected worker identity, success and record count. Atomic synchronized acceptance preserves the first valid result. Consistent duplicates return false and increment the duplicate counter. Conflicting duplicate statistics throw without replacing the first result. The finish method requires full coverage and returns immutable results ordered by original range.

This provides at-most-once result acceptance within one scheduling operation, not exactly-once remote computation or durable deduplication across process restarts. The coordinator trusts the existing protocol's validated fields, not cryptographic worker identity or proof of computation.

## 7. Automated evidence

![All new scheduler tests](screenshots/phase-06/arqam/23-scheduler-tests.png)

![Retry policy and concurrent scheduling tests](screenshots/phase-06/arqam/24-scheduler-concurrency-retry-tests.png)

![Duplicate result acceptance tests](screenshots/phase-06/arqam/25-duplicate-result-tests.png)

![Real network fault tests](screenshots/phase-06/arqam/26-scheduler-network-tests.png)

![Complete regression suite](screenshots/phase-06/arqam/27-scheduler-regression-tests.png)

The test suite includes deterministic injected transport faults, actual loopback worker servers, real connection loss after task receipt, bounded concurrency, interruption, complete coverage and concurrent duplicate acceptance. Simulated timeouts are separate from actual network tests.

## 8. Independent worker experiments

![Healthy scheduler execution](screenshots/phase-06/arqam/28-scheduler-healthy.png)

![Offline worker recovery](screenshots/phase-06/arqam/29-scheduler-worker-offline.png)

![Remote processing rejection recovery](screenshots/phase-06/arqam/30-scheduler-remote-rejection.png)

![All workers unavailable and retry exhaustion](screenshots/phase-06/arqam/31-scheduler-retry-exhaustion.png)

![Final validation summary](screenshots/phase-06/arqam/32-scheduler-validation-success.png)

The healthy experiment uses sequential, multithreaded and Fork/Join worker modes. The offline experiment stops worker A before dispatch while retaining its endpoint in the registry. The rejection experiment restarts A with maximum parallelism one while the Fork/Join probe requests four. The exhaustion experiment stops all three workers. The probe validates each accepted partition and combined statistics against sequential analysis and verifies unique accepted UUIDs.

## 9. Execution and measured results

Run `mvn -f java/pom.xml clean package` before starting workers. The executable test utility is `com.dsla.distributed.scheduler.SchedulerProbe`. Use `scripts/validate-phase6-scheduler.ps1` with `-Scenario Healthy`, `Offline`, `Rejected`, `Exhausted` and finally `Finalize`, in that order with the appropriate worker configuration. See the actual validation report and the per-scenario evidence in `results/phase-06/arqam/scheduler`.

- [Actual scheduler validation results](phase-6-arqam-scheduler-validation.md)
- [Distributed interface contract](phase-6-distributed-interface.md)

Attempt durations measure individual exchanges after permit acquisition. Scheduler duration includes dispatch, waiting, retries, and scheduler cleanup, but excludes the subsequent local sequential comparison. Peak concurrent exchanges measures overlapping coordinator exchange calls, not remote CPU utilization. An unavailable worker can contribute an attempted exchange to that metric. These runs are correctness experiments rather than controlled speedup measurements.

## 10. Security and scope

Only authorized localhost laboratory workers and synthetic logs are used. Protocol version 1 lacks TLS and peer authentication. Full global attack detection, structured alert equivalence, large remote datasets and two-computer LAN experiments remain subsequent development steps. No Phase 1-5 production code is replaced by this stage.

## Appendix A - Actual validation results

# Phase 6 - Actual scheduler validation results

**Contributor:** Muhammad Arqam
**Source commit:** e1699cd1fad8d93cefa0756dcde4b0ed8d5c4e0f
**Dataset SHA-256:** 0BF1215B55FB5AF744B6BF1D6B037340C8FE0CDD8C9B2CB565A3FABED4EB6AD8
**Finalized:** 2026-12-07T20:37:11.6683474+05:00

## Actual automated tests

| Class | Tests | Failures | Errors | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|
| com.dsla.distributed.scheduler.DistributedSchedulerNetworkTest | 5 | 0 | 0 | 0 | 0.085 |
| com.dsla.distributed.scheduler.DistributedSchedulerTest | 17 | 0 | 0 | 0 | 0.389 |
| com.dsla.distributed.scheduler.RetryPolicyTest | 4 | 0 | 0 | 0 | 0.003 |
| com.dsla.distributed.scheduler.TaskResultLedgerTest | 12 | 0 | 0 | 0 | 0.01 |

- New scheduler tests: 38
- Total Phase 6 tests: 236
- Combined regression tests: 614
- Failures, errors and skipped: 0 each

## Actual independent-process experiments

### Scenario: Healthy

**Source commit:** e1699cd1fad8d93cefa0756dcde4b0ed8d5c4e0f
**Dataset SHA-256:** 0BF1215B55FB5AF744B6BF1D6B037340C8FE0CDD8C9B2CB565A3FABED4EB6AD8
**Executed:** 2026-12-07T20:31:20.9148893+05:00

| Address | Port | PID | Process |
|---|---:|---:|---|
| 127.0.0.1 | 5001 | 41836 | java |
| 127.0.0.1 | 5002 | 30296 | java |
| 127.0.0.1 | 5003 | 34832 | java |

#### SEQUENTIAL

```text
===== DSLA CONCURRENT SCHEDULER PROBE =====
Scenario: HEALTHY
Mode: SEQUENTIAL
Dataset: datasets/sample/auth_sample.csv
Partition size: 16
Configured workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 7
Maximum attempts per task: 3
Task=c438018a-fc4a-4492-b5ac-06e22c3b4288 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=221.6207
Task=652fde50-211c-48cb-836a-2e0e4076b5eb Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=220.1663
Task=64f8ceea-62fe-4c7e-99c5-ff54a08d188a Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=216.1229
Task=ac38131c-a6b8-4867-835a-19c9cf13340c Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=54.0948
Task=eec8d682-caa6-4b1c-a13a-a904ccd3da80 Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=46.3162
Task=5e341e28-b7c5-4688-8767-4ce0f5d0e1c0 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=49.7129
Task=faa39cc5-a89c-40f5-9e2c-9244eda121ad Index=6 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=115.8570
===== SCHEDULER VALIDATION =====
Accepted unique responses: 7
Participating workers: 3
Total attempts: 7
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Duplicate accepted results: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Scheduler time: 407.4095 ms
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
SCHEDULER PROBE PASSED
```

#### MULTITHREADED

```text
===== DSLA CONCURRENT SCHEDULER PROBE =====
Scenario: HEALTHY
Mode: MULTITHREADED
Dataset: datasets/sample/auth_sample.csv
Partition size: 16
Configured workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 7
Maximum attempts per task: 3
Task=d50fc6f1-b2df-431a-8155-dc39b3c5290a Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=112.6683
Task=65834f97-a1d8-4385-bf9d-6bb2a56e3bdc Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=110.6407
Task=d38d266a-8bc4-40f0-af51-97d9e50b7534 Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=110.2375
Task=5b3ccaf9-4191-4ba9-b029-ba0431786d68 Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=38.3621
Task=93b2b5c4-e800-464c-a117-300df3103747 Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=29.5812
Task=c6348bbd-e6ea-47fc-b156-78c8ea80d7e0 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=28.5934
Task=229e2568-503e-45d4-8cb9-d1da8bffad94 Index=6 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=17.5595
===== SCHEDULER VALIDATION =====
Accepted unique responses: 7
Participating workers: 3
Total attempts: 7
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Duplicate accepted results: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Scheduler time: 181.2487 ms
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
SCHEDULER PROBE PASSED
```

#### FORK_JOIN

```text
===== DSLA CONCURRENT SCHEDULER PROBE =====
Scenario: HEALTHY
Mode: FORK_JOIN
Dataset: datasets/sample/auth_sample.csv
Partition size: 16
Configured workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 7
Maximum attempts per task: 3
Task=cddff7c2-6e10-4805-84a0-f9b9832af370 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=115.2889
Task=5bda33f9-959c-45ec-96b5-25a4f77f6158 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=110.5147
Task=e98551ad-7344-4de9-9efd-2314096b03ae Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=110.9177
Task=8acf233f-4845-4032-9d3e-c07334c27a7a Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=35.9460
Task=1f6ca3d6-4e5a-4b67-abc5-9f7a83c3ec9e Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=52.3034
Task=c4ca8861-b8dd-4686-9f65-02495b36e357 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=40.6818
Task=6a1c5bbd-31dd-4d4f-b301-7c88224b38d0 Index=6 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=19.1144
===== SCHEDULER VALIDATION =====
Accepted unique responses: 7
Participating workers: 3
Total attempts: 7
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Duplicate accepted results: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Scheduler time: 186.9979 ms
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
SCHEDULER PROBE PASSED
```

**Scenario status: PASS**

### Scenario: Offline

**Source commit:** e1699cd1fad8d93cefa0756dcde4b0ed8d5c4e0f
**Dataset SHA-256:** 0BF1215B55FB5AF744B6BF1D6B037340C8FE0CDD8C9B2CB565A3FABED4EB6AD8
**Executed:** 2026-12-07T20:33:36.7434102+05:00

| Address | Port | PID | Process |
|---|---:|---:|---|
| 127.0.0.1 | 5002 | 30296 | java |
| 127.0.0.1 | 5003 | 34832 | java |

#### FORK_JOIN

```text
===== DSLA CONCURRENT SCHEDULER PROBE =====
Scenario: OFFLINE
Mode: FORK_JOIN
Dataset: datasets/sample/auth_sample.csv
Partition size: 16
Configured workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 7
Maximum attempts per task: 3
Task=83a7ca75-92ad-450f-99ab-b7ce17e8a3e3 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=13.3333
Task=83a7ca75-92ad-450f-99ab-b7ce17e8a3e3 Index=0 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=9.7330
Task=ec8168f9-b803-417e-9a08-f561d49e1868 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=20.5645
Task=da4ec85d-9868-4ea9-b796-ea011d814ad6 Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=20.6154
Task=a2eea4f0-ae47-44bb-8014-68d5ff1de0aa Index=3 Attempt=1 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=0.9439
Task=a2eea4f0-ae47-44bb-8014-68d5ff1de0aa Index=3 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=8.9075
Task=db76aec9-5914-42d4-ae59-c3ea09487a1d Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=8.5414
Task=d734f827-aa85-446b-847e-b366ffdddb06 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=16.3963
Task=55558ffd-f8a3-42bc-932e-dd23a99a383e Index=6 Attempt=1 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=1.0498
Task=55558ffd-f8a3-42bc-932e-dd23a99a383e Index=6 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=4.5846
===== SCHEDULER VALIDATION =====
Accepted unique responses: 7
Participating workers: 2
Total attempts: 10
Failed attempts: 3
Retry attempts: 3
Worker reassignments: 3
Duplicate accepted results: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Scheduler time: 127.0916 ms
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
SCHEDULER PROBE PASSED
```

**Scenario status: PASS**

### Scenario: Rejected

**Source commit:** e1699cd1fad8d93cefa0756dcde4b0ed8d5c4e0f
**Dataset SHA-256:** 0BF1215B55FB5AF744B6BF1D6B037340C8FE0CDD8C9B2CB565A3FABED4EB6AD8
**Executed:** 2026-12-07T20:35:25.1226010+05:00

| Address | Port | PID | Process |
|---|---:|---:|---|
| 127.0.0.1 | 5001 | 32564 | java |
| 127.0.0.1 | 5002 | 30296 | java |
| 127.0.0.1 | 5003 | 34832 | java |

#### FORK_JOIN

```text
===== DSLA CONCURRENT SCHEDULER PROBE =====
Scenario: REJECTED
Mode: FORK_JOIN
Dataset: datasets/sample/auth_sample.csv
Partition size: 16
Configured workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 7
Maximum attempts per task: 3
Task=b527369a-7da7-43c5-923d-3dc5c5a76f2c Index=0 Attempt=1 Worker=arqam-worker-a Outcome=REMOTE_FAILURE ExchangeMs=80.6799
Task=b527369a-7da7-43c5-923d-3dc5c5a76f2c Index=0 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=11.5756
Task=854b6173-936f-4513-a1e4-45684341ac88 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=32.3064
Task=51ad6b77-1f38-4c7a-adc5-b94e69c0df29 Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=32.1503
Task=4e3962ab-b7b9-46e9-a6a4-20a0569d6061 Index=3 Attempt=1 Worker=arqam-worker-a Outcome=REMOTE_FAILURE ExchangeMs=10.1481
Task=4e3962ab-b7b9-46e9-a6a4-20a0569d6061 Index=3 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=21.3743
Task=461b2be9-5269-42b6-8803-b07727a9d540 Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=10.7486
Task=1662c078-ba05-420c-a81d-973c89795c75 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=16.2276
Task=5efb7d7a-4ab9-471d-8c68-8cf50b225ab3 Index=6 Attempt=1 Worker=arqam-worker-a Outcome=REMOTE_FAILURE ExchangeMs=86.9286
Task=5efb7d7a-4ab9-471d-8c68-8cf50b225ab3 Index=6 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=11.6866
===== SCHEDULER VALIDATION =====
Accepted unique responses: 7
Participating workers: 2
Total attempts: 10
Failed attempts: 3
Retry attempts: 3
Worker reassignments: 3
Duplicate accepted results: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Scheduler time: 257.1285 ms
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
SCHEDULER PROBE PASSED
```

**Scenario status: PASS**

### Scenario: Exhausted

**Source commit:** e1699cd1fad8d93cefa0756dcde4b0ed8d5c4e0f
**Dataset SHA-256:** 0BF1215B55FB5AF744B6BF1D6B037340C8FE0CDD8C9B2CB565A3FABED4EB6AD8
**Executed:** 2026-12-07T20:36:30.4985357+05:00

| Address | Port | PID | Process |
|---|---:|---:|---|
No worker listeners observed.

#### FORK_JOIN

```text
===== DSLA CONCURRENT SCHEDULER PROBE =====
Scenario: EXHAUSTED
Mode: FORK_JOIN
Dataset: datasets/sample/auth_sample.csv
Partition size: 16
Configured workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 7
Maximum attempts per task: 3
Task=8c92724d-ae0a-4dee-b866-939ec9feb9c4 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=IO_ERROR ExchangeMs=13.4689
Task=8c92724d-ae0a-4dee-b866-939ec9feb9c4 Index=1 Attempt=2 Worker=arqam-worker-c Outcome=IO_ERROR ExchangeMs=0.9042
Task=8c92724d-ae0a-4dee-b866-939ec9feb9c4 Index=1 Attempt=3 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=1.4460
Failed task UUID: 8c92724d-ae0a-4dee-b866-939ec9feb9c4
Exhausted attempts: 3
Successful schedule returned: false
SCHEDULER EXHAUSTION PROBE PASSED
```

**Scenario status: PASS**

## Scope and limitations
- Six probe executions: three healthy modes, one offline worker, one processing rejection and all workers unavailable.
- Exhaustion is an expected failure, not successful analysis. No partial schedule is returned.
- Duplicate acceptance races are covered by the ledger tests, not artificially injected into the independent-worker probe.
- Offline scenario stops a worker before dispatch. Connection loss after task receipt is covered by a real-socket automated test.
- Complete partial statistical equivalence is tested; global security-alert equivalence remains pending.
- Remaining worker listeners: 0 (observed during finalization).

**Validation status: PASS**