# Arqam — post-implementation quality enhancement

Baseline: merged Phase 12 revision d3b721f. No historical files or author history are rewritten.

## Changes

- Reject misclassified native CUDA counts before returning a parsed response (defense in depth; analyzer also validates).
- Regression fixtures for truncated and malformed protocol responses, Unicode and invalid records, and all worker processing modes.
- Stable finite-input timing mean and standard deviation.
- CUDA comparable evidence exporter: clean CSV, existing global detector, native GPU execution, SHA-256 input/executable fingerprints, existing full-result comparator. No GPU fallback.
- Optional same-host, seven-engine runner using the current production engines and exact common inputs. CUDA transfer and kernel timings remain separate from whole analyzer time.

## Build and run

Run `mvn -f java/pom.xml clean test` on your checkout. In the existing Visual Studio/CUDA environment, run `powershell -ExecutionPolicy Bypass -File scripts/build-cuda.ps1`. Compile MPI with `powershell -ExecutionPolicy Bypass -File scripts/phase7/build.ps1`. No new runtime installation is required if existing CUDA and MPJ work.

After both quality packages merge, execute `python scripts/quality/arqam/seven_engines.py`. Optional reduced smoke: `python scripts/quality/arqam/seven_engines.py --sizes 1000 --warmups 1 --runs 2`. A successful run creates a new `results/phase-10/arqam/matched-*` directory with actual source datasets, raw timings, environment, full security fingerprints and a final PASS marker. Inspect the report before committing it. MPI is multicore, not network-distributed. CUDA is executed only on Arqam's GPU machine. The comparison is same-host/same broad timing boundary but sequential blocks, not simultaneous trials. Efficiency across different processing unit types is not directly interchangeable.

Native-parser fixtures and deterministic tests do not establish actual GPU execution. The optional seven-engine command must be run locally to close that validation gap.
