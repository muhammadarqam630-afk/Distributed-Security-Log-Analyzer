# Phase 12 — Arqam release and demonstration gate

Run the six-engine check after building Java and native CUDA and starting the existing worker server on localhost. Example commands from the repo root:

```powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5001 arqam-worker-a
```

In a different terminal:

```powershell
java -cp java/target/classes com.dsla.validation.ArqamEngineCheck datasets/sample/auth_sample.csv native/cuda/build/dsla_cuda.exe arqam-worker-a@127.0.0.1:5001
java -cp java/target/classes com.dsla.validation.ArqamEngineCheck datasets/testing/phase6_cross_worker.csv native/cuda/build/dsla_cuda.exe arqam-worker-a@127.0.0.1:5001
```

This checks complete structured security equivalence through the original models for six available engines. It deliberately does not claim MPI validation. Add Mahnoor's real MPI result using her actual API after agreement and verify it with the same ResultValidator, including cross-computer rank evidence. Stop the worker before final Maven packaging.

Run `scripts/package-arqam-cuda.ps1` after a successful CUDA build. This packages the Java JAR, native executable, sample data, deployment instructions and hashes, checks all tests (at least 722 after the 19 added adapter tests), and creates a ZIP. Do not commit binaries or release archives. Ensure an appropriate MSVC runtime is available on a target system; GPU availability is not required for non-CUDA modes. This is an Arqam CUDA deployment package, not the seven-engine final team release. Coordinate README, Main and the MPI-dependent deployment instructions separately before final team merge.

## Contribution report/presentation evidence checklist
Use actual Phase 8 native measurements and Phase 9 security equivalence, Phase 10 raw/median measurements, prior Phase 6 evidence, final tests and Git authorship. Explain grid-stride processing, shared reduction, atomics, transfer overhead, Java global detection, limitations and real fault recovery. Report observed speedup even if below one. Do not claim a passed MPI/GPU experiment without evidence. Final slides and individual report should be generated from the actual results, not hypothetical values.
