# DSLA Architecture

The seven batch engines accept the same authentication data and produce the same security result. Execution statistics vary by engine. The benchmark compares security fields against the sequential baseline before reporting performance.

```mermaid
flowchart LR
    CSV["Authentication CSV"] --> Reader["LogReader and LogParser"]
    Reader --> Batch["Parsed records"]
    Batch --> Local["Sequential, Thread/Runnable, Producer–Consumer, Fork/Join"]
    Batch --> Dist["Distributed coordinator and workers"]
    Batch --> MPI["MPJ ranks"]
    Batch --> GPU["Java CUDA adapter and native engine"]
    Local --> Rules["Complete security result"]
    Dist --> Rules
    MPI --> Rules
    GPU --> Rules
    Rules --> Reports["Reports and desktop views"]
    Rules --> Validator["Sequential equivalence check"]
    CSV --> Monitor["File follower and bounded event queue"]
    Monitor --> Live["Incremental rule workers"]
    Live --> Snapshots["Live alerts and snapshots"]
```

## Processing boundaries

| Layer | Responsibility |
| --- | --- |
| Ingestion | Parse the CSV header and records, preserve valid input order, and account for invalid records |
| Local execution | Partition or queue local work and combine statistics with complete-input detection |
| Distributed execution | Assign indexed tasks, retry failed exchanges, and validate coverage before global aggregation |
| MPI execution | Exchange task frames across ranks, combine metrics, and validate rank results at the coordinator |
| CUDA execution | Run native device counting and return validated statistics to Java for global detection |
| Live execution | Follow ordered file records, keep bounded event-time windows, and emit alert events |
| Reporting | Present security findings separately from timing, coverage, and profiling evidence |

Global batch rules can correlate activity across partitions. The advanced parallel mode decodes batches and evaluates independent rule work concurrently while preserving cross-batch correlation. The live monitor records threshold crossings and recovery events, with limits defined by its retained event windows.

See the [runtime flows](architecture-runtime-flows.md), [engine commands](execution-guide.md), and [detection reference](detection-reference.md).
