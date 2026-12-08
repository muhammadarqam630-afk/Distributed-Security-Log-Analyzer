# DSLA final comparative results — Mahnoor Fatima

Recorded: 2026-12-08T17:26:55.528949+00:00
Host: SaaD
Source revision: 4d0428d32295ee5de46da2dd75a8a74875cbee3a

Fresh local comparison configurations: 3. Verified imported MPI configurations: 12. CUDA source CSVs inventoried: 6. Graphs: 13.
Normalized engines: DISTRIBUTED, FORK_JOIN, MPI, MULTITHREADED, PRODUCER_CONSUMER, SEQUENTIAL. Matched baseline engines: DISTRIBUTED, FORK_JOIN, MPI, MULTITHREADED, PRODUCER_CONSUMER, SEQUENTIAL.
Unified MPI/adapter smoke: PASS: Java facade and unified Main MPI command, four multicore ranks.

## Measured performance

|Engine|Records|Units|Environment|Scope|Median ms|Speedup|Efficiency|
|---|---:|---:|---|---|---:|---:|---:|
|SEQUENTIAL|1000|1 thread|mahnoor-saad|parsed_to_global|3.7030|1.0000|1.0000|
|MULTITHREADED|1000|4 thread|mahnoor-saad|parsed_to_global|12.0507|0.3073|0.0768|
|PRODUCER_CONSUMER|1000|5 thread|mahnoor-saad|parsed_to_global|15.5123|0.2387|0.0477|
|FORK_JOIN|1000|4 thread|mahnoor-saad|parsed_to_global|8.8215|0.4198|0.1049|
|DISTRIBUTED|1000|2 worker|mahnoor-saad|parsed_to_global|56.0220|0.0661|0.0330|
|SEQUENTIAL|10000|1 thread|mahnoor-saad|parsed_to_global|8.8528|1.0000|1.0000|
|MULTITHREADED|10000|4 thread|mahnoor-saad|parsed_to_global|11.6401|0.7605|0.1901|
|PRODUCER_CONSUMER|10000|5 thread|mahnoor-saad|parsed_to_global|24.9547|0.3548|0.0710|
|FORK_JOIN|10000|4 thread|mahnoor-saad|parsed_to_global|22.7678|0.3888|0.0972|
|DISTRIBUTED|10000|2 worker|mahnoor-saad|parsed_to_global|60.5823|0.1461|0.0731|
|SEQUENTIAL|100000|1 thread|mahnoor-saad|parsed_to_global|75.1476|1.0000|1.0000|
|MULTITHREADED|100000|4 thread|mahnoor-saad|parsed_to_global|80.0954|0.9382|0.2346|
|PRODUCER_CONSUMER|100000|5 thread|mahnoor-saad|parsed_to_global|126.1956|0.5955|0.1191|
|FORK_JOIN|100000|4 thread|mahnoor-saad|parsed_to_global|97.8605|0.7679|0.1920|
|DISTRIBUTED|100000|2 worker|mahnoor-saad|parsed_to_global|256.8002|0.2926|0.1463|
|MPI|1000|1 rank|mahnoor-saad|parsed_to_global|8.5371|0.4338|0.4338|
|MPI|1000|2 rank|mahnoor-saad|parsed_to_global|8.4870|0.4363|0.2182|
|MPI|1000|4 rank|mahnoor-saad|parsed_to_global|10.0174|0.3697|0.0924|
|MPI|10000|1 rank|mahnoor-saad|parsed_to_global|27.4422|0.3226|0.3226|
|MPI|10000|2 rank|mahnoor-saad|parsed_to_global|45.9162|0.1928|0.0964|
|MPI|10000|4 rank|mahnoor-saad|parsed_to_global|75.9038|0.1166|0.0292|
|MPI|100000|1 rank|mahnoor-saad|parsed_to_global|122.6922|0.6125|0.6125|
|MPI|100000|2 rank|mahnoor-saad|parsed_to_global|184.1980|0.4080|0.2040|
|MPI|100000|4 rank|mahnoor-saad|parsed_to_global|195.7200|0.3840|0.0960|
|MPI|1000|8 rank|mahnoor-saad|parsed_to_global|19.5228|0.1897|0.0237|
|MPI|10000|8 rank|mahnoor-saad|parsed_to_global|83.6097|0.1059|0.0132|
|MPI|100000|8 rank|mahnoor-saad|parsed_to_global|254.6962|0.2950|0.0369|

## Interpretation

Speedup = matched sequential median / engine median. Efficiency = speedup / nominal thread, worker or rank count; these unit types are not interchangeable. Throughput = records / elapsed seconds. Amdahl’s Law gives an ideal bound 1/(s+(1-s)/p); network, synchronization and memory overhead can make real speedup smaller. No serial fraction is inferred without a suitable model.

Local timing starts after parsing and ends after global aggregation, excludes startup and validation; MPI historical multicore measurements use the same broad boundary but a separate JVM/session. The comparison is exploratory, not a synchronized CPU/GPU trial. Socket/MPI non-compute residual includes coordination, serialization, waiting and aggregation; it is not pure wire time. CUDA kernel or transfer metrics retain original names/units and are not mixed with parsed-to-global times. Missing timings are blank, not zero.

## Evidence and limitations

- Historical Phase 6/7 evidence: 5 source files inventoried separately. See historical-inventory.csv and historical-source-summaries.csv.
- 8 original CUDA validation documents inventoried; review source evidence for exact outcomes.
- CUDA raw-to-median audit: 0 matching metrics of 1 audit rows. See cuda-median-audit.csv; this does not establish full security equivalence.
- CUDA legacy raw/median files are retained with source hashes/columns. No verified matching full-fingerprint exchange format was found; CUDA is excluded from the normalized seven-engine table.
- Genuine two-host niodev MPI remains unverified.
- Phase 6 manual fault experiments and remote hardware evidence were omitted.
- GPU and CPU cross-host comparisons are descriptive only; speedup requires the same environment and timing scope.
- MPI weighted configurations remain in Phase 7 summaries; the common table imports equal allocation only.

- [Environment](../environment/environment.json)
- [Normalized raw measurements](../comparison/normalized-raw.csv)
- [Normalized medians](../comparison/summary.csv)
- [Historical source summaries](../comparison/historical-source-summaries.csv)
- [CUDA original-source inventory](../cuda/cuda-inventory.csv)
- [CUDA original median metrics](../cuda/cuda-source-metrics.csv)
- [CUDA raw-to-median audit](../cuda/cuda-median-audit.csv)
- [CUDA original validation documents](../cuda/cuda-validation-inventory.csv)

![01-median_ms](../graphs/01-median_ms.png)
![01-records_per_second](../graphs/01-records_per_second.png)
![01-speedup](../graphs/01-speedup.png)
![02-median_ms](../graphs/02-median_ms.png)
![02-records_per_second](../graphs/02-records_per_second.png)
![02-speedup](../graphs/02-speedup.png)
![03-median_ms](../graphs/03-median_ms.png)
![03-records_per_second](../graphs/03-records_per_second.png)
![03-speedup](../graphs/03-speedup.png)
![cuda-01](../graphs/cuda-01.png)
![cuda-02](../graphs/cuda-02.png)
![cuda-03](../graphs/cuda-03.png)
![cuda-04](../graphs/cuda-04.png)
