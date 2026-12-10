# Phase 16 MPI operation evaluation

The [operation measurements](../results/phase-16/mahnoor/operations-local.csv)
contain 340 rank-local timings from MPJ Express 0.44 on one Windows
computer. Broadcast, Scatter, Gather, Reduce and Allreduce ran with two
and four ranks. The blocking and non-blocking exchange used two ranks.
Each operation used 1,024 and 16,384 integers, two warm-ups and five
measured iterations. Every measured call passed its payload check.

The blocking exchange performs a send and return in sequence. The
non-blocking exchange posts a receive and send on both ranks before waiting.
The comparison measures those two exchange patterns. Application
computation overlap was not isolated by this microbenchmark.

## Independent computation experiment

The [refreshed matrix](../results/phase-16/mahnoor/operations-compute-local.csv)
contains 380 measured rank observations, including trials that put identical
local work after the blocking exchange or between the non-blocking post and
wait. The [operation medians](../results/phase-16/mahnoor/operation-medians.csv)
report the median of the slowest rank per trial. At 1,024 integers the
blocking and non-blocking variants measured 387.0 and 474.3 µs. At 16,384
integers they measured 451.8 and 335.9 µs. These are local elapsed times.
A lower elapsed time does not establish that the MPI transport progressed
while the CPU was working.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/phase7/build-operations.ps1
python scripts/phase7/run_operations.py java/target/operations-compute-local.csv
python scripts/phase7/operation_report.py java/target/operations-compute-local.csv results/phase-16/arqam java/target/mpi-operation-report.html --lan-evidence results/phase-07/lan-two-pc-20261209-065800 --csv-summary java/target/operation-medians.csv
python -m unittest discover -s scripts/phase7 -p 'test_*operation*.py'
```

The latest trials used MPJ Express 0.44 multicore and a Windows JDK 17
runtime. The report combines the local operation measurements, archived
scaling and frame-size trials, rank-level workload and communication
timings, and separate verification of the archived two-host deployment.

```powershell
New-Item -Force -ItemType Directory java/target/mpi-operations | Out-Null
javac --release 17 -cp "$env:MPJ_HOME/lib/mpj.jar" -d java/target/mpi-operations java/src/mpi/java/com/dsla/mpi/MpiOperationBenchmark.java
& "$env:MPJ_HOME/bin/mpjrun.bat" -np 2 -dev multicore -cp java/target/mpi-operations com.dsla.mpi.MpiOperationBenchmark 1024 2 5
python scripts/phase7/operation_report.py results/phase-16/mahnoor/operations-local.csv results/phase-16/arqam java/target/mpi-operation-report.html
```

Repeat the launch with rank counts 2 and 4 and payload sizes 1,024 and
16,384. Save only the CSV header and measurement rows. The report compares
the new operation timings with Arqam's archived strong and weak scaling,
rank workload and communication data. The scaling data retains its own
parsed-to-global timing scope.

The [existing two-computer run](../results/phase-07/lan-two-pc-20261209-065800/validation.txt)
documents physical LAN execution of the analyzer. This operation experiment
used local multicore only. For repeat testing across hosts, deploy the compiled
class at the same path on both machines, start their MPJ daemons, and replace
`-dev multicore` with `-dev niodev -machinesfile <machines-file>`. Record
rank placement and host identities with the resulting samples.
