# Phase 19 desktop security settings

Use **Security settings** to select the coordinator PKCS#12 identity and
worker trust stores with their password files. Select **Require
authenticated TLS for external workers** and validate the profile.
Changing any path invalidates the validation. The profile stays in the
session, and the child process receives file references only.

Use **Java TCP sockets** with an external worker TSV. Start each worker
with its own identity and trust material as described in
[Backend security](phase-19-backend-security.md). A validated desktop
profile enables mutual TLS for both heartbeat probes and exchanges.
The worker identity is matched against the configured worker ID and IP.
The coordinator never retries an unsuccessful TLS connection as plaintext.

Open **Audit log** to filter recent structured desktop analysis events
by event type or text. The view retains at most 500 unique events.
Configure durable worker-side collection separately if needed.

In **Live monitoring**, set the threshold and event-time window before
starting a session. **Mask identities** conceals source IPs, usernames
and alert targets in the live tables, including table search. Reports
and underlying log files still contain their original data. Risk
weights remain backend-defined.

## Verification

```powershell
mvn -q -f java/pom.xml clean test
python scripts/validate-distributed-tls.py java/target/phase19-desktop-tls.txt --desktop
```

The [recorded run](../results/phase-19/mahnoor/desktop-tls.txt) includes
a verified desktop child exchange over mutual TLS and CLI checks for a
wrong certificate identity and absent required TLS configuration. The
test creates disposable certificate stores and removes them at exit.
