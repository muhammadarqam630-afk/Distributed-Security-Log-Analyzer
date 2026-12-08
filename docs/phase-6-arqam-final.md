# Phase 6 - Distributed Security Log Analyzer (Arqam)

## Objective and implementation

The Java implementation distributes authentication-log partitions across independent TCP worker JVMs. It supports sequential, multithreaded and Fork/Join processing inside workers, bounded coordinator concurrency, timeout handling, retry rotation, task reassignment and at-most-once result acceptance within one scheduling operation.

```mermaid
flowchart TD
    A[CSV and LogReader] --> B[TaskPartitioner]
    B --> C[DistributedScheduler]
    C --> D[Local worker JVM]
    C --> E[Remote worker JVM]
    D --> F[TaskResultLedger]
    E --> F
    F --> G[DistributedResultAggregator]
    A --> H[Global failed-event history]
    H --> G
    G --> I[AnalysisResult and security report]
```

Remote statistics are merged and global threat detection retains the original failed-login timestamps. Reader-invalid rows are counted once. Reference verification compares structured security fields, not execution time. The protocol is not TLS-protected or cryptographically authenticated; use synthetic data on authorized private networks only. Retries can repeat remote computation; only accepted results are deduplicated. Fixed rotation is not adaptive load balancing. Global detection introduces serial coordinator work.

## Validation evidence

- [Coordinator validation](phase-6-arqam-coordinator-validation.md)
- [Scheduler and fault recovery](phase-6-arqam-scheduler-validation.md)
- [Full structured security equivalence](phase-6-arqam-integration-validation.md)
- [100,000-record localhost experiments](phase-6-arqam-large-validation.md)
- [Physical LAN experiments and recovery](phase-6-arqam-lan-validation.md)
- [Shared Java interfaces and execution instructions](phase-6-distributed-interface.md)
- [Screenshot evidence](screenshots/phase-06/arqam/)

The linked reports contain actual measurements and execution evidence. Localhost timings are exploratory and should not be represented as controlled speedup benchmarks. MPI and CUDA are outside this TCP implementation stage. Mahnoor's optimization and benchmark integration remain separate contributions.
