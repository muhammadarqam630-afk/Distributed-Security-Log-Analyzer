# Phase 6 - Large Dataset Localhost Validation

**Tested commit:** d17da8685f01eb5ad4647bd5f2e47e5cdab2f694

**Run ID:** 20261207-212941-a6a4138f

**Dataset SHA-256:** 35FDFAD17D242770FE70197759282ECC29A8E9F768696EC0755C186AA2A67504

**Environment:** Three independent localhost worker JVMs.

## Actual worker process information

```text

LocalAddress LocalPort OwningProcess
------------ --------- -------------
127.0.0.1         5003         22812
127.0.0.1         5002         36068
127.0.0.1         5001         29956



```

## Actual measurements

| Experiment | Group | Mode | Workers | Partition | Tasks | Peak concurrency | Analysis ms | Records/sec | Equivalent |
|---:|---|---|---:|---:|---:|---:|---:|---:|---|
| 1 | Mode | SEQUENTIAL | 3 | 1024 | 98 | 3 | 1088.5668 | 91863.91 | True |
| 2 | Mode | MULTITHREADED | 3 | 1024 | 98 | 3 | 649.668 | 153924.77 | True |
| 3 | Mode | FORK_JOIN | 3 | 1024 | 98 | 3 | 664.9417 | 150389.12 | True |
| 4 | Workers | FORK_JOIN | 1 | 1024 | 98 | 1 | 748.7164 | 133561.92 | True |
| 5 | Workers | FORK_JOIN | 2 | 1024 | 98 | 2 | 762.4922 | 131148.88 | True |
| 6 | Workers | FORK_JOIN | 3 | 1024 | 98 | 3 | 610.8643 | 163702.48 | True |
| 7 | Partition | FORK_JOIN | 3 | 256 | 391 | 3 | 855.563 | 116882.1 | True |
| 8 | Partition | FORK_JOIN | 3 | 512 | 196 | 3 | 635.8828 | 157261.68 | True |
| 9 | Partition | FORK_JOIN | 3 | 1024 | 98 | 3 | 533.2638 | 187524.45 | True |
| 10 | Partition | FORK_JOIN | 3 | 2048 | 49 | 3 | 392.5046 | 254774.08 | True |
| 11 | Partition | FORK_JOIN | 3 | 4096 | 25 | 3 | 534.8993 | 186951.08 | True |
| 12 | Repeat | FORK_JOIN | 3 | 1024 | 98 | 3 | 483.5746 | 206793.33 | True |
| 13 | Repeat | FORK_JOIN | 3 | 1024 | 98 | 3 | 509.7303 | 196182.18 | True |
| 14 | Repeat | FORK_JOIN | 3 | 1024 | 98 | 3 | 495.0624 | 201994.74 | True |
| 15 | Repeat | FORK_JOIN | 3 | 1024 | 98 | 3 | 476.7251 | 209764.5 | True |
| 16 | Repeat | FORK_JOIN | 3 | 1024 | 98 | 3 | 522.9067 | 191238.7 | True |

## Validation summary

- Configurations passed: 16
- Records processed per configuration: 100000
- Total records processed across executions: 1600000
- Complete structured equivalence: true
- Missing or duplicate accepted tasks: none
- Unexpected retries: none

Measured timings include distributed scheduling and global detection.
They exclude CSV reading, reference verification and report export.

These are independent JVM correctness and exploratory timing experiments.
They are not controlled speedup benchmarks or physical multi-computer results.

**Validation status: PASS**
