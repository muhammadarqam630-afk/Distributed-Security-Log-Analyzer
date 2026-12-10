# Phase 15 distributed reliability

The coordinator can monitor workers over the existing TCP connection protocol. Monitored workers start unverified and become eligible for assignments after the coordinator receives a heartbeat response with the expected worker identity and probe nonce. Expiry uses monotonic elapsed time, while timestamps in health snapshots use wall-clock time.

When an exchange fails, the scheduler marks that worker unavailable and retries on another healthy worker if one is available. A later successful probe restores eligibility. Workers registered through the monitor can join while a schedule is in progress. Draining a worker stops new assignments immediately and removes the registration after the last active task finishes.

## Run and resume a local job

Compile the Java application, then start a worker in one terminal.

~~~powershell
mvn -f java/pom.xml compile
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5001 worker-one
~~~

In another terminal, choose a checkpoint directory and generate one job identifier. Use the same directory, identifier, input, and analysis settings on restart.

~~~powershell
$job = [guid]::NewGuid()
java -cp java/target/classes com.dsla.distributed.cli.CoordinatorMain --dataset datasets/sample/auth_sample.csv --workers worker-one@127.0.0.1:5001 --mode SEQUENTIAL --partition-size 16 --verify --monitor-workers --checkpoint-dir java/target/checkpoints-phase15 --job-id $job
~~~

Checkpoint storage keeps one response per task, verifies each response and the complete task plan against stored checksums, and locks the directory to one coordinator run at a time. The coordinator restores accepted responses before sending new tasks. A mismatched or damaged checkpoint fails the run explicitly. Keep the checkpoint directory on a filesystem that supports atomic moves and file locking.

The [first coordinator run](../results/phase-15/arqam/coordinator-1.txt) accepted seven responses through seven live exchanges. The [restart](../results/phase-15/arqam/coordinator-2.txt) restored all seven with zero new task attempts. Both runs verified the results against the sequential analyzer on the same 112-record sample.

The standard static registry and task protocol remain available. Heartbeat monitoring should be enabled only for workers that support the heartbeat frame types. Transport encryption and authenticated worker enrollment are separate Phase 19 requirements.

## Regression validation

The final Java suite passed 821 tests with zero failures, errors, or skips. The fault-injection tests stopped a verified local worker and confirmed real TCP reassignment, simulated registration of a replacement during a run, and verified that a fresh coordinator resumed only missing tasks after failure. Checkpoint tests also rejected damaged files, changed input, and concurrent use of one checkpoint directory.

The [standard-engine compatibility run](../results/phase-15/arqam/seven-engine-compatibility.csv) matched all seven security fingerprints on a common 1,000-record dataset, including actual CUDA, MPJ, and TCP worker runs.

Codex assisted with implementation, tests, evidence, and documentation. Muhammad Arqam is the Git author and committer.
