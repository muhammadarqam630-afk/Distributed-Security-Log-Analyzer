# Phase 18 Real-Time Security Log Monitoring

The monitor follows a UTF-8 authentication CSV file and emits alerts while the writer is active. It uses the existing authentication CSV decoder and leaves the seven batch engines available through their existing commands.

## Run the monitor

~~~powershell
mvn -f java/pom.xml compile
java -cp java/target/classes com.dsla.app.Main monitor auth.csv --threshold 5 --window-seconds 60
java -cp java/target/classes com.dsla.app.Main monitor auth.csv --start end --login-hours 22:00-06:00
java -cp java/target/classes com.dsla.app.Main monitor --help
~~~

The monitor starts at the beginning by default. Use `--start end` to follow only new complete records in the initial file. `--run-seconds` stops a timed run and Ctrl+C drains records already read into the pipeline. A replacement file starts at byte zero. Recommended production rotation renames the old file and creates a replacement before writing new records. Copy-truncation detection uses the saved read offset and a 64-byte content check. A rewrite that recreates identical bytes at the previous offset between polls may go undetected.

Input timestamps use the same local date and time as the batch parser. Events earlier than the current event time increment the late counter and are excluded from correlation. Timestamp ties retain file order. Each window includes its exact lower time boundary. Idle time alone does not advance event time. Incomplete final records are held until a newline or discarded on rotation. Malformed or oversized records increment the invalid counter.

## Alerts and resource bounds

The account, source, and target rules run concurrently on batches of up to 64 records. An individual record can be evaluated immediately when no batch is waiting. The monitor emits threshold crossings for brute-force bursts, password spraying, and distributed failures. It also emits recovery alerts and optional unusual-login-time alerts. The batch engine reports aggregate findings for the input, so alert counts can differ from a live stream that crosses a threshold more than once.

`--queue` bounds records waiting for analysis and applies backpressure to the reader. `--retained` bounds observations in each rule and the statistics window. When a rule reaches that limit, its oldest retained observation can expire before the configured time window. Capacity evictions are visible in the snapshot. Set independent correlation windows with `--recovery-seconds`, `--spray-seconds`, and `--distributed-seconds`.

## GUI integration

Use `LogMonitor.startWithEvents(configuration, listener)` to receive `MonitorAlert` records with source timestamps and a delivery sequence. The callback executes on the monitor's analysis thread. Submit UI work to the GUI event thread and return promptly so the monitor can continue processing. Use `snapshot()` for immutable counters, `queuedRecords()` and `backpressureEvents()` for queue status, and `completion()` to observe termination or failure. Call `requestStop()` to stop asynchronously, or `close()` from a background thread to wait for draining.

## Reproduce validation

~~~powershell
mvn -f java/pom.xml test
python scripts/validate-live-monitor.py java/target/phase18-live.txt
~~~

The [live run](../results/phase-18/arqam/live-console.txt) crosses thresholds during an append and a file replacement with a one-record queue. The [regression and seven-engine evidence](../results/phase-18/arqam/) records the baseline comparison from the same Phase 18 branch.
