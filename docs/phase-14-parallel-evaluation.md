# Phase 14 parallel processing evaluation

The thread sweep uses the existing four-mode benchmark. It checks security
equivalence for every warm-up and measured execution before emitting the CSV.

```powershell
mvn -q -f java/pom.xml test
java -cp java/target/classes com.dsla.dataset.DatasetGenerator java/target/phase14-auth.csv 20000 99
java -cp java/target/classes com.dsla.benchmark.phase14.ParallelEvaluation java/target/phase14-auth.csv '1,2,4,8' 1024 128 5 2 5
```

[Recorded results](../results/phase-14/parallel-sweep.csv) came from a Windows
host with eight logical processors and Temurin 17.0.21.1. The generated input
SHA-256 was `824ef9f07e326b8adf5f3c603c79a61a7a2d651a7d6923283dc5a8efaab692c6`.
All 16 configuration rows passed. The sweep used two warm-ups and five
measured executions per mode at each requested parallelism.

Each group uses its own sequential median for speedup. Efficiency divides
speedup by the worker count, including the producer for producer-consumer.
Timing begins after loading the CSV. Fork/Join reports estimated steals and
leaf task counts. The other modes leave those metrics blank.

[Heap comparison](../results/phase-14/parallel-sweep-heap.csv) repeats the
same sweep with JVM heap snapshots immediately before and after each
timed execution. The CSV averages those snapshots across measured runs.
The change can be negative when garbage collection runs during a sample.
These process-wide snapshots include live data from the harness and cannot
measure peak memory, allocation volume, or the memory of individual workers.

## Workload distribution

```powershell
java -cp java/target/classes com.dsla.benchmark.phase14.WorkloadEvaluation java/target/phase14-auth.csv '1,2,4,8' 1024 128 5
```

The [worker distribution CSV](../results/phase-14/worker-distribution.csv)
records a separate run with the same input and settings. Its multithreaded
rows show static assignments from the engine's partitioner. The
producer-consumer and Fork/Join rows show observed record counts. Fork/Join
reports workers that executed leaves. Every mode and thread-count group
accounts for all 20,000 records.

At requested parallelism 8, all static partitions held 2,500 records.
The eight consumers handled between 1,476 and 4,862 each. Six Fork/Join
workers handled leaves, processing between 625 and 8,750 each. Dynamic
assignments depend on scheduling and can vary between runs.

## Optimized advanced detector

The [paired trial CSV](../results/phase-14/optimized-detector-sweep.csv)
compares Arqam's sequential and parallel advanced detectors on the same
20,000 records. Every trial passed structural comparison and every
measured trial produced the same security fingerprint across thread
ceilings. The optimized detector used 1, 2, 4, and 8 workers at the
respective ceilings. These timings cover analysis after parsing.

```powershell
foreach ($threads in 1,2,4,8) {
    java -cp java/target/classes com.dsla.benchmark.ParallelDetectionBenchmark java/target/phase14-auth.csv 5 $threads 1024 3 7
}
```

## Raw trials and HTML report

The refreshed [summary](../results/phase-14/verified-sweep.csv) and
[raw trials](../results/phase-14/verified-trials.csv) share an input
fingerprint. The raw export contains each measured trial, excluding
warm-ups. The summary adds the timing scope, speedup, efficiency and throughput.

```powershell
java -cp java/target/classes com.dsla.benchmark.phase14.ParallelEvaluation java/target/phase14-auth.csv '1,2,4,8' 1024 128 5 2 5 java/target/verified-trials.csv
python scripts/phase14_report.py results/phase-14/verified-sweep.csv java/target/phase14-report.html --workload results/phase-14/worker-distribution.csv --optimized results/phase-14/optimized-detector-sweep.csv
python -m unittest discover -s scripts -p test_phase14_report.py
```

Open the HTML report to compare local modes, heap snapshots, thread
distribution and Arqam's paired advanced detector. Treat the
worker and advanced detector CSVs as separate runs of the same workload.
