# Installation and demonstration

Install JDK 17 and Maven. Use Python 3 for the profiling reports and optional MPI launcher. Run commands from the repository root.

```powershell
mvn -q -f java/pom.xml clean test
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/gui/build.ps1
java -jar java/target/dsla-desktop.jar
```

For MPI, configure MPJ_HOME and rerun the build with **-WithMpi**. For CUDA, build the native executable on an NVIDIA host following [the CUDA guide](../phase-17-cuda-optimization.md).

## Demonstration order

1. Run advanced detection on the Phase 13 fixture and filter to scored findings.
2. Switch to local TCP and inspect the Workers page during the sample run.
3. Start live monitoring and append the test records to an authentication file.
4. Review TLS and audit settings in a checkout containing Phase 19. Use the disposable TLS script for verification.
5. Open the Phase 20 report. Show the dataset selector, matched timing scope, sample counts and CSV export.
6. Present optional hardware evidence and the fresh Windows test record separately.
