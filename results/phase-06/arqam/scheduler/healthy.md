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