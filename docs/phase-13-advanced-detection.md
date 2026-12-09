# Phase 13 advanced threat detection

Run the advanced sequential analysis from the repository root after compiling the Java application.

~~~powershell
mvn -f java/pom.xml compile
java -cp java/target/classes com.dsla.app.Main advanced-detection datasets/sample/auth_sample.csv 5 60 60 60 09:00 17:00
~~~

The arguments after the dataset specify the failure threshold, recovery window, password spray window, and distributed brute-force window. Supply each window as a positive number of seconds. The optional pair of local times enables unusual-login-time detection. Expected hours include the start and exclude the end. A schedule such as 22:00–06:00 spans midnight. Use the same local time convention as the input log. DSLA does not infer time zones from the CSV.

| Rule | Alert target | Evidence |
| --- | --- | --- |
| Successful login after failures | IP and account | Most failures followed by a successful login for the same pair in the recovery window |
| Password spraying | IP | Most distinct accounts with failures in the spray window |
| Distributed brute force | Account | Most distinct source IPs with failures in the distributed window |
| Unusual login time | Account | Successful logins outside the expected hours |

Correlation windows include their endpoints. Records are sorted by timestamp for correlation, with input order breaking ties. A successful login ends the current recovery run for that IP and account. Spray and distributed correlation each require at least two distinct counterparts, even if the failure threshold is one.

Advanced alerts start at a rule-specific risk score of 35 for unusual login time, 60 for spray, 65 for distributed brute force, and 70 for a success after failures. Each observed event or distinct counterpart beyond the rule threshold adds 5 points, up to a score of 100. Severity is low at 0–29, medium at 30–59, high at 60–84, and critical at 85–100.

Advanced detection is opt-in via the sequential CLI and Java API. Standard engine entry points use the existing rules and keep the original security fingerprint encoding for alerts without risk scores.

Codex assisted with implementation, tests, and documentation. Muhammad Arqam is the Git author and committer.

## Validation

- The JDK 17 Maven suite passed 806 tests with zero failures, errors, or skips.
- The [mixed scenario report](../results/phase-13/arqam/advanced-scenario-report.txt) captures the CLI run against the [12-record synthetic fixture](../java/src/test/resources/phase-13/advanced-scenarios.csv). It includes all four advanced rules and their risk scores.
- The [seven-engine comparison](../results/phase-13/arqam/seven-engine-raw.csv) used one measured run per engine on the same 1,000-record input, threshold 5, four Java threads, two TCP workers, four MPJ ranks, and a GeForce RTX 4050 Laptop GPU. All seven standard engines produced the same security fingerprint. This run checks compatibility and does not establish a performance improvement.

~~~powershell
mvn -f java/pom.xml test
java -cp java/target/classes com.dsla.app.Main advanced-detection java/src/test/resources/phase-13/advanced-scenarios.csv 2 60 60 60 09:00 17:00
python scripts/quality/arqam/seven_engines.py --exe native/cuda/build/dsla_cuda.exe --sizes 1000 --runs 1 --warmups 0
~~~
