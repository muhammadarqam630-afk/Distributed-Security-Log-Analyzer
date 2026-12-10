# Installation

## Java batch tools and monitor

Install a JDK 17 or later and Maven. Run commands from the repository root.

~~~powershell
java -version
mvn -version
mvn -B -ntp -f java/pom.xml clean verify
java -jar java/target/distributed-security-log-analyzer-1.0-SNAPSHOT.jar --help
~~~

For a packaged Java bundle, download the ZIP and its checksum from the same verified workflow run. Follow the [release guide](release-guide.md) before extracting it.

## Optional engines and tools

| Component | Additional prerequisites | Setup |
| --- | --- | --- |
| Distributed TCP or TLS | A reachable authorized worker host or loopback. TLS mode uses PKCS#12 credentials | [Distributed setup](distributed-operations.md) |
| MPI | MPJ Express 0.44 on each participating host and Python 3 for the launcher | Set `MPJ_HOME`, then run `powershell -NoProfile -File scripts/phase7/build.ps1` |
| CUDA | NVIDIA GPU and driver, CUDA Toolkit, x64 Visual Studio C++ build tools on Windows | From the x64 developer shell, run `powershell -NoProfile -File scripts/build-cuda.ps1` |
| Desktop | Java desktop session with display access | Run `powershell -NoProfile -File scripts/gui/launch.ps1` |
| Profiling scripts | Python 3; `nvidia-smi` for GPU collection | Build Java classes and follow the [profiling guide](phase-20-performance-profiling.md) |

The supplied CUDA build script targets `sm_89`. The Phase 17 and final profiling runs used an RTX 4050 Laptop GPU. Build for the correct compute capability when adapting the native executable to a different GPU.

The Java ZIP launches the core batch and monitor commands. Run the optional MPI, CUDA, and desktop launch scripts from a source checkout with their runtime dependencies available.
