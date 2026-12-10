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
Per-worker workload distributions remain unmeasured.
