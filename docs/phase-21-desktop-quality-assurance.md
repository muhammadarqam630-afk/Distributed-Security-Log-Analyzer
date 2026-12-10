# Phase 21 desktop quality assurance

The [Windows validation record](../results/phase-21/mahnoor/windows-validation.txt)
contains **928 passing Maven tests**, with zero failures, errors or skips.
The visible Swing matrix exercised standard analysis and benchmarking,
advanced detection, distributed worker progress and real-time file appends.
The [live alert screenshot](../results/phase-21/mahnoor/live-alerts.png)
shows the visible authentication recovery and burst alerts.

```powershell
mvn -q -f java/pom.xml clean test
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/gui/quality-matrix.ps1
java -cp java/target/classes com.dsla.desktop.backend.BackendCheck
```

The backend check completed 24 assertions across five stock local engines,
four input scenarios, benchmark reporting and cancellation. The additional
MPI check used two ranks in MPJ Express multicore mode.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/phase7/build.ps1
java -cp 'java/target/classes;java/target/test-classes' com.dsla.desktop.backend.OptionalEngineCheck MPI
java -cp 'java/target/classes;java/target/test-classes' com.dsla.desktop.backend.OptionalEngineCheck CUDA native/cuda/build/dsla_cuda.exe
```

The fresh Windows run covered six standard engines. Use the CUDA command
on a computer with the built CUDA executable and an NVIDIA device.
[Arqam's existing seven-engine compatibility export](../results/phase-21/arqam/seven-engine-summary.csv)
includes actual NVIDIA execution and matched findings. The
[two-computer MPI record](../results/phase-07/lan-two-pc-20261209-065800/validation.txt)
is prior LAN evidence. Neither archive is a new execution on this branch.

The new automated checks cover input bounds, request persistence, report
parsing, evidence export, numeric sorting, accessibility, telemetry file
bounds, EDT updates and over-capacity event and alert retention.
