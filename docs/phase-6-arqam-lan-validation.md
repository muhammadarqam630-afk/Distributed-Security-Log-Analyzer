
# Phase 6 - Physical LAN validation

**Evidence review commit:** 40d8d140cbda3dfde61c73623387c0a9d2921835

The following results are reconstructed from the saved coordinator outputs. The review commit identifies the evidence checkout, not necessarily the original build commit.

| Dataset | Mode | Total records | Workers | Retries | Alerts | Structured equivalence | Output SHA-256 |
|---|---|---:|---:|---:|---:|---|---|
| sample | SEQUENTIAL | 112 | 2 | 0 | 9 | True | 2E27DFCFBE0355981E27195C094FB22969CDD71B809D319B9F9B2FF78457E83A |
| sample | MULTITHREADED | 112 | 2 | 0 | 9 | True | 87BCF25934B9A09CF614B98238FCCA5CDBF37930781C2B5CD39283898EFD795F |
| sample | FORK_JOIN | 112 | 2 | 0 | 9 | True | 9442AA7FCD92B134983FF85415621AF894F360F21A5CCFCD8B77F7AD7F85C89D |
| cross-worker | SEQUENTIAL | 19 | 2 | 0 | 5 | True | 71DAFA27A70A786179A18134985AB7F3E68BF34E120DD8349C236DFC38465A8F |
| cross-worker | MULTITHREADED | 19 | 2 | 0 | 5 | True | 81C465E934916DB554A08B58D70FA292B8184EBA33F65A6FA4AACD0C6132C965 |
| cross-worker | FORK_JOIN | 19 | 2 | 0 | 5 | True | 6E7F4ED99C50522B63CA412767EB6F5FE7635384A40A4A4E7C2FC18794C18A3D |
| large | SEQUENTIAL | 100000 | 2 | 0 | 90 | True | B931AAF3CEA74BE40043AEE06D447BAD2A5B07C6DFBAD5DBABFAF2021C3467D3 |
| large | MULTITHREADED | 100000 | 2 | 0 | 90 | True | 70E3DA09D3B6F531B3BCF20BC6A235DBBE786531FCA92FFA17457B79C16AFF54 |
| large | FORK_JOIN | 100000 | 2 | 0 | 90 | True | DA0F19DDCD80AB482625E9156FD3E6031ADC9E3481AA6B981D0727403D1B7F4F |

## Remote worker outage recovery

- Accepted final records: 19
- Security alerts: 5
- Participating workers: 1
- Retry attempts: 9
- Failed attempts: 9
- Structured security equivalence: true

Healthy executions: 9; total records across healthy executions: 300393.

## Raw evidence

[LAN CSV and raw outputs](../results/phase-06/arqam/lan/)

![49-lan-connectivity](screenshots/phase-06/arqam/49-lan-connectivity.png)

![50-lan-healthy-validation](screenshots/phase-06/arqam/50-lan-healthy-validation.png)

![51-lan-cross-worker-alerts](screenshots/phase-06/arqam/51-lan-cross-worker-alerts.png)

![52-lan-worker-recovery](screenshots/phase-06/arqam/52-lan-worker-recovery.png)

Physical topology and firewall cleanup are participant-reported and supported by screenshots; this script checks file presence and recorded outputs, not live network state.

**Validation status: PASS**
