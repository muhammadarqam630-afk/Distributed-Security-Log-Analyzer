# DSLA desktop execution backend — Muhammad Arqam

## Objective
Expose the existing seven processing engines to a responsive Swing application without duplicating threat detection or modifying the original CLI. The desktop backend is in `com.dsla.desktop.backend`. It uses only Java 17 APIs, existing production classes and optional existing MPJ/CUDA executables. The normal Maven project remains independent of those optional runtimes.

## Architecture

```text
Swing EDT -> immutable RunRequest -> SwingWorker -> RunController
    -> separate JVM (AnalysisJob) -> selected existing DSLA engine
    -> complete sequential security validation -> security.txt + verified.properties
    -> verified report parser -> dashboard, alerts and report export
```

- `RunRequest` validates numeric limits and input paths, and serializes configuration without interpolating shell commands.
- `RunController` creates a unique ignored run directory and invokes the job with an argument list. It captures bounded console tails, enforces a per-child timeout and checks the dataset hash, result metadata and report hash before publication.
- `AnalysisJob` uses the existing sequential, multithreaded, producer-consumer, Fork/Join, distributed, MPI and CUDA APIs. It compares all findings with the sequential reference, not just counts. MPI uses the existing fingerprint-verifying process adapter. The CPU code preserves invalid-record counts.
- `LocalWorkers` launches actual production worker JVMs on OS-assigned loopback ports. Each worker uses a separate process. There is no automatic LAN scan. External workers are explicitly supplied in a TSV.
- `ReportSnapshot` checks report totals and alert count; it presents the original descriptions without editing detection rules.
- `Capabilities` checks optional runtime prerequisites and can query `nvidia-smi` with a bounded timeout. Detection of a GPU or executable does not prove a kernel executed.
- `DesktopBenchmark` rotates the selected engine order, includes a sequential reference and rejects mismatched security or dataset fingerprints. Every measured execution is separate from warm-up trials.

## Security and process management

The existing Java TCP protocol has no TLS or peer authentication. Use loopback by default. Send logs to external endpoints only on an authorized, trusted lab network. No CPU fallback is used for an unavailable MPI or CUDA runtime. The user chooses a trusted CUDA native executable. The local process tree is terminated on timeout/cancellation on a best-effort basis; remote workers/daemons are not owned by the GUI. External worker shutdown must be handled by their operator.

## Evidence and benchmark methodology

Temporary evidence is stored under `java/target/dsla-desktop-runs/` and excluded by the existing `target` ignore rule. Export important evidence before running `mvn clean`. Authentication records, reports and local paths may be sensitive. Desktop benchmarking reports median child end-to-end elapsed time (including JVM startup, reading, security validation and local worker startup when applicable). Warm-ups start separate JVMs and are not in-process JIT warm-up. This timing scope is **not** the Phase 10 `parsed_to_global` timing scope. No comparison should combine these two boundaries. The original matched seven-engine benchmark tool remains unchanged.

## Validation

Run `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/gui/backend-check.ps1` from the repository. It executes the five Java engines using real sample, malformed, cross-worker and empty datasets (20 engine/dataset checks), then verifies a repeated benchmark, cancellation before execution, cancellation during a distributed request and unavailable CUDA rejection. The check prints `DSLA_DESKTOP_BACKEND_PASS checks=24` only after success. The JUnit tests cover request round-trip, constraints, cancellation, median, worker TSV and report integrity.

## Packaging

After the GUI branch is merged, `scripts/gui/build.ps1 -Test` compiles, tests and creates `java/target/dsla-desktop.jar`. Add `-WithMpi` on a PC with MPJ Express to rebuild the optional MPI classes. The JAR is an application entry point, not a standalone distribution of native CUDA, MPJ, datasets or Python scripts. It must be launched from the DSLA checkout. Native CUDA remains Arqam's existing separately built executable.
