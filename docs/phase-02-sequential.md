# Phase 2 — Security Detection, Reporting and Integration

## Contributor Information

- Name: Mahnoor Fatima
- GitHub Username: mahnuorf
- Project: Distributed Security Log Analyzer (DSLA)
- Branch: mahnoor/phase-2-detection
- Course: Parallel and Distributed Computing Lab

## 1. Introduction

Phase 2 establishes a functional sequential security log
analysis system.

The system reads authentication records, validates input,
identifies suspicious login activity and generates detailed
security reports.

This phase integrates the security detection and reporting
components with the sequential processing components
developed by Muhammad Arqam.

## 2. Objectives

- Implement suspicious IP detection.
- Implement targeted account detection.
- Implement time-window brute-force detection.
- Support configurable failure thresholds.
- Generate readable security analysis reports.
- Support exporting reports to text files.
- Prepare security testing datasets.
- Validate functionality through automated testing.
- Establish a baseline for future parallel processing.

## 3. Implemented Components

### 3.1 SecurityAlert.java

Location:
java/src/main/java/com/dsla/model/SecurityAlert.java

Represents an individual security alert containing:

- Detection rule
- Target IP address or username
- Failed login count
- Severity
- Description

### 3.2 AnalysisResult.java

Location:
java/src/main/java/com/dsla/model/AnalysisResult.java

Stores:

- Total authentication records
- Successful logins
- Failed logins
- Invalid records
- Failure counts by IP address
- Failure counts by username
- Suspicious IP addresses
- Suspicious usernames
- Security alerts
- Execution time
- Execution mode

The class was extended to maintain compatibility with
the original sequential analyzer and the new detection
engine.

### 3.3 ThreatDetector.java

Location:
java/src/main/java/com/dsla/detection/ThreatDetector.java

Implements security detection using failure-count maps
and timestamp collections.

The detector supports configurable failure thresholds.
The default threshold is five failed login attempts.

A sliding-window algorithm identifies concentrated
failed-login activity within a 60-second interval.

### 3.4 ReportGenerator.java

Location:
java/src/main/java/com/dsla/report/ReportGenerator.java

Generates human-readable security reports containing
authentication statistics, security alerts and execution
time.

Reports can be displayed in the console or exported
to a text file.

## 4. Detection Rules

### Rule 1 — Suspicious IP

An IP address is flagged when its failed login count
reaches the configured failure threshold.

Default threshold: 5 failed attempts.

Alert identifier: SUSPICIOUS_IP

### Rule 2 — Targeted Account

A username is flagged when its failed login count
reaches the configured failure threshold.

Default threshold: 5 failed attempts.

Alert identifier: TARGETED_ACCOUNT

### Rule 3 — Brute-Force Burst

An IP and username combination is flagged when its
failed attempts reach the configured threshold within
an inclusive 60-second interval.

Default threshold: 5 failed attempts within 60 seconds.

Alert identifier: BRUTE_FORCE_BURST

The detection rules indicate suspicious activity and
do not independently prove that an attack occurred.

## 5. System Integration

The detection and reporting components were integrated
with the existing sequential analyzer.

The integrated workflow is:

1. Read authentication records from the CSV dataset.
2. Parse and validate authentication records.
3. Count malformed records.
4. Convert timestamp strings into LocalDateTime objects.
5. Process authentication records using ThreatDetector.
6. Apply security detection rules.
7. Store the results in AnalysisResult.
8. Generate the final security report.
9. Display execution time.
10. Optionally export the report to a text file.

### Architecture

```mermaid
flowchart TD
    A[CSV Dataset] --> B[LogReader]
    B --> C[LogParser]
    C --> D[SequentialAnalyzer]
    D --> E[ThreatDetector]
    E --> F[AnalysisResult]
    F --> G[ReportGenerator]
    G --> H[Console Report]
    G --> I[Text File Report]
```

## 6. Testing Datasets

Six additional synthetic datasets were prepared.

| Dataset | Purpose |
|---|---|
| normal_logins.csv | Verify ordinary authentication activity |
| brute_force.csv | Verify repeated failed login detection |
| distributed_attack.csv | Verify targeted account detection |
| password_spraying.csv | Verify multi-account failure patterns |
| invalid_records.csv | Verify malformed record handling |
| threshold_boundary.csv | Verify detection threshold boundaries |

All datasets are synthetic and intended for educational
testing.

## 7. Automated Testing

JUnit 5 and Maven Surefire were used to test the
implementation.

### Test Distribution

| Test Category | Tests | Result |
|---|---:|---|
| Existing sequential implementation | 26 | Passed |
| ThreatDetector tests | 12 | Passed |
| ReportGenerator tests | 4 | Passed |
| Phase 2 integration test | 1 | Passed |
| Total | 43 | Passed |

### Test Summary

- Total tests: 43
- Failures: 0
- Errors: 0
- Skipped: 0
- Build status: SUCCESS

## 8. Dataset Validation Results

| Dataset | Total | Successful | Failed | Invalid | Alerts |
|---|---:|---:|---:|---:|---:|
| Normal logins | 10 | 8 | 2 | 0 | 0 |
| Brute force | 6 | 0 | 6 | 0 | 3 |
| Distributed attack | 5 | 0 | 5 | 0 | 1 |
| Password spraying | 5 | 0 | 5 | 0 | 1 |
| Invalid records | 7 | 1 | 1 | 5 | 0 |
| Threshold boundary | 9 | 0 | 9 | 0 | 3 |

All six testing scenarios were validated against the
expected results.

The original sample dataset was also successfully
executed.

## 9. Report Export

The application supports saving generated security
reports to text files.

The report export functionality was successfully tested
using the brute-force dataset.

## 10. Execution Instructions

From the repository root, build the application:

```powershell
cd java
mvn clean package
cd ..
```

Run the original sample dataset:

```powershell
java -cp java/target/classes com.dsla.app.Main datasets/sample/auth_sample.csv
```

Run the brute-force testing dataset:

```powershell
java -cp java/target/classes com.dsla.app.Main datasets/testing/brute_force.csv
```

Export a security report:

```powershell
java -cp java/target/classes com.dsla.app.Main datasets/testing/brute_force.csv results/phase-02/brute-force-report.txt
```

Run all automated tests:

```powershell
cd java
mvn clean test
```

## 11. PDC Concepts

This phase establishes the sequential baseline required
for future performance comparisons.

Relevant concepts include:

- Sequential computation
- Data processing
- Result aggregation
- Execution-time measurement
- Algorithm correctness
- Data dependencies
- Regression testing

Future phases will introduce multithreading,
synchronization, Fork/Join, distributed computing,
MPI and CUDA.

## 12. Limitations

- The current detector is designed for sequential use.
- Shared data structures are not yet thread-safe.
- Detection thresholds are educational defaults.
- Alerts indicate suspicious activity, not confirmed attacks.
- Password spraying cannot be conclusively identified
  using authentication failure counts alone.
- Parallel and distributed acceleration will be implemented
  in subsequent phases.
- Execution screenshots are deferred.

## 13. Conclusion

Phase 2 successfully establishes the security detection
and reporting foundation of the Distributed Security
Log Analyzer.

The integrated application was validated through
automated unit testing, integration testing and six
additional authentication datasets.

All 43 automated tests passed.

The implementation provides a functional sequential
baseline for future parallel and distributed computing
phases.