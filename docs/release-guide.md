# Release Guide

The Java release candidate is a ZIP containing the executable JAR, sample log, quick-start text, and member manifest. It is published as a workflow artifact for review. The packaging workflow has read-only repository access.

## Build and verify from source

~~~powershell
mvn -B -ntp -f java/pom.xml clean verify
$revision = git rev-parse HEAD
python scripts/release/package.py java/target/distributed-security-log-analyzer-1.0-SNAPSHOT.jar java/target/dsla-release.zip $revision
python scripts/release/verify.py java/target/dsla-release.zip
python scripts/release/smoke.py java/target/dsla-release.zip
~~~

Run the verifier with the matching `.zip.sha256` file beside the archive. Verification checks the external archive digest and the manifest digest of each member. Use an artifact from a trusted workflow run. A checksum verifies integrity when obtained from the trusted distribution channel.

Extract the verified ZIP to a new directory, then launch with `java -jar dsla.jar --help`. To run the sample, use `java -jar dsla.jar auth-example.csv` from that directory.

Optional MPI and CUDA executables are built separately from the same reviewed source revision. Use the [installation instructions](installation.md) for hardware-dependent builds. Keep the final regression, matched security results, and package smoke logs with the release candidate.

Phase 21's [hosted release run](https://github.com/muhammadarqam630-afk/Distributed-Security-Log-Analyzer/actions/runs/48468194108) verified the packaging workflow. The [Phase 22 readiness record](phase-22-final-validation.md) tracks the final evidence and integration state.
