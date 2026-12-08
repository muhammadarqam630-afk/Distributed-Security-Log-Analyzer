# DSLA final comparative results — Mahnoor Fatima

Recorded: 2026-12-08T17:27:47.087495+00:00
Host: SaaD
Source revision: 5e4bd50bcfaefbe9de58089a737e49a3f8f9c052

Fresh local comparison configurations: 0. Verified imported MPI configurations: 12. CUDA source CSVs inventoried: 6. Graphs: 4.
Normalized engines: MPI. Matched baseline engines: none.
Unified MPI/adapter smoke: PASS: Java facade and unified Main MPI command, four multicore ranks.

## Measured performance

|Engine|Records|Units|Environment|Scope|Median ms|Speedup|Efficiency|
|---|---:|---:|---|---|---:|---:|---:|
|MPI|1000|1 rank|mahnoor-saad|parsed_to_global|8.5371|—|—|
|MPI|1000|2 rank|mahnoor-saad|parsed_to_global|8.4870|—|—|
|MPI|1000|4 rank|mahnoor-saad|parsed_to_global|10.0174|—|—|
|MPI|10000|1 rank|mahnoor-saad|parsed_to_global|27.4422|—|—|
|MPI|10000|2 rank|mahnoor-saad|parsed_to_global|45.9162|—|—|
|MPI|10000|4 rank|mahnoor-saad|parsed_to_global|75.9038|—|—|
|MPI|100000|1 rank|mahnoor-saad|parsed_to_global|122.6922|—|—|
|MPI|100000|2 rank|mahnoor-saad|parsed_to_global|184.1980|—|—|
|MPI|100000|4 rank|mahnoor-saad|parsed_to_global|195.7200|—|—|
|MPI|1000|8 rank|mahnoor-saad|parsed_to_global|19.5228|—|—|
|MPI|10000|8 rank|mahnoor-saad|parsed_to_global|83.6097|—|—|
|MPI|100000|8 rank|mahnoor-saad|parsed_to_global|254.6962|—|—|

## Interpretation

Speedup = matched sequential median / engine median. Efficiency = speedup / nominal thread, worker or rank count; these unit types are not interchangeable. Throughput = records / elapsed seconds. Amdahl’s Law gives an ideal bound 1/(s+(1-s)/p); network, synchronization and memory overhead can make real speedup smaller. No serial fraction is inferred without a suitable model.

Local timing starts after parsing and ends after global aggregation, excludes startup and validation; MPI historical multicore measurements use the same broad boundary but a separate JVM/session. The comparison is exploratory, not a synchronized CPU/GPU trial. Socket/MPI non-compute residual includes coordination, serialization, waiting and aggregation; it is not pure wire time. CUDA kernel or transfer metrics retain original names/units and are not mixed with parsed-to-global times. Missing timings are blank, not zero.

## Evidence and limitations

- Fresh local five-engine benchmark omitted; historic Phase 6 evidence remains separate and is not assigned retroactive dataset hashes.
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

![cuda-01](../graphs/cuda-01.png)
![cuda-02](../graphs/cuda-02.png)
![cuda-03](../graphs/cuda-03.png)
![cuda-04](../graphs/cuda-04.png)
