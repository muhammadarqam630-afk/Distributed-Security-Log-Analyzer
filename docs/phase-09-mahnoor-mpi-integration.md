# Phase 9 — Java and MPI integration

`com.dsla.finalbench.MpiProcessAdapter` is an optional dependency-free Java facade. It uses a structured request, bounded `ProcessBuilder` launch with arguments passed as a list, redirected console evidence, interruption/timeout handling with attempted local process-tree termination, and validation of the launcher marker, exact input SHA-256, ranks, run count, threshold and full sequential security digest. It calls the already implemented `scripts/phase7/launch.py` instead of duplicating MPJ transport. Ordinary Maven builds require no MPJ JAR. Actual MPJ execution requires the separate Phase 7 optional compilation.

Arqam's merged `com.dsla.app.Main mpi` and `Main cuda` dispatch remain unchanged. The accelerated workflow exercises the Java facade and the existing unified MPI command on the sample dataset, checks real validation artifacts and records failures honestly. It will not call CUDA on Mahnoor's PC. No `Main.java`, `pom.xml`, shared detector, or prior engine is overwritten by this package.

From the repository root after compiling:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/phase7/build.ps1
java -cp java/target/classes com.dsla.app.Main mpi --dataset datasets/sample/auth_sample.csv --output results/phase-12/mpi-manual-example --ranks 4 --warmups 1 --runs 2 --device multicore
```

The output directory must not already exist. `niodev` network-distributed MPI remains unverified; the facade deliberately supports multicore only. Timeout cleanup of remote MPJ daemons is outside its scope.
