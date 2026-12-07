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