# Phase 6 — Coordinator Client and Distributed Task Partitioning

**Project:** Distributed Security Log Analyzer (DSLA)  
**Contributor:** Muhammad Arqam  
**Course:** Parallel and Distributed Computing Lab  
**Institution:** Air University, Kharian Campus  
**Development stage:** Steps 22–25  
**Programming language:** Java 17

## 1. Introduction

This development stage implements the coordinator-side communication and task preparation infrastructure for distributed authentication-log analysis.

It extends the previously implemented versioned binary communication protocol and concurrent worker server while preserving existing Phase 1–5 functionality.

The coordinator can establish TCP connections with independent worker processes, transmit distributed tasks, receive validated responses and verify remote partition statistics.

## 2. Objectives

- Implement reliable TCP client communication.
- Configure connection and read timeouts.
- Implement overall communication deadlines.
- Support interruption-aware network communication.
- Validate remote worker responses.
- Configure multiple independent worker endpoints.
- Maintain an immutable worker registry.
- Divide authentication logs into distributed tasks.
- Preserve unique task identifiers and original record ranges.
- Verify complete partition coverage.
- Demonstrate communication with independent worker JVMs.
- Preserve existing functionality through regression testing.

## 3. System architecture

```mermaid
flowchart TD
    A[Authentication Log Dataset] --> B[LogReader]
    B --> C[TaskPartitioner]
    C --> D[DistributedTask Objects]
    E[WorkerRegistry] --> F[WorkerClient]
    D --> F
    F --> G[Worker A - TCP 5001]
    F --> H[Worker B - TCP 5002]
    F --> I[Worker C - TCP 5003]
    G --> J[TaskResponse Validation]
    H --> J
    I --> J
    J --> K[Probe Statistics Verification]
    K --> L[Sequential Reference Comparison]
```

The practical validation probe dispatches tasks sequentially using cyclic worker selection.

Production concurrent scheduling, automatic retry policies and complete global security aggregation remain subsequent development components.

## 4. Implemented Java classes

| Class | Package | Responsibility |
|---|---|---|
| WorkerClient.java | com.dsla.distributed.coordinator | TCP task transmission and response validation |
| WorkerEndpoint.java | com.dsla.distributed.model | Validated worker identity and network address |
| WorkerRegistry.java | com.dsla.distributed.coordinator | Worker configuration and cyclic selection |
| TaskPartitioner.java | com.dsla.distributed.scheduler | Distributed task creation and coverage verification |

## 5. WorkerClient implementation

WorkerClient establishes a separate TCP connection for each distributed task.

The communication lifecycle consists of socket creation, connection establishment, task encoding, task transmission, response decoding, response validation and resource cleanup.

The client uses the previously implemented MessageCodec and does not use native Java object deserialization.

### 5.1 Timeout configuration

| Timeout | Default value |
|---|---:|
| Connection timeout | 2,000 ms |
| Read inactivity timeout | 15,000 ms |
| Overall operation deadline | 30,000 ms |

Connection timeout limits connection establishment.

Read timeout limits inactivity during blocking socket reads.

The overall deadline uses a scheduled watchdog to close the socket when the communication operation exceeds its configured time budget.

### 5.2 Response validation

WorkerClient verifies:

- Original task UUID.
- Original starting record index.
- Assigned record count.
- Requested processing mode.
- Expected worker identifier.
- Protocol-level response invariants.

Valid unsuccessful worker responses remain distinguishable from communication exceptions.

### 5.3 Resource cleanup

Sockets are managed through try-with-resources.

A temporary watchdog executor observes interruption and enforces the overall communication deadline.

The executor receives a shutdown request when communication finishes.

Deadlines are best-effort JVM scheduling mechanisms rather than hard real-time guarantees.

## 6. WorkerEndpoint implementation

WorkerEndpoint is an immutable Java record containing:

- Worker identifier.
- Numeric IPv4 address.
- TCP port.

The configuration format is:

`worker-id@IPv4-address:port`

Example:

`arqam-worker-a@127.0.0.1:5001`

Invalid identifiers, malformed IPv4 addresses and invalid port numbers are rejected.

Numeric IPv4 conversion avoids DNS resolution inside the communication operation.

Hostname-based and IPv6 endpoint configurations are not implemented in this stage.

## 7. WorkerRegistry implementation

WorkerRegistry maintains an immutable and ordered collection of configured worker endpoints.

Its responsibilities include:

- Worker configuration parsing.
- Duplicate worker identifier rejection.
- Duplicate network endpoint rejection.
- Worker lookup by identifier.
- Indexed worker access.
- Cyclic endpoint selection.

The maximum supported registry capacity is 64 workers.

Registry membership does not guarantee current network availability.

### 7.1 Cyclic endpoint selection

With three registered workers, task assignments follow a repeating sequence.

| Task index | Selected worker |
|---:|---|
| 0 | Worker A |
| 1 | Worker B |
| 2 | Worker C |
| 3 | Worker A |
| 4 | Worker B |
| 5 | Worker C |

Cyclic selection is a basic assignment mechanism rather than a complete dynamic load-balancing algorithm.

## 8. Distributed task partitioning

TaskPartitioner divides an input list into contiguous, non-overlapping distributed tasks.

Every task receives a unique UUID and preserves:

- Original starting record index.
- Original record order.
- Assigned record count.
- Worker processing mode.
- Worker parallelism.
- Recursive Fork/Join threshold.
- Security failure threshold.

Null and malformed input-list records are preserved.

Reader-rejected CSV records are maintained separately for subsequent coordinator accounting.

### 8.1 Partitioning example

For a dataset containing 112 records and a partition size of 30:

| Task | Start index | Exclusive end index | Records |
|---|---:|---:|---:|
| 1 | 0 | 30 | 30 |
| 2 | 30 | 60 | 30 |
| 3 | 60 | 90 | 30 |
| 4 | 90 | 112 | 22 |
| Total | | | 112 |

This example illustrates complete non-overlapping partition coverage.

### 8.2 Coverage validation

The partitioner rejects:

- Duplicate task identifiers.
- Missing record ranges.
- Overlapping ranges.
- Incorrect task ordering.
- Excess record coverage.
- Incomplete record coverage.
- Invalid processing configuration.

Empty datasets produce no remote tasks.

## 9. Automated testing

Four dedicated automated test classes validate the new implementation.

| Test class | Intended coverage |
|---|---|
| WorkerClientTest | Socket communication, response validation, timeouts and interruption |
| WorkerEndpointTest | Endpoint parsing and validation |
| WorkerRegistryTest | Worker registration, uniqueness and cyclic selection |
| TaskPartitionerTest | Unique task identifiers, complete coverage and partition boundaries |

Actual test counts, durations and outcomes are included in the validation appendix.

### Figure 14 — Coordinator automated tests

![Coordinator automated tests](screenshots/phase-06/arqam/14-coordinator-tests.png)

### Figure 15 — Client communication and timeout tests

![Worker client timeout tests](screenshots/phase-06/arqam/15-client-timeout-tests.png)

The client tests verify actual loopback TCP communication, read inactivity timeouts, overall deadlines, response identity validation, interruption and socket cleanup.

Connection timeout parameter forwarding is tested using a controlled simulated timeout rather than an external network timeout measurement.

### Figure 16 — Worker endpoint and registry tests

![Worker registry tests](screenshots/phase-06/arqam/16-worker-registry-tests.png)

### Figure 17 — Distributed task partitioning tests

![Distributed task partitioning tests](screenshots/phase-06/arqam/17-task-partitioning-tests.png)

The partitioning suite includes a 100,000-record coverage test. This verifies partition preparation rather than full remote processing of 100,000 records.

### Figure 18 — Complete regression tests

![Combined regression tests](screenshots/phase-06/arqam/18-coordinator-regression-tests.png)

## 10. Practical independent-process validation

Three independent Java worker processes are configured using the following localhost endpoints.

| Worker | Address | Port |
|---|---|---:|
| arqam-worker-a | 127.0.0.1 | 5001 |
| arqam-worker-b | 127.0.0.1 | 5002 |
| arqam-worker-c | 127.0.0.1 | 5003 |

Each worker operates in its own JVM with separate memory and network resources.

WorkerClientProbe transmits distributed tasks to these processes and independently validates every returned partition against the existing sequential analyzer.

Combined partial statistics are also compared against the sequential reference analysis of the complete dataset.

### 10.1 Sequential remote processing

![Sequential remote analysis](screenshots/phase-06/arqam/19-sequential-remote-analysis.png)

### 10.2 Multithreaded remote processing

![Multithreaded remote analysis](screenshots/phase-06/arqam/20-multithreaded-remote-analysis.png)

### 10.3 Fork/Join remote processing

![ForkJoin remote analysis](screenshots/phase-06/arqam/21-forkjoin-remote-analysis.png)

### 10.4 Automated coordinator validation

![Coordinator validation success](screenshots/phase-06/arqam/22-coordinator-validation-success.png)

The automated validation evaluates three processing modes using partition sizes of 16, 30 and 40 records.

The individual processing-mode screenshots represent separate repeat executions. Task UUIDs and observed execution durations may therefore differ from those in the automated validation report.

## 11. Execution instructions

Build the application:

```powershell
mvn -f java/pom.xml clean package
```

Start Worker A:

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5001 arqam-worker-a
```

Start Worker B in a separate terminal:

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5002 arqam-worker-b
```

Start Worker C in a separate terminal:

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5003 arqam-worker-c
```

Configure the coordinator validation terminal:

```powershell
$cp = "java/target/classes;java/target/test-classes"

$registry = "arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003"
```

Execute the communication probe:

```powershell
java -cp $cp com.dsla.distributed.coordinator.WorkerClientProbe datasets/sample/auth_sample.csv $registry FORK_JOIN 16
```

Run automated validation:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\scripts\validate-phase6-coordinator.ps1"
```

Stop all worker processes using Ctrl+C after validation.

## 12. Performance measurement interpretation

Worker processing duration measures the processing operation inside the remote JVM.

Exchange duration measures an individual coordinator socket communication operation.

Probe loop duration includes sequential task dispatch, network communication and independent local correctness checks.

These observations must not be interpreted as controlled concurrent distributed speedup measurements.

## 13. Security considerations

The implementation uses bounded binary messages, explicit field validation, configurable socket timeouts and response identity checks.

Protocol version 1 does not implement TLS encryption or cryptographically authenticated worker identities.

The implementation is intended for synthetic authentication logs and authorized laboratory networks.

No public internet exposure is required.

## 14. Remaining development requirements

The following components remain pending:

- Production concurrent distributed scheduler.
- Bounded retry policies.
- Worker failure handling.
- Task reassignment.
- Production duplicate-result prevention.
- Distributed result aggregation.
- Complete global security equivalence.
- Production coordinator CLI.
- Large-dataset distributed execution.
- Real two-computer LAN validation.

## 15. Related documentation

- [Distributed communication protocol](phase-6-distributed-protocol.md)
- [Distributed Java interface contract](phase-6-distributed-interface.md)
- [Worker implementation](phase-6-arqam-worker-implementation.md)
- [Actual coordinator validation results](phase-6-arqam-coordinator-validation.md)

## 16. Conclusion

This development stage establishes the coordinator communication, worker configuration and distributed task preparation infrastructure.

It demonstrates communication with independent worker JVMs using all three supported processing modes.

The implementation provides the foundation required for concurrent scheduling, fault tolerance and complete distributed security analysis.

Actual execution evidence and numerical results are included in the following validation appendix.

## Appendix A - Actual validation results

# Phase 6 - Coordinator Client and Partitioning Validation

**Contributor:** Muhammad Arqam

**Date:** 2026-12-07T17:28:24.4992076+05:00

**Branch:** arqam/phase-6-distributed

**Source commit:** e019b85f42aef36184ae516cafb9379488b71730

## Actual automated test results

| Test class | Tests | Failures | Errors | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|
| WorkerClientTest | 20 | 0 | 0 | 0 | 2.233 |
| TaskPartitionerTest | 18 | 0 | 0 | 0 | 0.055 |
| WorkerEndpointTest | 10 | 0 | 0 | 0 | 0.01 |
| WorkerRegistryTest | 13 | 0 | 0 | 0 | 0.016 |

- New coordinator tests: 61
- Total Phase 6 tests: 198
- Combined tests: 576
- Failures: 0
- Errors: 0
- Skipped: 0

Test results were read from the most recent clean package run completed before worker startup.

## Independent worker processes

| Address | Port | Process ID | Process |
|---|---:|---:|---|
| 127.0.0.1 | 5001 | 38108 | java |
| 127.0.0.1 | 5002 | 39796 | java |
| 127.0.0.1 | 5003 | 13684 | java |

**Registry:** arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003

**Dataset SHA-256:** 0BF1215B55FB5AF744B6BF1D6B037340C8FE0CDD8C9B2CB565A3FABED4EB6AD8

## Actual execution output

### SEQUENTIAL - Partition size 16

```text
===== DSLA WORKER CLIENT PROBE =====
Dataset: datasets/sample/auth_sample.csv
Processing mode: SEQUENTIAL
Partition size: 16
Registered workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 7
Task=226e182a-f2ca-42e4-b2e4-1f21f833f749 Worker=arqam-worker-a Range=[0,16) Records=16 Success=12 Failed=4 Invalid=0 WorkerMs=0.4229 ExchangeMs=15.6489 Match=true
Task=e4a28946-1c0f-41b4-ade4-79563dff62c2 Worker=arqam-worker-b Range=[16,32) Records=16 Success=12 Failed=4 Invalid=0 WorkerMs=0.8108 ExchangeMs=5.1185 Match=true
Task=e8a79339-9c0d-4840-98d4-6340474daaf8 Worker=arqam-worker-c Range=[32,48) Records=16 Success=6 Failed=10 Invalid=0 WorkerMs=1.3982 ExchangeMs=6.2556 Match=true
Task=b99c6833-ab13-4d94-9f65-41e945f4493b Worker=arqam-worker-a Range=[48,64) Records=16 Success=5 Failed=11 Invalid=0 WorkerMs=0.7296 ExchangeMs=4.6040 Match=true
Task=bcd2f6ac-834a-4b27-add7-e21e49ea3d12 Worker=arqam-worker-b Range=[64,80) Records=16 Success=15 Failed=1 Invalid=0 WorkerMs=0.3717 ExchangeMs=3.4125 Match=true
Task=cd0da413-8ecd-4614-b64c-65309b8e243d Worker=arqam-worker-c Range=[80,96) Records=16 Success=13 Failed=3 Invalid=0 WorkerMs=0.8914 ExchangeMs=5.7904 Match=true
Task=120398cf-d0dd-4871-aeac-a366b66fffb3 Worker=arqam-worker-a Range=[96,112) Records=16 Success=14 Failed=2 Invalid=0 WorkerMs=0.5514 ExchangeMs=3.5563 Match=true

===== PROBE VALIDATION =====
Accepted unique responses: 7
Participating workers: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
Probe loop time: 99.2327 ms
WORKER CLIENT PROBE PASSED
```

### SEQUENTIAL - Partition size 30

```text
===== DSLA WORKER CLIENT PROBE =====
Dataset: datasets/sample/auth_sample.csv
Processing mode: SEQUENTIAL
Partition size: 30
Registered workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 4
Task=eb38258f-9680-4fce-bf58-fa2f6b9ed8a8 Worker=arqam-worker-a Range=[0,30) Records=30 Success=22 Failed=8 Invalid=0 WorkerMs=0.5419 ExchangeMs=19.6467 Match=true
Task=e0ff0730-1d44-41a6-91ea-132cb86bc3e9 Worker=arqam-worker-b Range=[30,60) Records=30 Success=10 Failed=20 Invalid=0 WorkerMs=1.4200 ExchangeMs=4.1094 Match=true
Task=c7a62a07-76cf-4236-bed8-8923285c9ee6 Worker=arqam-worker-c Range=[60,90) Records=30 Success=25 Failed=5 Invalid=0 WorkerMs=0.4871 ExchangeMs=3.0499 Match=true
Task=3a120d46-4e20-4715-9388-5feeaf2815d9 Worker=arqam-worker-a Range=[90,112) Records=22 Success=20 Failed=2 Invalid=0 WorkerMs=0.3016 ExchangeMs=2.5232 Match=true

===== PROBE VALIDATION =====
Accepted unique responses: 4
Participating workers: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
Probe loop time: 71.4938 ms
WORKER CLIENT PROBE PASSED
```

### SEQUENTIAL - Partition size 40

```text
===== DSLA WORKER CLIENT PROBE =====
Dataset: datasets/sample/auth_sample.csv
Processing mode: SEQUENTIAL
Partition size: 40
Registered workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 3
Task=31e34bac-44a7-43c4-ab7a-9cf1ff7c360d Worker=arqam-worker-a Range=[0,40) Records=40 Success=30 Failed=10 Invalid=0 WorkerMs=0.4470 ExchangeMs=13.7693 Match=true
Task=170b5b14-8677-4865-a326-dae9081dc216 Worker=arqam-worker-b Range=[40,80) Records=40 Success=20 Failed=20 Invalid=0 WorkerMs=0.6904 ExchangeMs=3.1841 Match=true
Task=221748be-ec91-4060-a978-3b758ebf5b10 Worker=arqam-worker-c Range=[80,112) Records=32 Success=27 Failed=5 Invalid=0 WorkerMs=0.3866 ExchangeMs=2.5288 Match=true

===== PROBE VALIDATION =====
Accepted unique responses: 3
Participating workers: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
Probe loop time: 53.5276 ms
WORKER CLIENT PROBE PASSED
```

### MULTITHREADED - Partition size 16

```text
===== DSLA WORKER CLIENT PROBE =====
Dataset: datasets/sample/auth_sample.csv
Processing mode: MULTITHREADED
Partition size: 16
Registered workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 7
Task=3f2d69af-057a-4ef9-af31-fb3e85572514 Worker=arqam-worker-a Range=[0,16) Records=16 Success=12 Failed=4 Invalid=0 WorkerMs=1.1800 ExchangeMs=14.6859 Match=true
Task=62a36af1-3a11-42ba-b3d1-e05442ffc054 Worker=arqam-worker-b Range=[16,32) Records=16 Success=12 Failed=4 Invalid=0 WorkerMs=0.9910 ExchangeMs=2.9229 Match=true
Task=c629b4dd-0cf2-4173-956d-b1fe0c1f373b Worker=arqam-worker-c Range=[32,48) Records=16 Success=6 Failed=10 Invalid=0 WorkerMs=1.2347 ExchangeMs=3.3703 Match=true
Task=0d6c080a-3c0d-4fc3-8c6f-0dc9253d0c07 Worker=arqam-worker-a Range=[48,64) Records=16 Success=5 Failed=11 Invalid=0 WorkerMs=1.0005 ExchangeMs=2.8103 Match=true
Task=d1aa8321-e50b-43d1-bc36-6cd8e1f0e693 Worker=arqam-worker-b Range=[64,80) Records=16 Success=15 Failed=1 Invalid=0 WorkerMs=0.9372 ExchangeMs=2.4583 Match=true
Task=fd53db07-5d8d-4d93-adea-2cd507cf5759 Worker=arqam-worker-c Range=[80,96) Records=16 Success=13 Failed=3 Invalid=0 WorkerMs=0.9005 ExchangeMs=2.9514 Match=true
Task=9855855d-b65e-4d48-af4d-132f24001b30 Worker=arqam-worker-a Range=[96,112) Records=16 Success=14 Failed=2 Invalid=0 WorkerMs=0.8226 ExchangeMs=2.6327 Match=true

===== PROBE VALIDATION =====
Accepted unique responses: 7
Participating workers: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
Probe loop time: 68.2042 ms
WORKER CLIENT PROBE PASSED
```

### MULTITHREADED - Partition size 30

```text
===== DSLA WORKER CLIENT PROBE =====
Dataset: datasets/sample/auth_sample.csv
Processing mode: MULTITHREADED
Partition size: 30
Registered workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 4
Task=bdc395a6-276c-4ea9-bc09-698af81a7bc9 Worker=arqam-worker-a Range=[0,30) Records=30 Success=22 Failed=8 Invalid=0 WorkerMs=1.5018 ExchangeMs=18.6147 Match=true
Task=2dcd7d6f-1312-4aea-aefd-84a7fd3a60ea Worker=arqam-worker-b Range=[30,60) Records=30 Success=10 Failed=20 Invalid=0 WorkerMs=1.8469 ExchangeMs=4.8720 Match=true
Task=8177ecc8-cc67-4195-8d93-1c1f4d448c9d Worker=arqam-worker-c Range=[60,90) Records=30 Success=25 Failed=5 Invalid=0 WorkerMs=1.3578 ExchangeMs=3.6238 Match=true
Task=dbe62581-74a4-4b2a-bc50-1ecfb36c6995 Worker=arqam-worker-a Range=[90,112) Records=22 Success=20 Failed=2 Invalid=0 WorkerMs=0.8950 ExchangeMs=2.7132 Match=true

===== PROBE VALIDATION =====
Accepted unique responses: 4
Participating workers: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
Probe loop time: 70.7759 ms
WORKER CLIENT PROBE PASSED
```

### MULTITHREADED - Partition size 40

```text
===== DSLA WORKER CLIENT PROBE =====
Dataset: datasets/sample/auth_sample.csv
Processing mode: MULTITHREADED
Partition size: 40
Registered workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 3
Task=77e33721-c033-40d4-a049-eed90cec3763 Worker=arqam-worker-a Range=[0,40) Records=40 Success=30 Failed=10 Invalid=0 WorkerMs=1.0906 ExchangeMs=14.3279 Match=true
Task=010f1c20-d97e-4135-8eea-79aef0e2a29e Worker=arqam-worker-b Range=[40,80) Records=40 Success=20 Failed=20 Invalid=0 WorkerMs=1.3865 ExchangeMs=3.8153 Match=true
Task=f690d8a2-ac5d-4c8f-937f-be43d58e3197 Worker=arqam-worker-c Range=[80,112) Records=32 Success=27 Failed=5 Invalid=0 WorkerMs=1.4526 ExchangeMs=3.4549 Match=true

===== PROBE VALIDATION =====
Accepted unique responses: 3
Participating workers: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
Probe loop time: 54.8779 ms
WORKER CLIENT PROBE PASSED
```

### FORK_JOIN - Partition size 16

```text
===== DSLA WORKER CLIENT PROBE =====
Dataset: datasets/sample/auth_sample.csv
Processing mode: FORK_JOIN
Partition size: 16
Registered workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 7
Task=337d3a49-95e5-4e66-860e-62f83387ce10 Worker=arqam-worker-a Range=[0,16) Records=16 Success=12 Failed=4 Invalid=0 WorkerMs=2.8094 ExchangeMs=16.5802 Match=true
Task=07141b35-5eeb-46d3-ae91-f18974b2db0e Worker=arqam-worker-b Range=[16,32) Records=16 Success=12 Failed=4 Invalid=0 WorkerMs=1.0095 ExchangeMs=3.2864 Match=true
Task=2e75d83e-8886-4792-a0e0-d5e4b47cb0a7 Worker=arqam-worker-c Range=[32,48) Records=16 Success=6 Failed=10 Invalid=0 WorkerMs=1.0633 ExchangeMs=3.3548 Match=true
Task=2917f36d-bf5d-49d7-a821-1e65f3ae01fd Worker=arqam-worker-a Range=[48,64) Records=16 Success=5 Failed=11 Invalid=0 WorkerMs=1.0474 ExchangeMs=3.0107 Match=true
Task=d62b0505-8ae4-4d6c-8133-a62de5de9a98 Worker=arqam-worker-b Range=[64,80) Records=16 Success=15 Failed=1 Invalid=0 WorkerMs=1.0523 ExchangeMs=2.8885 Match=true
Task=5c02041d-79c4-4282-9975-d14d60576a7f Worker=arqam-worker-c Range=[80,96) Records=16 Success=13 Failed=3 Invalid=0 WorkerMs=0.8702 ExchangeMs=2.8426 Match=true
Task=dba07bd9-d79d-4bbc-8af1-30808f7d7a45 Worker=arqam-worker-a Range=[96,112) Records=16 Success=14 Failed=2 Invalid=0 WorkerMs=0.8385 ExchangeMs=2.9962 Match=true

===== PROBE VALIDATION =====
Accepted unique responses: 7
Participating workers: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
Probe loop time: 73.8862 ms
WORKER CLIENT PROBE PASSED
```

### FORK_JOIN - Partition size 30

```text
===== DSLA WORKER CLIENT PROBE =====
Dataset: datasets/sample/auth_sample.csv
Processing mode: FORK_JOIN
Partition size: 30
Registered workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 4
Task=8b5e3308-986d-4a4e-b381-5cf44731e0ec Worker=arqam-worker-a Range=[0,30) Records=30 Success=22 Failed=8 Invalid=0 WorkerMs=2.7542 ExchangeMs=20.6630 Match=true
Task=66cf08e8-6a75-419d-8704-1ceb9abf9cfb Worker=arqam-worker-b Range=[30,60) Records=30 Success=10 Failed=20 Invalid=0 WorkerMs=4.2095 ExchangeMs=7.6554 Match=true
Task=e78efa4c-6618-4652-a51f-759562e95bba Worker=arqam-worker-c Range=[60,90) Records=30 Success=25 Failed=5 Invalid=0 WorkerMs=3.4864 ExchangeMs=6.8279 Match=true
Task=3d9cf3c5-3897-41e9-b8c7-f916395a9e4e Worker=arqam-worker-a Range=[90,112) Records=22 Success=20 Failed=2 Invalid=0 WorkerMs=1.1837 ExchangeMs=3.2313 Match=true

===== PROBE VALIDATION =====
Accepted unique responses: 4
Participating workers: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
Probe loop time: 84.5485 ms
WORKER CLIENT PROBE PASSED
```

### FORK_JOIN - Partition size 40

```text
===== DSLA WORKER CLIENT PROBE =====
Dataset: datasets/sample/auth_sample.csv
Processing mode: FORK_JOIN
Partition size: 40
Registered workers: 3
Input list records: 112
Reader invalid records: 0
Generated tasks: 3
Task=fc23872b-8430-431b-812b-e8af30516cd5 Worker=arqam-worker-a Range=[0,40) Records=40 Success=30 Failed=10 Invalid=0 WorkerMs=1.4623 ExchangeMs=17.9699 Match=true
Task=aab229a9-9fc5-4cbf-9deb-adb8f0ee2cea Worker=arqam-worker-b Range=[40,80) Records=40 Success=20 Failed=20 Invalid=0 WorkerMs=2.8026 ExchangeMs=6.1368 Match=true
Task=75973840-c28e-478c-810f-3bf93a7239ee Worker=arqam-worker-c Range=[80,112) Records=32 Success=27 Failed=5 Invalid=0 WorkerMs=1.2899 ExchangeMs=3.8525 Match=true

===== PROBE VALIDATION =====
Accepted unique responses: 3
Participating workers: 3
Combined records: 112
Successful logins: 77
Failed logins: 35
Total invalid records: 0
Complete task coverage: true
All partition statistics match: true
Combined statistics match sequential: true
Probe loop time: 63.3463 ms
WORKER CLIENT PROBE PASSED
```

## Actual practical validation summary

| Mode | Partition size | Tasks | Accepted responses | Workers | Records | Successful | Failed | Invalid | Probe time | Result |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| SEQUENTIAL | 16 | 7 | 7 | 3 | 112 | 77 | 35 | 0 | 99.2327 ms | PASS |
| SEQUENTIAL | 30 | 4 | 4 | 3 | 112 | 77 | 35 | 0 | 71.4938 ms | PASS |
| SEQUENTIAL | 40 | 3 | 3 | 3 | 112 | 77 | 35 | 0 | 53.5276 ms | PASS |
| MULTITHREADED | 16 | 7 | 7 | 3 | 112 | 77 | 35 | 0 | 68.2042 ms | PASS |
| MULTITHREADED | 30 | 4 | 4 | 3 | 112 | 77 | 35 | 0 | 70.7759 ms | PASS |
| MULTITHREADED | 40 | 3 | 3 | 3 | 112 | 77 | 35 | 0 | 54.8779 ms | PASS |
| FORK_JOIN | 16 | 7 | 7 | 3 | 112 | 77 | 35 | 0 | 73.8862 ms | PASS |
| FORK_JOIN | 30 | 4 | 4 | 3 | 112 | 77 | 35 | 0 | 84.5485 ms | PASS |
| FORK_JOIN | 40 | 3 | 3 | 3 | 112 | 77 | 35 | 0 | 63.3463 ms | PASS |

## Validation scope and limitations

- Practical configurations passed: 9
- All three worker processing modes verified.
- Three independent localhost JVMs verified.
- Every remote partition matched sequential statistics.
- Complete partition coverage and unique responses verified by the probe.
- The probe dispatches tasks sequentially.
- Probe timing includes local correctness verification.
- Production concurrent scheduling, retry policies and global threat aggregation remain pending.
- LAN testing has not been performed in this stage.
- Worker processes remain running and must be stopped manually.

**Validation status: PASS**
