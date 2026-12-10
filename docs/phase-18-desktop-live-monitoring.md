# Phase 18 desktop live monitoring

Open **Live monitoring**, choose a local authentication CSV and select
**Read existing rows** or **Follow new rows**. Configure the failure
threshold and optionally enable expected login hours from 09:00 to 17:00
in the input's local event time. Select **Start monitoring**.

The **Authentication events** tab shows recent decoded rows and marks
late events. Search by account, source IP or another displayed value
and filter by login status. The **Security alerts** tab supports text and
severity filters and numeric risk sorting. The **Window activity** graph
shows the 60-second event-time window. **Threat activity** summarizes
recent alert severities. Recent source and account counts cover the
retained alert rows.

**Pause display** holds the recent tables while ingestion and detection
continue. **Stop** requests a graceful shutdown and drains queued events.
When the selected file briefly disappears, the dashboard waits for it to
return. Closing the desktop requests the same graceful stop.

Cumulative counters are independent of the display cap of 500 rows per
table. The monitor also displays queue size, backpressure and backend
capacity evictions. Invalid and late rows are counted separately from
accepted logins. Live detection uses Arqam's streaming rules and retention
limits. Batch processing remains available for full historical analysis.

## Validate on Windows

```powershell
mvn -q -f java/pom.xml clean test
java -cp 'java/target/classes;java/target/test-classes' com.dsla.desktop.ui.DesktopUiCheck results/phase-18/mahnoor --live
```

The GUI check starts a monitor after writing one fixture row, appends
two additional rows, verifies that all three appear and waits for a
streamed alert. Automated tests also verify an actual append after
starting at end-of-file, a 750-row burst with bounded display retention,
and Swing filtering as alert snapshots change.
