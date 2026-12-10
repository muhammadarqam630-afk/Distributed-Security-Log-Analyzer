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
