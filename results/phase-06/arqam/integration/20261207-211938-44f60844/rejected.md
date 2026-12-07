### Rejected independent-JVM experiment

Date: 2026-12-07T21:21:45.2674068+05:00
Run ID: 20261207-211938-44f60844
Source commit: a3d103f0e3dc25d0058a1ee00d42696bb5115036
Fingerprint: 7D2C7512812353E3D9CD8022D6B727B36282D0DA97CAE7EC921F88E6FE72EB54
Registry: arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003

| Listening address | Port | PID |
|---|---:|---:|
| 127.0.0.1 | 5001 | 37828 |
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
Task=cdda6c77-e63c-4e8f-afcd-f39ae5879340 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=REMOTE_FAILURE ExchangeMs=26.7648
Task=cdda6c77-e63c-4e8f-afcd-f39ae5879340 Index=0 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.9539
Task=facfbf94-531a-444c-a65a-3ee796925eb9 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=18.9346
Task=6fd1bd10-fbc1-48c0-ac62-a624b85f3e3e Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=18.7899
Task=7a8ac05a-f07c-4696-8b2c-116e6483730f Index=3 Attempt=1 Worker=arqam-worker-a Outcome=REMOTE_FAILURE ExchangeMs=2.3168
Task=7a8ac05a-f07c-4696-8b2c-116e6483730f Index=3 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=3.3959
Task=7f227110-9d09-4dd9-a205-ccb75c716ee9 Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.6928
Task=9db27b92-cbc6-49e1-9196-bae5ec48c149 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.8866
Task=3ca71306-34d3-458f-91d7-81273921aec1 Index=6 Attempt=1 Worker=arqam-worker-a Outcome=REMOTE_FAILURE ExchangeMs=18.1711
Task=3ca71306-34d3-458f-91d7-81273921aec1 Index=6 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=3.0674
Task=cf819f35-6ba4-4f9f-b60c-853ed2b414da Index=7 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.5992
Task=94084eb8-58b4-456e-b87c-ec95e8efd823 Index=8 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.5129
Task=7803602e-673f-445d-b633-4776d1df0f21 Index=9 Attempt=1 Worker=arqam-worker-a Outcome=REMOTE_FAILURE ExchangeMs=2.1417
Task=7803602e-673f-445d-b633-4776d1df0f21 Index=9 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=3.3820
Task=802864f4-6730-463a-ac3c-d614d093b227 Index=10 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.5010
Task=a3ff001f-b0fb-4178-ad29-9c84165561dd Index=11 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.7415
Task=10cc50e1-60d0-4bf4-87a8-884ddc4d5d18 Index=12 Attempt=1 Worker=arqam-worker-a Outcome=REMOTE_FAILURE ExchangeMs=1.9377
Task=10cc50e1-60d0-4bf4-87a8-884ddc4d5d18 Index=12 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=3.3452
Task=a3982c0d-a01b-4bee-9a08-e83ff717d303 Index=13 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.4869
Task=823c8534-936d-495b-a9d8-78c096f6c814 Index=14 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.7108
Task=efde4988-8be9-4a47-b37f-411ba41585ea Index=15 Attempt=1 Worker=arqam-worker-a Outcome=REMOTE_FAILURE ExchangeMs=1.8213
Task=efde4988-8be9-4a47-b37f-411ba41585ea Index=15 Attempt=2 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.9824
Task=8b61d23b-bc5b-46c7-aa3a-0668f6284b4c Index=16 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.1709
Task=e64d514f-cbf7-4dfd-8dff-df3432b380f8 Index=17 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.4366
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
CSV read time (ms): 5.8723
Partition time (ms): 47.3408
Scheduling time (ms): 184.5837
Merge time (ms): 1.8693
Global detection time (ms): 7.3407
Total analysis time (ms): 241.6390
Reference verification time (ms): 16.3148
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
Execution Time: 241.639 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\rejected-cross-fork_join.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Standard error:
```text
Invalid records skipped: 1
```
Attack group starting at task 0 successful workers: arqam-worker-b, arqam-worker-c
Attack group starting at task 5 successful workers: arqam-worker-b, arqam-worker-c
Attack group starting at task 10 successful workers: arqam-worker-b, arqam-worker-c
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/rejected-cross-fork_join.txt
Exported report SHA256: 724C2C592D03F06002570AF98C48CFD6BF79705D95268034242508175A8A6414

Completed configurations: 1
**Scenario status: PASS**
