# Phase 6 - Full Distributed Integration Validation

**Contributor:** Muhammad Arqam
**Date:** 2026-12-07T21:22:57.4033633+05:00
**Run ID:** 20261207-211938-44f60844
**Source commit:** a3d103f0e3dc25d0058a1ee00d42696bb5115036
**Build and evidence fingerprint:** 7D2C7512812353E3D9CD8022D6B727B36282D0DA97CAE7EC921F88E6FE72EB54

## Actual automated test summary

| Test class | Tests | Failures | Errors | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|
| com.dsla.distributed.analysis.DistributedResultAggregatorTest | 18 | 0 | 0 | 0 | 0.021 |
| com.dsla.distributed.analysis.DistributedConfigurationTest | 6 | 0 | 0 | 0 | 0.011 |
| com.dsla.distributed.analysis.DistributedAnalyzerTest | 9 | 0 | 0 | 0 | 0.024 |
| com.dsla.distributed.analysis.DistributedAnalyzerNetworkTest | 6 | 0 | 0 | 0 | 0.273 |
| com.dsla.distributed.cli.CoordinatorMainTest | 9 | 0 | 0 | 0 | 0.075 |

- New integration tests: 48
- Total Phase 6 tests: 284
- Combined tests: 662
- Failures: 0; errors: 0; skipped: 0

## Actual fixture hashes
- datasets/sample/auth_sample.csv SHA256: 0BF1215B55FB5AF744B6BF1D6B037340C8FE0CDD8C9B2CB565A3FABED4EB6AD8
- datasets/testing/phase6_cross_worker.csv SHA256: 482A96DAE92C6FF7A0EE1ED8E37A307A0C751A1FF05062D7078CCFC3E17060B1
- datasets/testing/phase6_empty.csv SHA256: 009173909953F15C1D6DE193C62A44A63808BE9DA3C625D0BCE096AA5A67C983
- datasets/testing/brute_force.csv SHA256: 62CDD3A871A31C73A73BD7718D9B7705AD05F54F1D645539EC58B77F3B9ACB92
- datasets/testing/distributed_attack.csv SHA256: 82C9D53CA61E78742AA802631064D4327CA15D8A48BDD6F5C8D956C984FFD41A
- datasets/testing/invalid_records.csv SHA256: 2A07FA259E89D79CB711A668F88B27CBFBFA6697D4889179007C198A618EA09A
- datasets/testing/normal_logins.csv SHA256: F19D8A79F363C2FC6783CB3B8BD33ED3C8166BB6378BDBF94525B777C397929C
- datasets/testing/password_spraying.csv SHA256: 85B119B8E8234C0FD3EABC0AA156BD6F71F51135DE7BF9F99B4F6BF721D9832D
- datasets/testing/threshold_boundary.csv SHA256: C9B6EB49922FEDFB7025F671CB8A2AA0D3A038E9EA028AEEB9F46C978B1AC5DA

## Scenario: healthy

### Healthy independent-JVM experiment

Date: 2026-12-07T21:19:44.0150096+05:00
Run ID: 20261207-211938-44f60844
Source commit: a3d103f0e3dc25d0058a1ee00d42696bb5115036
Fingerprint: 7D2C7512812353E3D9CD8022D6B727B36282D0DA97CAE7EC921F88E6FE72EB54
Registry: arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003

| Listening address | Port | PID |
|---|---:|---:|
| 127.0.0.1 | 5001 | 39256 |
| 127.0.0.1 | 5002 | 16268 |
| 127.0.0.1 | 5003 | 34360 |

#### sample-sequential

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/sample/auth_sample.csv
Configured workers: 3
Worker mode: SEQUENTIAL
Partition size: 16
Worker parallelism: 1
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 0
Task=d328b32c-3577-4e39-9765-44b166997e59 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=18.0594
Task=5dcc269d-3ee9-41e1-ad62-8107bcbcb453 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=18.0608
Task=c3a43dd8-eea2-41b4-a16b-7f7097728a8f Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=18.0668
Task=3fa5fa96-f077-4c21-ad11-b6a1cc03bbc6 Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=4.2880
Task=4dfc7eca-5f08-499a-9a28-e7e79a68ac88 Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=3.0997
Task=ef98b331-fbf1-41f1-96d1-8044e8ce0097 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=3.1347
Task=b6891084-5ace-43ff-a17d-a02da4c91131 Index=6 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.2333
Generated tasks: 7
Accepted responses: 7
Accepted unique task identifiers: 7
Records covered by worker results: 112
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 7
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 4.1690
Partition time (ms): 43.4017
Scheduling time (ms): 32.9783
Merge time (ms): 1.3211
Global detection time (ms): 8.3084
Total analysis time (ms): 86.4389
Reference verification time (ms): 19.4886
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (SEQUENTIAL)
Total Logs: 112
Valid Logs: 112
Successful Logins: 77
Failed Logins: 35
Invalid Logs: 0
Total Alerts: 9
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 10.0.0.21 | Failed attempts: 5 | Repeated failed logins from one IP
2. [HIGH] SUSPICIOUS_IP | Target: 10.0.0.23 | Failed attempts: 5 | Repeated failed logins from one IP
3. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.50 | Failed attempts: 6 | Repeated failed logins from one IP
4. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.77 | Failed attempts: 6 | Repeated failed logins from one IP
5. [HIGH] TARGETED_ACCOUNT | Target: admin | Failed attempts: 6 | Repeated failed logins against an account
6. [HIGH] TARGETED_ACCOUNT | Target: ali | Failed attempts: 5 | Repeated failed logins against an account
7. [HIGH] TARGETED_ACCOUNT | Target: fatima | Failed attempts: 7 | Repeated failed logins against an account
8. [HIGH] TARGETED_ACCOUNT | Target: root | Failed attempts: 5 | Repeated failed logins against an account
9. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.50 | admin | Failed attempts: 6 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 86.439 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-sample-sequential.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-sample-sequential.txt
Exported report SHA256: A277137D70F845CDF567BC23C4F39357D4EEE8298894F46B0D0E46E2010B7DFC

#### cross-sequential

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/phase6_cross_worker.csv
Configured workers: 3
Worker mode: SEQUENTIAL
Partition size: 1
Worker parallelism: 1
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 1
Task=3b62dfbf-063b-4490-bb1a-bee626389c4f Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=14.8224
Task=3afa7096-2086-404a-83c6-9cebc0194cbb Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=14.8275
Task=ca044d26-f2d5-4346-aac1-a676d97c3083 Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=14.8207
Task=8ada80f7-f9b4-4c32-8482-a79e98f77f10 Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.1144
Task=2f0b9bd4-aaf7-40d3-9911-2b3f374a5da4 Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.2387
Task=88ff89d3-4f97-49d6-8c1a-996efa91ef85 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.1883
Task=e152f3fd-8163-47c8-9dca-36dd30cc2e6b Index=6 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.5029
Task=db05a562-01a5-4acb-8e9a-ef377b0bac8c Index=7 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.3885
Task=10c6d172-d79e-40bb-a53b-29942b24ae30 Index=8 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.2050
Task=b9dea95f-cec9-46d8-aad9-e0ec14264bb9 Index=9 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.4141
Task=9abf8f91-f8f1-429d-8358-eff743ed88fd Index=10 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.2802
Task=55d40dd2-a758-4896-932c-a3399101bab4 Index=11 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.2772
Task=5da77358-9982-44e5-8174-cfcea03b253f Index=12 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=1.8372
Task=c8ce770d-5c9d-48b3-aec1-3de940a69525 Index=13 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=1.8742
Task=91f24752-1625-4a18-a7f8-82e6ecd67528 Index=14 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=1.8055
Task=ad01c712-d31a-4bb2-af5a-3381caf336d5 Index=15 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.3687
Task=b1435a7f-aa61-4e44-864f-d4c8737604c8 Index=16 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.3603
Task=090aac1e-cceb-4ee6-bd65-aeda9bfa4796 Index=17 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.4512
Generated tasks: 18
Accepted responses: 18
Accepted unique task identifiers: 18
Records covered by worker results: 18
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 18
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 4.9558
Partition time (ms): 44.4365
Scheduling time (ms): 34.8452
Merge time (ms): 1.2637
Global detection time (ms): 8.0098
Total analysis time (ms): 88.9759
Reference verification time (ms): 15.3741
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (SEQUENTIAL)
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
Execution Time: 88.976 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-cross-sequential.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Standard error:
```text
Invalid records skipped: 1
```
Attack group starting at task 0 successful workers: arqam-worker-a, arqam-worker-b, arqam-worker-c
Attack group starting at task 5 successful workers: arqam-worker-a, arqam-worker-b, arqam-worker-c
Attack group starting at task 10 successful workers: arqam-worker-a, arqam-worker-b, arqam-worker-c
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-cross-sequential.txt
Exported report SHA256: E503AB3014C2E462ABF15DF2EA387533D2F18DCEFFBEDC761A9C0D570FF930D5

#### sample-multithreaded

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/sample/auth_sample.csv
Configured workers: 3
Worker mode: MULTITHREADED
Partition size: 16
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 0
Task=85897827-c3a7-4fb8-a0f5-b3e470cc6f05 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=22.5586
Task=31a6df30-7480-4a6e-bd1f-2ec1b00a9dbb Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=22.4754
Task=1bf14d06-622d-4f81-bb6c-f210024b8b4b Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=22.5343
Task=e5889616-4fd0-4476-805b-237481bb626e Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=5.0450
Task=c1558c7c-75aa-47f0-b3fc-d16d4fac5de2 Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=4.4992
Task=487882d9-7778-47a6-a3cb-6ef3ec1d1f95 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=3.6351
Task=496656ff-b89e-40e3-8781-2bd435b4b4a3 Index=6 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.9839
Generated tasks: 7
Accepted responses: 7
Accepted unique task identifiers: 7
Records covered by worker results: 112
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 7
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 3.8954
Partition time (ms): 41.3016
Scheduling time (ms): 38.0886
Merge time (ms): 1.1654
Global detection time (ms): 7.8694
Total analysis time (ms): 88.9173
Reference verification time (ms): 16.2800
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (MULTITHREADED)
Total Logs: 112
Valid Logs: 112
Successful Logins: 77
Failed Logins: 35
Invalid Logs: 0
Total Alerts: 9
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 10.0.0.21 | Failed attempts: 5 | Repeated failed logins from one IP
2. [HIGH] SUSPICIOUS_IP | Target: 10.0.0.23 | Failed attempts: 5 | Repeated failed logins from one IP
3. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.50 | Failed attempts: 6 | Repeated failed logins from one IP
4. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.77 | Failed attempts: 6 | Repeated failed logins from one IP
5. [HIGH] TARGETED_ACCOUNT | Target: admin | Failed attempts: 6 | Repeated failed logins against an account
6. [HIGH] TARGETED_ACCOUNT | Target: ali | Failed attempts: 5 | Repeated failed logins against an account
7. [HIGH] TARGETED_ACCOUNT | Target: fatima | Failed attempts: 7 | Repeated failed logins against an account
8. [HIGH] TARGETED_ACCOUNT | Target: root | Failed attempts: 5 | Repeated failed logins against an account
9. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.50 | admin | Failed attempts: 6 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 88.917 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-sample-multithreaded.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-sample-multithreaded.txt
Exported report SHA256: D76F366AD1B50646B3628445597AF14E43A0165D436121B6FCD302C4673ECA7C

#### cross-multithreaded

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/phase6_cross_worker.csv
Configured workers: 3
Worker mode: MULTITHREADED
Partition size: 1
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 1
Task=ba953a33-4659-4951-9d70-28f0f047e69d Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=14.8075
Task=b70530d1-472e-4328-bb92-3359e408020a Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=14.8016
Task=672e9e77-e83d-4be5-b932-c26b345532ae Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=14.7983
Task=ed89a175-e8e6-4d8e-8e59-2897d38c60e5 Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.2276
Task=1bd30476-37ea-41e9-ac43-3876cd98d21e Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.0442
Task=2fe3feab-e268-492b-8bdd-2183cbe35a27 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.5016
Task=b34eb9cb-4347-413d-af5a-c197ee4ca9f6 Index=6 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=3.1638
Task=82164291-eee9-495d-a967-20621b678738 Index=7 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.4111
Task=579519c1-ba04-47b8-ab78-2e708333e0bc Index=8 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.2675
Task=34121b8c-f084-4bb2-bd12-09077efd07ac Index=9 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.8396
Task=92a2855e-b7f6-4231-8843-2b31e233342f Index=10 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.9311
Task=e35f32e4-18c6-48bf-ba3d-72e291a723da Index=11 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=3.0631
Task=86873ba3-beaf-400a-8a23-cb5a202f120a Index=12 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.7075
Task=451bee80-3dc7-4536-9412-c0161f5d6749 Index=13 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.7551
Task=f7bac9d2-fde6-4015-b9d3-e41a2f2ff05b Index=14 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.3158
Task=6a24047d-d27b-4f01-a557-27cef1454bfa Index=15 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.6878
Task=78fb14e7-405b-4660-bca9-37fecd87c951 Index=16 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.6392
Task=41381faf-11ef-4907-b1fa-39b4ebfc91da Index=17 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.3334
Generated tasks: 18
Accepted responses: 18
Accepted unique task identifiers: 18
Records covered by worker results: 18
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 18
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 5.0499
Partition time (ms): 42.6898
Scheduling time (ms): 37.6366
Merge time (ms): 1.3166
Global detection time (ms): 7.4005
Total analysis time (ms): 89.4155
Reference verification time (ms): 15.2246
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (MULTITHREADED)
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
Execution Time: 89.416 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-cross-multithreaded.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Standard error:
```text
Invalid records skipped: 1
```
Attack group starting at task 0 successful workers: arqam-worker-a, arqam-worker-b, arqam-worker-c
Attack group starting at task 5 successful workers: arqam-worker-a, arqam-worker-b, arqam-worker-c
Attack group starting at task 10 successful workers: arqam-worker-a, arqam-worker-b, arqam-worker-c
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-cross-multithreaded.txt
Exported report SHA256: E85A09E0E3EBFF87A9A7F6A87623F5478AA414FF24EFDD6F5E431B74190E6A57

#### sample-fork_join

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/sample/auth_sample.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 16
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 0
Task=2767287d-2f58-477e-bcda-c25c9ede11df Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=16.0034
Task=d4a62419-30cb-4139-b949-08099ab6fd03 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=16.0070
Task=fb8609a7-fd63-4ace-9d32-8d95a9702eec Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=15.9256
Task=02052bfe-7269-411d-b845-c254001140e8 Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=3.7453
Task=d1a67bf2-4f7a-4074-85e1-a713bd8d456e Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=3.7734
Task=203b7503-926b-4c2c-a88d-ca779d758dd1 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=4.7986
Task=c80798f2-54a9-4ce8-ab06-6676f78884ba Index=6 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=3.0939
Generated tasks: 7
Accepted responses: 7
Accepted unique task identifiers: 7
Records covered by worker results: 112
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 7
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 3.9923
Partition time (ms): 41.2680
Scheduling time (ms): 30.5415
Merge time (ms): 1.4006
Global detection time (ms): 8.3635
Total analysis time (ms): 81.9880
Reference verification time (ms): 16.5022
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (FORK_JOIN)
Total Logs: 112
Valid Logs: 112
Successful Logins: 77
Failed Logins: 35
Invalid Logs: 0
Total Alerts: 9
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 10.0.0.21 | Failed attempts: 5 | Repeated failed logins from one IP
2. [HIGH] SUSPICIOUS_IP | Target: 10.0.0.23 | Failed attempts: 5 | Repeated failed logins from one IP
3. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.50 | Failed attempts: 6 | Repeated failed logins from one IP
4. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.77 | Failed attempts: 6 | Repeated failed logins from one IP
5. [HIGH] TARGETED_ACCOUNT | Target: admin | Failed attempts: 6 | Repeated failed logins against an account
6. [HIGH] TARGETED_ACCOUNT | Target: ali | Failed attempts: 5 | Repeated failed logins against an account
7. [HIGH] TARGETED_ACCOUNT | Target: fatima | Failed attempts: 7 | Repeated failed logins against an account
8. [HIGH] TARGETED_ACCOUNT | Target: root | Failed attempts: 5 | Repeated failed logins against an account
9. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.50 | admin | Failed attempts: 6 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 81.988 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-sample-fork_join.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-sample-fork_join.txt
Exported report SHA256: 6BD49B06A2AB02B8D5268C32156C572C7488EE06AA8B3ED7288BF9C3AE046286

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
Task=a363d193-0251-4cf8-b33a-bbd87e28e2f5 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=16.3681
Task=76e9ef64-839c-4c90-90af-b7e9c0708f6d Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=16.3587
Task=e27444f2-8f0f-44e8-8fc5-4f0deadff6fe Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=16.3514
Task=6f617fe4-4358-42ec-bbef-4ed0ce39e177 Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=3.1638
Task=72cf9a29-193b-4786-aba3-5a0ef7fb0611 Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=3.1731
Task=901ed575-3da7-4952-9cea-0dcdf16bf5a2 Index=5 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=3.0059
Task=c15b284b-e7c6-45fc-9a08-a6fe8b1af282 Index=6 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.9743
Task=eb90f5b4-0085-4c97-9ff7-dd2f225441d1 Index=7 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.9306
Task=98bed752-1caa-4fe1-9bd2-acb205ad5072 Index=8 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.8952
Task=6304c39f-3007-40c8-912e-95d30f7c95a9 Index=9 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.6518
Task=d7c21e2c-8903-4b31-8183-15da65c851a0 Index=10 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.6227
Task=4a726586-a489-4e56-b67b-0c3aa13313cd Index=11 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.5982
Task=43110956-a002-457c-a3a9-279b6cad18b2 Index=12 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.7712
Task=773b889b-52c0-4bd9-a039-70f7abb936d0 Index=13 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.7097
Task=638e3847-faae-49e8-819b-068a2953020a Index=14 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.8458
Task=c184623f-0e54-4d85-a41a-6e1a79ee03d3 Index=15 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.9975
Task=a41067a4-7980-4a60-bd80-70582c8500cd Index=16 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.9773
Task=8b95a1ef-3f77-4cfe-ac2a-01c62e816d4d Index=17 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=2.8930
Generated tasks: 18
Accepted responses: 18
Accepted unique task identifiers: 18
Records covered by worker results: 18
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 18
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 4.9852
Partition time (ms): 46.4293
Scheduling time (ms): 40.7274
Merge time (ms): 1.5352
Global detection time (ms): 7.5331
Total analysis time (ms): 96.6246
Reference verification time (ms): 15.9999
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
Execution Time: 96.625 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-cross-fork_join.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Standard error:
```text
Invalid records skipped: 1
```
Attack group starting at task 0 successful workers: arqam-worker-a, arqam-worker-b, arqam-worker-c
Attack group starting at task 5 successful workers: arqam-worker-a, arqam-worker-b, arqam-worker-c
Attack group starting at task 10 successful workers: arqam-worker-a, arqam-worker-b, arqam-worker-c
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-cross-fork_join.txt
Exported report SHA256: BAA1E05284A1B4D1311F80D8F508F5BA5E96F97CA1554220E6D28A8BD8B20E45

#### brute_force

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/brute_force.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 2
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 0
Task=765732c8-3dcb-4ccc-82c1-276b3a2b2c10 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=16.1545
Task=ecc730af-ee0b-460f-b704-14c5a0db3179 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=16.2370
Task=991fc79e-22a0-412f-b5e3-abba878053f4 Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=16.2300
Generated tasks: 3
Accepted responses: 3
Accepted unique task identifiers: 3
Records covered by worker results: 6
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 3
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 3.3855
Partition time (ms): 43.8476
Scheduling time (ms): 24.3551
Merge time (ms): 1.0659
Global detection time (ms): 6.2846
Total analysis time (ms): 75.9609
Reference verification time (ms): 16.6027
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (FORK_JOIN)
Total Logs: 6
Valid Logs: 6
Successful Logins: 0
Failed Logins: 6
Invalid Logs: 0
Total Alerts: 3
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.50 | Failed attempts: 6 | Repeated failed logins from one IP
2. [HIGH] TARGETED_ACCOUNT | Target: admin | Failed attempts: 6 | Repeated failed logins against an account
3. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.50 | admin | Failed attempts: 6 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 75.961 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-brute_force.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-brute_force.txt
Exported report SHA256: 5B62FD3E241968B834F327B8DB4EC6D5CCAF6141243B9D12F3AB5A7C2710505A

#### distributed_attack

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/distributed_attack.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 2
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 0
Task=2b84ded7-3960-4f18-8e7f-888712c7deb0 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=15.9814
Task=26628a97-0bf3-4aad-aa5b-c8612404ee9e Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=15.9870
Task=7888da53-d5dc-4b99-974d-d538e32d2f30 Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=16.0098
Generated tasks: 3
Accepted responses: 3
Accepted unique task identifiers: 3
Records covered by worker results: 5
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 3
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 3.3134
Partition time (ms): 43.9802
Scheduling time (ms): 23.7344
Merge time (ms): 1.1488
Global detection time (ms): 7.0604
Total analysis time (ms): 76.5500
Reference verification time (ms): 15.0999
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (FORK_JOIN)
Total Logs: 5
Valid Logs: 5
Successful Logins: 0
Failed Logins: 5
Invalid Logs: 0
Total Alerts: 1
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] TARGETED_ACCOUNT | Target: root | Failed attempts: 5 | Repeated failed logins against an account
----------------------------------------
Execution Time: 76.550 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-distributed_attack.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-distributed_attack.txt
Exported report SHA256: F5D6B3AA453E585AE593FC2BB984BEA43BA1365312CCCEDE1ECCB69E25CF6105

#### invalid_records

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/invalid_records.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 2
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 4
Task=9da93800-6781-4a4a-bfaf-b847c5c0f4de Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=21.0293
Task=52efe3c9-6054-427b-a975-7e8cf9042fae Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=20.2261
Generated tasks: 2
Accepted responses: 2
Accepted unique task identifiers: 2
Records covered by worker results: 3
Participating workers: 2
Successful worker IDs: [arqam-worker-a, arqam-worker-b]
Total attempts: 2
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 2
CSV read time (ms): 5.0787
Partition time (ms): 69.1898
Scheduling time (ms): 34.1672
Merge time (ms): 1.2025
Global detection time (ms): 7.4614
Total analysis time (ms): 112.6619
Reference verification time (ms): 2.3979
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (FORK_JOIN)
Total Logs: 7
Valid Logs: 2
Successful Logins: 1
Failed Logins: 1
Invalid Logs: 5
Total Alerts: 0
----------------------------------------
SECURITY ALERTS
----------------------------------------
No suspicious activity detected.
----------------------------------------
Execution Time: 112.662 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-invalid_records.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Standard error:
```text
Invalid records skipped: 4
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-invalid_records.txt
Exported report SHA256: C06FEAAAF3BC6AEFAAE9C5030308A664DB700C441D2A20D74A07C050A575FFDE

#### normal_logins

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/normal_logins.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 2
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 0
Task=265dda26-a390-4502-99b1-23d961306ba0 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=17.7167
Task=498363c9-81d5-4e41-a619-d5d9cb67b5e2 Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=17.7104
Task=25563a6a-978d-4023-b9c0-1db260d67e23 Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=17.7246
Task=9dd0df2e-5625-4b9d-93e2-dc2ea50f7642 Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=3.2114
Task=28b604d1-0adf-47d7-af0d-efbbbfc9bf0c Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=3.1289
Generated tasks: 5
Accepted responses: 5
Accepted unique task identifiers: 5
Records covered by worker results: 10
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 5
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 4.0330
Partition time (ms): 48.7233
Scheduling time (ms): 30.0965
Merge time (ms): 1.9266
Global detection time (ms): 7.4351
Total analysis time (ms): 88.9937
Reference verification time (ms): 1.6351
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (FORK_JOIN)
Total Logs: 10
Valid Logs: 10
Successful Logins: 8
Failed Logins: 2
Invalid Logs: 0
Total Alerts: 0
----------------------------------------
SECURITY ALERTS
----------------------------------------
No suspicious activity detected.
----------------------------------------
Execution Time: 88.994 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-normal_logins.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-normal_logins.txt
Exported report SHA256: A5541140E20BC4A0E2AAC8DFC2E116190C4B6F43CCA655BBDD51A3546E9A1872

#### password_spraying

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/password_spraying.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 2
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 0
Task=f41a5615-808b-4ccb-af0b-08a86b4b9a09 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=16.4644
Task=7b1db37a-cbbc-4831-aab2-35b5ad68b62f Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=16.4697
Task=718557e0-d4d1-43d0-894b-54f0e828cd76 Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=16.4649
Generated tasks: 3
Accepted responses: 3
Accepted unique task identifiers: 3
Records covered by worker results: 5
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 3
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 3.5948
Partition time (ms): 48.8675
Scheduling time (ms): 26.1340
Merge time (ms): 1.0594
Global detection time (ms): 8.1672
Total analysis time (ms): 84.5862
Reference verification time (ms): 17.2517
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (FORK_JOIN)
Total Logs: 5
Valid Logs: 5
Successful Logins: 0
Failed Logins: 5
Invalid Logs: 0
Total Alerts: 1
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.77 | Failed attempts: 5 | Repeated failed logins from one IP
----------------------------------------
Execution Time: 84.586 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-password_spraying.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-password_spraying.txt
Exported report SHA256: 855F923C3B98C7DF8D5CB5182FC79BE7DF040D1C7CEF11AA366F54BA8C24D798

#### threshold_boundary

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/threshold_boundary.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 2
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 0
Task=ecb6bf45-4caf-4804-975f-e5da2a714871 Index=0 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=17.8926
Task=bda0c701-1296-470b-9945-f1510a8b12ab Index=1 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=17.8184
Task=fedc7ad1-1a82-4111-8a9c-d183794adbef Index=2 Attempt=1 Worker=arqam-worker-c Outcome=SUCCESS ExchangeMs=17.8687
Task=f41d8cd8-f40a-4522-a520-2cd3349bd690 Index=3 Attempt=1 Worker=arqam-worker-a Outcome=SUCCESS ExchangeMs=2.8226
Task=7ba0b280-951e-4185-a98c-7f1bfba51ab8 Index=4 Attempt=1 Worker=arqam-worker-b Outcome=SUCCESS ExchangeMs=2.8047
Generated tasks: 5
Accepted responses: 5
Accepted unique task identifiers: 5
Records covered by worker results: 9
Participating workers: 3
Successful worker IDs: [arqam-worker-a, arqam-worker-b, arqam-worker-c]
Total attempts: 5
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 3
CSV read time (ms): 6.0565
Partition time (ms): 51.1076
Scheduling time (ms): 31.1869
Merge time (ms): 1.4442
Global detection time (ms): 7.8797
Total analysis time (ms): 92.0660
Reference verification time (ms): 20.7852
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (FORK_JOIN)
Total Logs: 9
Valid Logs: 9
Successful Logins: 0
Failed Logins: 9
Invalid Logs: 0
Total Alerts: 3
----------------------------------------
SECURITY ALERTS
----------------------------------------
1. [HIGH] SUSPICIOUS_IP | Target: 203.0.113.20 | Failed attempts: 5 | Repeated failed logins from one IP
2. [HIGH] TARGETED_ACCOUNT | Target: user2 | Failed attempts: 5 | Repeated failed logins against an account
3. [HIGH] BRUTE_FORCE_BURST | Target: 203.0.113.20 | user2 | Failed attempts: 5 | failureThreshold + " or more failures within 60 seconds"
----------------------------------------
Execution Time: 92.066 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-threshold_boundary.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-threshold_boundary.txt
Exported report SHA256: 9B454F4F40F52E58EE56FBA2ECC3B7A105FDEFEC74B6BF75DE34D7D3BED494D2

#### empty

Exit code: 0
```text
===== DSLA DISTRIBUTED COORDINATOR =====
Dataset: datasets/testing/phase6_empty.csv
Configured workers: 3
Worker mode: FORK_JOIN
Partition size: 16
Worker parallelism: 4
Task threshold: 16
Failure threshold: 5
Maximum concurrency: 3
Maximum attempts per task: 3
Reader invalid records: 0
Generated tasks: 0
Accepted responses: 0
Accepted unique task identifiers: 0
Records covered by worker results: 0
Participating workers: 0
Successful worker IDs: []
Total attempts: 0
Failed attempts: 0
Retry attempts: 0
Worker reassignments: 0
Ignored duplicate responses: 0
Peak concurrent exchanges: 0
CSV read time (ms): 3.4591
Partition time (ms): 0.6588
Scheduling time (ms): 0.8019
Merge time (ms): 0.4496
Global detection time (ms): 1.2223
Total analysis time (ms): 3.5808
Reference verification time (ms): 1.2704
Structured security equivalence: true
========================================
 DISTRIBUTED SECURITY LOG ANALYZER
========================================
Execution Mode: Distributed (FORK_JOIN)
Total Logs: 0
Valid Logs: 0
Successful Logins: 0
Failed Logins: 0
Invalid Logs: 0
Total Alerts: 0
----------------------------------------
SECURITY ALERTS
----------------------------------------
No suspicious activity detected.
----------------------------------------
Execution Time: 3.581 ms
========================================
Report saved: results\phase-06\arqam\integration\20261207-211938-44f60844\healthy-empty.txt
DISTRIBUTED ANALYSIS COMPLETE
```
Exported report: results/phase-06/arqam/integration/20261207-211938-44f60844/healthy-empty.txt
Exported report SHA256: 40CC2DB86243A83EFFE07B558A477644B1ED2C930EE52E1BAE5347EDE18100A1

Completed configurations: 13
**Scenario status: PASS**

## Scenario: offline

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

## Scenario: rejected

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

## Scenario: exhausted

### Exhausted independent-JVM experiment

Date: 2026-12-07T21:22:31.5880637+05:00
Run ID: 20261207-211938-44f60844
Source commit: a3d103f0e3dc25d0058a1ee00d42696bb5115036
Fingerprint: 7D2C7512812353E3D9CD8022D6B727B36282D0DA97CAE7EC921F88E6FE72EB54
Registry: arqam-worker-a@127.0.0.1:5001,arqam-worker-b@127.0.0.1:5002,arqam-worker-c@127.0.0.1:5003

| Listening address | Port | PID |
|---|---:|---:|
No listening workers on the selected ports.

#### cross-fork_join

Exit code: 1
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
Task=d9d2efa9-7d3c-4a14-af50-444406a7205e Index=1 Attempt=1 Worker=arqam-worker-b Outcome=IO_ERROR ExchangeMs=9.8509
Task=d9d2efa9-7d3c-4a14-af50-444406a7205e Index=1 Attempt=2 Worker=arqam-worker-c Outcome=IO_ERROR ExchangeMs=0.9712
Task=d9d2efa9-7d3c-4a14-af50-444406a7205e Index=1 Attempt=3 Worker=arqam-worker-a Outcome=IO_ERROR ExchangeMs=0.8161
Exhausted task: d9d2efa9-7d3c-4a14-af50-444406a7205e
DISTRIBUTED ANALYSIS FAILED: retry budget exhausted
```
Standard error:
```text
Invalid records skipped: 1
Exception in thread "main" com.dsla.distributed.scheduler.TaskExecutionException: Task d9d2efa9-7d3c-4a14-af50-444406a7205e exhausted 3 attempt(s)
	at com.dsla.distributed.scheduler.DistributedScheduler.executeTask(DistributedScheduler.java:196)
	at com.dsla.distributed.scheduler.DistributedScheduler.lambda$submit$1(DistributedScheduler.java:142)
	at java.base/java.util.concurrent.FutureTask.run(FutureTask.java:264)
	at java.base/java.util.concurrent.Executors$RunnableAdapter.call(Executors.java:539)
	at java.base/java.util.concurrent.FutureTask.run(FutureTask.java:264)
	at java.base/java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1136)
	at java.base/java.util.concurrent.ThreadPoolExecutor$Worker.run(ThreadPoolExecutor.java:635)
	at java.base/java.lang.Thread.run(Thread.java:840)
Caused by: java.net.ConnectException: Connection refused: getsockopt
	at java.base/sun.nio.ch.Net.pollConnect(Native Method)
	at java.base/sun.nio.ch.Net.pollConnectNow(Net.java:684)
	at java.base/sun.nio.ch.NioSocketImpl.timedFinishConnect(NioSocketImpl.java:547)
	at java.base/sun.nio.ch.NioSocketImpl.connect(NioSocketImpl.java:602)
	at java.base/java.net.SocksSocketImpl.connect(SocksSocketImpl.java:351)
	at java.base/java.net.Socket.connect(Socket.java:633)
	at com.dsla.distributed.coordinator.WorkerClient.exchange(WorkerClient.java:225)
	at com.dsla.distributed.coordinator.WorkerClient.exchange(WorkerClient.java:107)
	at com.dsla.distributed.scheduler.DistributedScheduler.executeTask(DistributedScheduler.java:163)
	... 7 more
```

Completed configurations: 1
**Scenario status: PASS**

## Validation scope

- 13 healthy CLI configurations (sample and cross-worker fixture in all modes, six legacy datasets, and an empty dataset).
- One unavailable-worker recovery, one explicit remote rejection recovery, and one expected retry-exhaustion failure.
- 15 successful complete analyses with full structured sequential comparison; one expected failure.
- Independent worker JVMs on localhost only; real LAN validation and 100,000-record remote benchmarking remain pending.
- Total analysis timing excludes CSV reading, optional sequential verification and report I/O. No performance speedup is asserted.
- Remaining worker listeners: 0

**Validation status: PASS**
