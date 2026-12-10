# Advanced security analytics guide

Choose **Sequential with advanced detection** on **Log analysis**. The desktop uses a 60-second correlation window and expected login hours of 09:00–17:00 in the input’s log time. Select the failure threshold before running.

In **Threat detection**, combine rule, severity and text filters. Use **Scored alerts only** to isolate password spraying, distributed brute force, successful login after repeated failures and unusual login times. Select a finding to inspect its context. Target summaries count alerts by account and IP and display the highest observed score.

| Severity | Score |
| --- | --- |
| Low | 0–29 |
| Medium | 30–59 |
| High | 60–84 |
| Critical | 85–100 |

The [desktop validation record](../../results/phase-13/mahnoor/desktop-validation.txt) records 12 inputs, 11 alerts and all four scored rules. See the [Phase 13 guide](../phase-13-desktop-security-analytics.md) for reproduction.
