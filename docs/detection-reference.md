# Detection and Input Reference

Batch analysis expects a UTF-8 CSV header and four comma-separated fields. Field values use the log's local time convention.

~~~csv
timestamp,ip,username,status
2026-12-10 08:00:00,192.0.2.1,alice,FAILED
2026-12-10 08:00:10,192.0.2.1,alice,SUCCESS
~~~

The parser accepts `SUCCESS` and `FAILED` case-insensitively. Keep commas and embedded newlines out of fields. Retain reader-invalid counts when comparing results across engines.

| Rule | Batch behavior |
| --- | --- |
| Suspicious IP | Counts repeated failures from the same address across the input |
| Targeted account | Counts repeated failures against the same account across the input |
| Brute-force burst | Finds threshold-size failure bursts from one IP against one account within 60 seconds |
| Successful login after failures | Correlates a success with earlier failures for the same address and user |
| Password spraying | Counts distinct failed target accounts per source address in the spray window |
| Distributed brute force | Counts distinct failed source addresses per target account in the configured window |
| Unusual login time | Flags successful logins outside the configured expected hours |

The first three rules run in standard batch analysis. Enable the remaining rules with `advanced-detection` or `advanced-detection-parallel`. The three correlation windows are independently configurable and include their endpoints. The parallel command preserves correlations across batches. The expected-hours range includes its start and excludes its end.

The live monitor reports threshold crossings and success-after-failure events as records arrive. Its per-rule windows and capacity are independent of the standard batch result. Read [Phase 13 scoring](phase-13-advanced-detection.md), [Phase 14 parallel execution](phase-14-parallel-optimization.md), and the [monitor guide](phase-18-realtime-monitoring.md).
