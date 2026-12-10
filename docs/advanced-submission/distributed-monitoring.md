# Distributed monitoring guide

Choose **Java TCP sockets** with local workers to open the **Workers** page automatically. Worker registration, availability, heartbeat age and in-flight tasks are sampled during the run. The progress bar shows accepted and restored tasks. **Auto-refresh** can be paused while the coordinator continues working.

Review the exported run evidence for task attempt durations, prior workers and results. A reassignment is counted when consecutive attempts on one task use different workers. The desktop starts a fresh job. Use the monitored coordinator CLI for checkpoint resume.

The [Phase 15 guide](../phase-15-desktop-worker-monitoring.md) links the Windows verification and explains which recovery checks use a controlled failure.
