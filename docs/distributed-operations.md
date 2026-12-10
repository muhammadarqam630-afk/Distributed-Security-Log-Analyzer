# Distributed Operations

Set `DSLA_REQUIRE_TLS=true` on each WorkerMain and CoordinatorMain process. Give each worker a certificate for its configured IPv4 address and worker ID. The [TLS guide](phase-19-backend-security.md) lists the certificate purposes, trust stores, and password-file settings.

Run a verified local deployment with synthetic data before using remote endpoints. Use the [CLI validation script](../scripts/validate-distributed-tls.py) for a reproducible loopback check with temporary certificates.

## Monitor and resume a job

Start the workers, then run the coordinator with `--monitor-workers`. Confirm that the worker probes succeed and that the report lists the expected participating worker IDs. The scheduler only sends work to workers whose registrations are eligible.

~~~powershell
$checkpoint = 'java/target/checkpoints-demo'
$jobId = [guid]::NewGuid()
java -cp java/target/classes com.dsla.distributed.cli.CoordinatorMain --dataset datasets/sample/auth_sample.csv --workers worker-a@127.0.0.1:5001 --monitor-workers --checkpoint-dir $checkpoint --job-id $jobId --verify
~~~

Preserve the job ID, checkpoint directory, input, and analysis settings when restarting. On restart, review the counts for restored responses and new attempts. Checkpoints contain result data and should stay in an access-restricted directory.

Use the worker admission limit when several coordinators can share the endpoint. A connection quota is counted per remote IP, so coordinators behind the same address share it. Retry and deadline settings belong to the coordinator and worker processes respectively.

See [checkpoint and reassignment behavior](phase-15-distributed-reliability.md) and [troubleshooting](troubleshooting.md).
