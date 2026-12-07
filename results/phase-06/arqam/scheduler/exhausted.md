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