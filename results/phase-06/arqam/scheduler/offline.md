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