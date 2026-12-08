### Offline independent-JVM experiment

Date: 2026-12-07T21:21:09.3027860+05:00
Run ID: 20261207-211938-44f60844
Source commit: a3d103f0e3dc25d0058a1ee00d42696bb5115036
Fingerprint: 7D2C7512812353E3D9CD8022D6B727B36282D0DA97CAE7EC921F88E6FE72EB54
Registry: arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003

| Listening address | Port | PID |
|---|---:|---:|
| 127.0.0.1 | 5002 | 16268 |
| 127.0.0.1 | 5003 | 34360 |

#### cross-fork_join

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/phase6_cross_worker.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 1
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 1
Task=b83aae99-74a1-4b11-8420-6278ee432445 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=13.5397
Task=b83aae99-74a1-4b11-8420-6278ee432445 Index=0 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=6.2929
Task=6a090e9b-c209-4b38-953a-4d131afa5300 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=19.0913
Task=64dcd7d6-6eb4-45a4-802c-23a789ed615c Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=19.0298
Task=aef83a2b-b65f-4f05-bb2d-963e105ddb8e Index=3 Attempt=1 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=0.9225
Task=aef83a2b-b65f-4f05-bb2d-963e105ddb8e Index=3 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.6814
Task=b65cb810-ea00-4827-8b1e-282d986ff3cd Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.7186
Task=41b2e8cd-d730-480e-81b8-73104133d94a Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.5210
Task=747c70b6-6c07-4096-9f7f-f1d7ab0fc6d1 Index=6 Attempt=1 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=1.4772
Task=747c70b6-6c07-4096-9f7f-f1d7ab0fc6d1 Index=6 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=3.7929
Task=6e63bc80-3b56-4c57-bc73-5e30577b825a Index=7 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=4.2321
Task=6e3b85e7-02b2-41f0-bea7-2eda8cf5915d Index=8 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.5677
Task=45d8f6b4-3262-48af-bbd0-076063bbba75 Index=9 Attempt=1 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=19.4277
Task=45d8f6b4-3262-48af-bbd0-076063bbba75 Index=9 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.3672
Task=9af2ce3a-9f49-4194-a764-8421ea0a684b Index=10 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=4.1311
Task=6227227e-d910-43e1-a5a8-d3603e999fb1 Index=11 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=4.0059
Task=2c0d7bbd-6e09-4575-9809-02ab67ac616e Index=12 Attempt=1 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=1.2055
Task=2c0d7bbd-6e09-4575-9809-02ab67ac616e Index=12 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=4.2504
Task=42bcbe18-497a-4d45-af1a-0d5d355bf691 Index=13 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=4.7014
Task=d5b930ba-b0a8-486d-8484-d7c12f93f813 Index=14 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=3.8694
Task=7b3c1a9f-1f8b-4a8c-87d6-182887ef4e0c Index=15 Attempt=1 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=11.9409
Task=7b3c1a9f-1f8b-4a8c-87d6-182887ef4e0c Index=15 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.4761
Task=5940e2b5-0c7a-4bf2-a224-cddad32242b5 Index=16 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.2213
Task=7966dde3-ad46-4132-8127-d3a0a1f120b8 Index=17 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.4749
Generated tasks: 18
Accepted responses: 18
Accepted unique task identifiers: 18
Records covered by worker results: 18
Participating workers: 2
Successful worker IDs: [arqam-worker-b, arqam-worker-c]
Total attempts: 24
Failed attempts: 6
Retry attempts: 6
Worker reassignments: 6
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 5.5401
Partition time (ms): 46.8566
Scheduling time (ms): 185.7985
Merge time (ms): 1.5241
Global detection time (ms): 7.6698
Total analysis time (ms): 242.2349
Reference verification time (ms): 14.8788
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (FORK_JOIN)
Total Logs: 19
Valid Logs: 17
Successful Logins: 2
Failed Logins: 15
Invalid Logs: 2
Total Alerts: 5
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 192.0.2.10 | Failed attempts: 5 | Repeated failed logins from one IP
2. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.10 | Failed attempts: 5 | Repeated failed logins from one IP
3. [HIGH] TARGETED_ACCOUNT | Target: burst-user | Failed attempts: 5 | Repeated failed logins against an account
4. [HIGH] TARGETED_ACCOUNT | Target: target-account | Failed attempts: 5 | Repeated failed logins against an account
5. [HIGH] BRUTE_FORCE_BURST | Target: 192.0.2.10 | burst-user | Failed attempts: 5 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 242.235 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\offline-cross-fork_join.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Standard error:
```text
Invalid records skipped: 1
```
Attack group starting at task 0 successful workers: arqam-worker-b, arqam-worker-c
Attack group starting at task 5 successful workers: arqam-worker-b, arqam-worker-c
Attack group starting at task 10 successful workers: arqam-worker-b, arqam-worker-c
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/offline-cross-fork_join.txt
Exported report SHA256: 5A5898259B974A70F4C62853E354262C9AD2129A652DA1FD6E0A223EA8A95723

Completed configurations: 1
**Scenario status: PASS**
