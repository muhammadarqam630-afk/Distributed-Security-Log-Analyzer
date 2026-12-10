# Phase 19 Backend and Application Security

The Java distributed worker and coordinator support mutual TLS for task exchange and health probes. Secure mode uses TLS 1.2 or 1.3. The coordinator checks the worker's certificate chain, validity, server-authentication purpose, configured IPv4 address, and worker ID. The worker validates the coordinator's certificate chain, validity, and client-authentication purpose before reading application frames.

## Configure both processes

Set these environment variables individually for each endpoint. The values identify that process's files.

| Variable | Value |
| --- | --- |
| `DSLA_REQUIRE_TLS` | `true` to prevent starting without TLS material |
| `DSLA_TLS_IDENTITY` | PKCS#12 file with the endpoint's private key and certificate chain |
| `DSLA_TLS_IDENTITY_PASSWORD_FILE` | File containing the identity store password |
| `DSLA_TLS_TRUST` | PKCS#12 file containing trusted peer certificates or narrowly scoped trust anchors |
| `DSLA_TLS_TRUST_PASSWORD_FILE` | File containing the trust store password |
| `DSLA_MAX_CONNECTIONS_PER_IP` | Optional worker-side cap across active and queued sockets. Defaults to handlers plus queue capacity plus one |

Provision a worker certificate with the `serverAuth` extended key usage, an IP subject alternative name matching the address in `--workers`, and a URI alternative name of `urn:dsla:worker:<id>` matching the configured worker ID. Provision a coordinator certificate with the `clientAuth` extended key usage. Set the worker trust store to authorize the intended coordinator certificate or a dedicated coordinator CA. A client-authentication certificate issued by a configured trusted CA is eligible to connect.

Keep password files and identity stores accessible only to the endpoint account. On POSIX, use owner-only permissions on private files. On Windows, use an account-restricted directory and ACLs. Use one UTF-8 password line per file. Avoid symlinks for configured stores and passwords.

The legacy plaintext path remains available when TLS is unconfigured for trusted lab deployments. Set `DSLA_REQUIRE_TLS=true` on both endpoints to reject missing or partial configuration. TLS sessions that fail certificate verification terminate before handling application data.

~~~powershell
mvn -f java/pom.xml compile
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5001 worker-a
java -cp java/target/classes com.dsla.distributed.cli.CoordinatorMain --dataset auth.csv --workers worker-a@127.0.0.1:5001 --monitor-workers --verify
~~~

Run the coordinator and worker commands in separate shells with their respective identity and trust settings. Worker checkpoints and reports remain local files. Apply the same access restrictions to their parent directories if they contain sensitive data.

## Logs and resource limits

The `com.dsla.security.audit` logger emits structured events for listener startup, secure job outcomes, protocol and TLS rejection, and connection rejection. Worker rejection events are rate-limited by event type. Events contain a timestamp, event code, sanitized actor, and suppression count. Route the application logger to the deployment's audit collector if persistent retention is required.

The worker admission cap applies per source IP, so coordinators behind a shared address share one quota. Accepted connections still respect read and total deadlines. Protocol framing checks message-specific lengths before allocating payload buffers.

## Validate the deployment

~~~powershell
mvn -f java/pom.xml test
python scripts/validate-distributed-tls.py java/target/phase19-tls.txt
~~~

The script starts separate loopback processes with disposable certificates. The [actual CLI run](../results/phase-19/arqam/tls-console.txt) shows a secure heartbeat and task exchange that matches sequential analysis, rejection of a mismatched worker ID, and failure without the required configuration. The [compatibility evidence](../results/phase-19/arqam/) includes the full regression summary and seven-engine fingerprints.
