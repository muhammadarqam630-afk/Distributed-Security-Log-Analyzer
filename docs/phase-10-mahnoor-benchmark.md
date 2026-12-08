# Phase 10 — Comparative performance measurement

The new Java `ComparisonMain` invokes the actual sequential, runnable multithreaded, bounded producer-consumer, Fork/Join and production Java TCP distributed analyzer classes. The Python orchestration starts real TCP worker JVMs bound only to 127.0.0.1 on available ports, checks readiness, and terminates those processes in a finally block. No administrator rights, LAN firewall rules, or additional GPU tools are required.

For each clean deterministic input (default 1000, 10000 and 100000 records), rotate the five-engine order across two warm-up and five measured iterations. Compute the sequential reference independently and require complete ResultValidator equivalence plus the stable MPI security SHA-256 for every warm-up and measured result. Record the dataset hash before/after processing. Time the parsed-records-to-global-result boundary, including per-engine task planning, thread operations, serialization and global detection as applicable; exclude file loading, worker startup, correctness comparison and report writing. Reject unexpected TCP retries in healthy performance measurements. Malformed/empty input remains covered by previous phase tests and the new reference tests; do not use it as a clean performance benchmark.

Revalidate existing Phase 7 equal-allocation measured runs against original input hashes and independently computed sequential fingerprints, exact rank/run coverage and the observed host. Weighted MPI data remains in the original Phase 7 summaries. Use `--reuse-only` to skip new comparisons; historical Phase 6 and 7 data will be retained separately, but legacy Phase 6 files are not assigned a retrospective dataset hash.

The default fresh run uses four local threads and two loopback workers. Optional additional runs can use `--threads 2 --workers 1` or `--threads 8 --workers 4`; do not combine repeated configurations as if they were one session. `--sizes`, `--warmups`, `--runs` allow controlled sensitivity checks. MPJ multicore ranks are not LAN nodes. GPU data originates on Arqam's computer; keep it separate unless exact environment, dataset, threshold, fingerprint, scope and sampling policy match. Even on the same host, historical MPI and fresh Java measurements are exploratory comparisons across separate sessions.

- Speedup = sequential median / engine median, only with a matched baseline.
- Efficiency = speedup / nominal units (label thread, worker or rank); no GPU occupancy inference.
- Throughput = record count / measured seconds.
- Non-compute residual = elapsed minus the longest accumulated worker/rank compute duration, not pure network transfer.
- Amdahl bound = 1/(s+(1-s)/p), where s is a serial fraction. Hardware, communication, serialization, aggregation and JVM overhead constrain real performance; no guessed serial fraction is used.
- Missing measurements remain blank; original GPU H2D/D2H/kernel metrics remain in the source reports, not substituted for end-to-end runtime.
