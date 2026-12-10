# Phase 21 Automated Testing and CI/CD

The [build workflow](../.github/workflows/quality.yml) runs Maven verification on Windows and Linux with Java 17. It retains Surefire results, JaCoCo reports, and SpotBugs output for inspection. The Python job checks the profiling and regression tooling independently.

## Local verification

~~~powershell
mvn -B -ntp -f java/pom.xml clean verify
python -m unittest discover -s scripts/profiling
python -m unittest discover -s scripts/release
~~~

Maven verifies a 75% line coverage floor and a 57% branch coverage floor for the Java bundle. JaCoCo writes HTML and XML to `java/target/site/jacoco/`. SpotBugs checks high-confidence findings. Its [exception list](../java/config/spotbugs-exclude.xml) preserves deterministic fixture generation and the existing Swing fallback.

Generated properties use fixed jqwik seeds. Surefire logs the seed and failing example when a property fails. Concurrency regression tests cover exclusive worker leases, simultaneous heartbeat exchanges, and backpressured streaming appends. Boundary tests cover TLS secret sizes, network protocol fields, partition indices, and monitor limits.

## Build a release candidate

The [release workflow](../.github/workflows/release.yml) builds and verifies a Java archive on relevant pull requests, version tags, and manually requested runs. It uploads the archive and checksum as workflow artifacts. The runtime archive includes the executable JAR, a sample log, a short guide, and a manifest of member hashes.

~~~powershell
$revision = git rev-parse HEAD
python scripts/release/package.py java/target/distributed-security-log-analyzer-1.0-SNAPSHOT.jar java/target/dsla.zip $revision
python scripts/release/verify.py java/target/dsla.zip
python scripts/release/smoke.py java/target/dsla.zip
~~~

The package smoke test runs batch analysis and live monitoring from the bundled JAR. Run the verifier before installation and run the smoke test on an archive built from a trusted revision. The checksum provides an integrity check. The optional MPI and CUDA binaries require the separate source build and hardware described in their phase guides.

The [local verification record](../results/phase-21/arqam/) contains the Maven and package results and the separate seven-engine experiment.
