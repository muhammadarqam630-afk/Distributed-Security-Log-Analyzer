# Phase 15 desktop worker monitoring

Choose **Java TCP sockets** in **Log analysis**, configure local workers
and run an authentication CSV. The **Workers** page opens automatically
for a local run. It shows registered workers, their endpoints, current
availability, the last heartbeat and its age, active tasks and the
latest task completion counts.

Turn off **Auto-refresh** to inspect a stable view. **Refresh now**
shows the latest received observation. The worker process and its
heartbeats continue while display refresh is paused. The unavailable,
recovered and disconnected notifications reflect state transitions
observed by the desktop. Very short transitions may fall between samples.
The final snapshot records the end of scheduling, before local workers
are shut down.

Counters include checkpoint-restored tasks, failed attempts, retries and
worker reassignments. Retry counters update when a task completes. In the
run evidence ZIP, `worker-attempts.csv` records each completed exchange,
its previous worker, its outcome and its elapsed time. The console
reports scheduler duration and peak concurrency. Use the [monitored
coordinator CLI](phase-15-distributed-reliability.md) to enable checkpoint
resume. The desktop run starts a fresh local job. External worker TSV
analysis retains its existing execution path.

## Verification

```powershell
mvn -q -f java/pom.xml clean test
java -cp 'java/target/classes;java/target/test-classes' com.dsla.desktop.ui.DesktopUiCheck results/phase-15/mahnoor --workers
```

The [desktop run](../results/phase-15/mahnoor/desktop-validation.txt)
processed 112 records and verified its security fingerprint against the
standard sequential engine. The [worker monitor screenshot](../results/phase-15/mahnoor/worker-monitor.png)
shows the observed local workers. Regression tests stop a real TCP
worker to verify reassignment, validate checkpoint recovery with an
injected interruption, and check Swing refresh and stale-worker feedback.
