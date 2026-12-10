# Comparative benchmark analysis

Phase 14 ran four standard modes at 1, 2, 4 and 8 requested workers on 20,000 generated input records. All 80 measured trials matched the sequential security findings. Heap values describe two process-wide snapshots per sample. They can be affected by garbage collection and should not be treated as allocation volume.

Phase 16 recorded 380 rank-local MPJ observations. With identical local work, the two-rank blocking and non-blocking medians were 387.0 and 474.3 µs for 1,024 integers, versus 451.8 and 335.9 µs for 16,384. The new trials were multicore. The prior LAN execution remains separate.

Phase 17’s archived RTX 4050 trials showed an observed 9.760 µs copy/kernel overlap. At one million records the one-stream and two-stream native medians were 713.050 and 719.566 ms. This workload demonstrates that event overlap can coexist with longer process latency.

[Phase 20’s performance dashboard](https://github.com/muhammadarqam630-afk/Distributed-Security-Log-Analyzer/pull/51) keeps engine, dataset, scope and environment alongside the measurements. Compare only matching datasets, scopes and environments.
