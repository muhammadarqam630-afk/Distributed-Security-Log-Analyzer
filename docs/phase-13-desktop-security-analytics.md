# Phase 13 desktop security analytics

In **Log analysis**, select an authentication CSV and choose
**Sequential with advanced detection**. Set the failure threshold and
run the analysis. Desktop advanced mode uses 60-second detection windows
and expected login hours from 09:00 to 17:00 in the input's log time.

The dashboard groups security findings by detection rule or severity.
In **Threat detection**, combine search, severity and detection-rule
filters, or sort by numeric risk score. Select an alert to read its
details. The account and IP tabs group emitted alerts by target.
An alert can contribute to both tabs.

Risk ranges follow the backend's severity thresholds. Scores of 85–100
are critical, 60–84 are high, 30–59 are medium, and 0–29 are low.
Legacy rules can report a severity without a numeric score.

## Verified Windows desktop run

Run from the repository root in an interactive Windows desktop session.

```powershell
mvn -q -f java/pom.xml test
java -cp 'java/target/classes;java/target/test-classes' com.dsla.desktop.ui.DesktopUiCheck results/phase-13/mahnoor --advanced
```

The committed synthetic fixture produced 12 records, four successful
logins, eight failed logins and 11 alerts. The four scored findings covered
password spraying, distributed brute force, a successful login after
failures, and activity outside the configured login hours. The analysis
verified the unscored findings against the standard sequential engine
before publishing the result.

- [Dashboard screenshot](../results/phase-13/mahnoor/01-advanced-dashboard.png) shows verified authentication totals and alert counts by rule.
- [Threat table screenshot](../results/phase-13/mahnoor/02-advanced-threats.png) shows the severity indicators, filters and risk scores.
