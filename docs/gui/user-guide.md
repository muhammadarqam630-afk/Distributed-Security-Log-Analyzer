# DSLA Security Operations Center — Mahnoor Fatima

## Start the desktop application

From the root of the merged DSLA repository (Windows PowerShell):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/gui/launch.ps1
```

Use `-Rebuild` if the source changed. Use `-WithMpi` to compile the existing optional MPI classes when MPJ Express is installed. Use `-Jar` to launch the generated JAR. No JavaFX, browser server, CUDA toolkit or MPI installation is needed for the five ordinary Java modes. Existing CLI commands continue to work.

## Navigation and demonstration

| Page | Actual behavior |
|---|---|
| Dashboard | Total records, successes, failed logins and alerts, authentication and rule charts. Displays only the last successful, verified analysis; no invented initial values. |
| Log analysis | Browse an authentication CSV; choose an engine, threshold and timeout. Engine-specific thread, queue, chunk, rank, worker and block parameters are displayed as appropriate. Run executes in the background. |
| Threat detection | Filter actual alerts by text and severity; select a row to read its full details. |
| Benchmarks | Choose engines, warm-ups and measured repetitions; sequential is always included. The application verifies all fingerprints, calculates median time, speedup and throughput, and draws the measured chart. Existing evidence tab opens CSV reports without rewriting them. |
| Reports | View the complete original security report. Export text or ZIP containing the actual run evidence. |
| Runtime settings | Inspect Java and optional runtime prerequisites, and query the NVIDIA driver on the current computer. |

### First run

1. Select **Log analysis** and **Use sample CSV**. The bundled sample contains 112 records. Choose **Multithreaded**, four threads, failure threshold 5, then **Run security analysis**.
2. Check the actual PASS status. For the unchanged bundled sample at threshold 5, expect 112 records, 77 successful logins, 35 failed logins, 0 invalid records and 9 emitted alerts. These are fixture expectations; the dashboard still uses the actual computed values.
3. Open **Threat detection**, filter a rule, then open **Reports** and export to a new filename. Do not overwrite the dataset.
4. Select the Java TCP sockets engine with two local workers. The app starts and cleans up the actual worker JVMs automatically; no separate terminal is required. The worker configuration defaults to loopback.
5. Choose **Benchmarks**, select two or more engines, set one warm-up and two repetitions for a short demonstration, then run the comparison. The sequential engine is always included. Export raw CSV if desired.

## Optional engines

### MPI

After a clean Maven build, compile the installed MPJ runtime via `scripts/phase7/build.ps1` or launch with `-WithMpi`. In Log analysis, choose **MPI / MPJ Express**, configure four ranks and Python, then run. If the default Python command fails on Windows, the GUI tries the installed Python launcher (`py`). This release uses the existing **multicore** adapter, not the unverified two-computer `niodev` deployment. Missing prerequisites or execution failure are reported; there is no silent CPU fallback.

### CUDA

Only on Arqam's NVIDIA-capable PC: build the original native CUDA executable following the existing CUDA instructions. Select its location, choose **CUDA / NVIDIA**, set block size 256, and run. Probe the driver in Runtime settings if needed. Mahnoor can use all other engines without installing CUDA. A driver/executable check is not evidence of kernel execution. The result must pass the existing complete security-equivalence validation.

### External TCP workers

Use the existing four-column TSV (`worker ID`, `host`, `port`, `threads`, tab-separated with no header). Start those trusted workers first, enable the external TSV option, choose the file and accept the explicit warning. The desktop app does not start or stop external workers. This existing transport is plaintext and unauthenticated: never send sensitive logs over an untrusted network.

## Runtime and evidence details

Desktop runs use isolated child JVMs; the interface remains available to cancel analysis or benchmark execution. Cancellation/timeout cleanup of owned local child processes is best effort. The previous verified result remains visible after an unsuccessful or cancelled run, with the new failure reported in the status bar and execution console. Temporary artifacts are in `java/target/dsla-desktop-runs`; **export before Maven clean**. Export evidence only to authorized destinations: the reports contain security findings and may contain sensitive IPs, usernames and local paths.

Live comparison shows analysis and end-to-end time. The chart, speedup, and throughput use analysis time. End-to-end time includes JVM launch, CSV reading, and verification. Trial launches use independent processes. For CSVs of at least 256 MiB, the desktop processes bounded batches and includes the cross-batch reduction in analysis time. The benchmark export records both timing scopes. Archived Phase 10 reports retain their original timing boundary.

## Automatic local validation

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/gui/smoke.ps1
```

The visible smoke program opens the GUI, clicks the actual analysis and comparison buttons, verifies the sample report and measured benchmark rows, takes six window screenshots and closes the app. Keep it visible and unobstructed. It requires an interactive desktop. Screenshot data come from actual execution of the bundled sample, not illustrative placeholders. It does not establish Windows MPI or CUDA execution; exercise those optional engines separately on the appropriate PC.
