package com.dsla.distributed.cli;

import com.dsla.benchmark.ResultValidator;
import com.dsla.distributed.analysis.DistributedAnalyzer;
import com.dsla.distributed.analysis.DistributedConfiguration;
import com.dsla.distributed.analysis.DistributedExecutionResult;
import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.coordinator.WorkerHealthRegistry;
import com.dsla.distributed.coordinator.WorkerHeartbeatMonitor;
import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.scheduler.RetryPolicy;
import com.dsla.distributed.scheduler.TaskAttempt;
import com.dsla.distributed.scheduler.TaskExecutionException;
import com.dsla.distributed.security.TlsSettings;
import com.dsla.distributed.security.TlsTransport;
import com.dsla.distributed.security.SecurityAudit;
import com.dsla.model.LogEntry;
import com.dsla.reader.LogReader;
import com.dsla.report.ReportGenerator;
import com.dsla.sequential.SequentialAnalyzer;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** Distributed entry point for static and monitored worker pools. */
public final class CoordinatorMain {
    private CoordinatorMain() { }
    private static final Set<String> VALUES = Set.of("--dataset", "--workers", "--mode", "--partition-size",
            "--parallelism", "--task-threshold", "--failure-threshold", "--concurrency", "--max-attempts",
            "--retry-delay-ms", "--connect-timeout-ms", "--read-timeout-ms", "--operation-timeout-ms", "--report",
            "--heartbeat-interval-ms", "--heartbeat-timeout-ms", "--worker-wait-ms", "--checkpoint-dir", "--job-id");
    private static final Set<String> FLAGS = Set.of("--verify", "--attempts", "--monitor-workers");

    record Options(String dataset, WorkerRegistry registry, DistributedConfiguration configuration,
                   Path report, boolean verify, boolean attempts, Monitoring monitoring) { }

    record Monitoring(Duration interval, Duration timeout, Duration workerWait, Path checkpoints, UUID jobId) {}

    public static void main(String[] args) {
        try {
            run(args, System.out);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            System.err.println("Distributed analysis interrupted");
            System.exit(1);
        } catch (IllegalArgumentException invalid) {
            System.err.println("Invalid coordinator configuration. Use --help for usage.");
            System.exit(2);
        } catch (Exception failure) {
            System.err.println("Distributed analysis failed. Check transport, input and worker status.");
            System.exit(1);
        }
    }

    public static void run(String[] args, PrintStream out) throws Exception {
        if (args.length == 1 && ("--help".equals(args[0]) || "-h".equals(args[0]))) {
            printHelp(out);
            return;
        }
        Options options = parse(args);
        var tls = TlsSettings.loadEnvironment();
        if (tls == null) {
            runConfigured(options, null, out);
            return;
        }
        var audit = new SecurityAudit("coordinator");
        audit.record(SecurityAudit.Event.TLS_JOB_STARTED);
        try {
            runConfigured(options, tls, out);
            audit.record(SecurityAudit.Event.TLS_JOB_COMPLETED);
        } catch (Exception failure) {
            audit.record(SecurityAudit.Event.TLS_JOB_FAILED);
            throw failure;
        }
    }

    private static void runConfigured(Options options, TlsTransport tls, PrintStream out) throws Exception {
        if (options.report() != null) {
            Path input = Path.of(options.dataset()).toAbsolutePath().normalize();
            Path output = options.report().toAbsolutePath().normalize();
            if (input.equals(output) || (Files.exists(output) && Files.isSameFile(input, output))) {
                throw new IllegalArgumentException("Report must not overwrite the input dataset");
            }
        }
        var config = options.configuration();
        var client = tls == null
                ? new WorkerClient(config.connectTimeoutMs(), config.readTimeoutMs(), config.operationTimeoutMs())
                : WorkerClient.secure(config.connectTimeoutMs(), config.readTimeoutMs(), config.operationTimeoutMs(), tls);
        var reader = new LogReader();
        long readStart = System.nanoTime();
        var logs = reader.readLogs(options.dataset());
        long readNanos = System.nanoTime() - readStart;
        out.println("===== DSLA DISTRIBUTED COORDINATOR =====");
        out.println("Dataset: " + options.dataset());
        out.println("Configured workers: " + options.registry().size());
        out.println(tls == null ? "Transport: plaintext TCP" : "Transport: mutual TLS");
        out.println("Worker mode: " + config.mode());
        out.println("Partition size: " + config.partitionSize());
        out.println("Worker parallelism: " + config.workerParallelism());
        out.println("Task threshold: " + config.taskThreshold());
        out.println("Failure threshold: " + config.failureThreshold());
        out.println("Maximum concurrency: " + config.maxConcurrentTasks());
        out.println("Maximum attempts per task: " + config.retryPolicy().maxAttempts());
        out.println("Reader invalid records: " + reader.getInvalidRecords());
        DistributedExecutionResult execution;
        try {
            execution = execute(options, client, logs, reader.getInvalidRecords(), out);
        } catch (TaskExecutionException failure) {
            for (var attempt : failure.attempts()) printAttempt(out, attempt);
            out.println("Exhausted task: " + failure.taskId());
            out.println("DISTRIBUTED ANALYSIS FAILED: retry budget exhausted");
            throw failure;
        }
        var result = execution.securityResult();
        var schedule = execution.schedule();
        if (options.attempts()) {
            for (var attempt : schedule.attempts()) printAttempt(out, attempt);
        }
        out.println("Generated tasks: " + execution.taskCount());
        out.println("Accepted responses: " + schedule.responses().size());
        long unique = schedule.responses().stream().map(r -> r.taskId()).distinct().count();
        out.println("Accepted unique task identifiers: " + unique);
        out.println("Records covered by worker results: " + execution.inputRecords());
        out.println("Participating workers: " + schedule.successfulWorkers().size());
        out.println("Successful worker IDs: " + new TreeSet<>(schedule.successfulWorkers()));
        out.println("Total attempts: " + schedule.attempts().size());
        if (options.monitoring() != null && options.monitoring().checkpoints() != null) {
            long newlyAccepted = schedule.attempts().stream()
                    .filter(attempt -> attempt.outcome() == TaskAttempt.Outcome.SUCCESS).count();
            out.println("Restored checkpoint responses: " + (schedule.responses().size() - newlyAccepted));
        }
        out.println("Failed attempts: " + schedule.failedAttempts());
        out.println("Retry attempts: " + schedule.retryAttempts());
        out.println("Worker reassignments: " + schedule.reassignments());
        out.println("Ignored duplicate responses: " + schedule.duplicateResponses());
        out.println("Peak concurrent exchanges: " + schedule.peakConcurrentExchanges());
        out.printf(Locale.ROOT, "CSV read time (ms): %.4f%n", readNanos / 1_000_000.0);
        out.printf(Locale.ROOT, "Partition time (ms): %.4f%n", execution.partitionMilliseconds());
        out.printf(Locale.ROOT, "Scheduling time (ms): %.4f%n", execution.schedulingMilliseconds());
        out.printf(Locale.ROOT, "Merge time (ms): %.4f%n", execution.mergeMilliseconds());
        out.printf(Locale.ROOT, "Global detection time (ms): %.4f%n", execution.globalDetectionMilliseconds());
        out.printf(Locale.ROOT, "Total analysis time (ms): %.4f%n", execution.totalExecutionMilliseconds());
        if (options.verify()) {
            long verifyStart = System.nanoTime();
            var reference = new SequentialAnalyzer(config.failureThreshold()).analyze(logs, reader.getInvalidRecords());
            new ResultValidator().requireMatch(reference, result);
            out.printf(Locale.ROOT, "Reference verification time (ms): %.4f%n",
                    (System.nanoTime() - verifyStart) / 1_000_000.0);
            out.println("Structured security equivalence: true");
        } else {
            out.println("Structured security equivalence: not requested");
        }
        ReportGenerator reports = new ReportGenerator();
        out.print(reports.generateReport(result));
        if (options.report() != null) {
            reports.saveReport(result, options.report());
            out.println("Report saved: " + options.report());
        }
        out.println("DISTRIBUTED ANALYSIS COMPLETE");
    }

    private static DistributedExecutionResult execute(Options options, WorkerClient client, List<LogEntry> logs, int invalid,
                                                      PrintStream out) throws Exception {
        var config = options.configuration();
        var monitoring = options.monitoring();
        if (monitoring == null) {
            return new DistributedAnalyzer(config, options.registry(), client).execute(logs, invalid);
        }
        var workers = new WorkerHealthRegistry(Clock.systemUTC(), monitoring.timeout());
        try (var monitor = new WorkerHeartbeatMonitor(workers, client::probe, monitoring.interval(),
                Math.min(options.registry().size(), config.maxConcurrentTasks()))) {
            options.registry().endpoints().forEach(monitor::register);
            var analyzer = monitoring.checkpoints() == null
                    ? new DistributedAnalyzer(config, workers, monitoring.workerWait(), client)
                    : new DistributedAnalyzer(config, workers, monitoring.workerWait(),
                            monitoring.checkpoints(), monitoring.jobId(), client);
            var result = analyzer.execute(logs, invalid);
            var counts = monitor.probeCounts();
            out.println("Heartbeat probes succeeded: " + counts.successful());
            out.println("Heartbeat probes failed: " + counts.failed());
            workers.snapshot().forEach(worker -> out.printf("Worker %s health: %s%n",
                    worker.endpoint().workerId(), worker.state()));
            return result;
        }
    }

    static Options parse(String[] args) {
        Map<String, String> values = new HashMap<>();
        Set<String> flags = new HashSet<>();
        for (int i = 0; i < args.length; i++) {
            String key = args[i];
            if (FLAGS.contains(key)) {
                if (!flags.add(key)) throw new IllegalArgumentException("Repeated option: " + key);
            } else if (VALUES.contains(key)) {
                if (i + 1 >= args.length || args[i + 1].startsWith("--") || args[i + 1].isBlank()) {
                    throw new IllegalArgumentException("Missing value for " + key);
                }
                if (values.putIfAbsent(key, args[++i]) != null) {
                    throw new IllegalArgumentException("Repeated option: " + key);
                }
            } else {
                throw new IllegalArgumentException("Unknown option: " + key + "; use --help");
            }
        }
        if (!values.containsKey("--dataset") || !values.containsKey("--workers")) {
            throw new IllegalArgumentException("--dataset and --workers are required; use --help");
        }
        var defaults = DistributedConfiguration.defaults();
        ProcessingMode mode = ProcessingMode.valueOf(values.getOrDefault("--mode", defaults.mode().name())
                .toUpperCase(Locale.ROOT));
        var config = new DistributedConfiguration(number(values, "--partition-size", defaults.partitionSize()), mode,
                number(values, "--parallelism", mode == ProcessingMode.SEQUENTIAL ? 1 : defaults.workerParallelism()),
                number(values, "--task-threshold", defaults.taskThreshold()),
                number(values, "--failure-threshold", defaults.failureThreshold()),
                number(values, "--concurrency", defaults.maxConcurrentTasks()),
                new RetryPolicy(number(values, "--max-attempts", defaults.retryPolicy().maxAttempts()),
                        number(values, "--retry-delay-ms", defaults.retryPolicy().retryDelayMs())),
                number(values, "--connect-timeout-ms", defaults.connectTimeoutMs()),
                number(values, "--read-timeout-ms", defaults.readTimeoutMs()),
                number(values, "--operation-timeout-ms", defaults.operationTimeoutMs()));
        return new Options(values.get("--dataset"), WorkerRegistry.parse(values.get("--workers")), config,
                values.containsKey("--report") ? Path.of(values.get("--report")) : null,
                flags.contains("--verify"), flags.contains("--attempts"), monitoring(values, flags));
    }
    private static Monitoring monitoring(Map<String, String> values, Set<String> flags) {
        boolean enabled = flags.contains("--monitor-workers");
        if (!enabled) {
            if (values.containsKey("--heartbeat-interval-ms") || values.containsKey("--heartbeat-timeout-ms")
                    || values.containsKey("--worker-wait-ms") || values.containsKey("--checkpoint-dir")
                    || values.containsKey("--job-id")) {
                throw new IllegalArgumentException("Heartbeat and checkpoint options require --monitor-workers");
            }
            return null;
        }

        int interval = number(values, "--heartbeat-interval-ms", 1000);
        int timeout = number(values, "--heartbeat-timeout-ms", 5000);
        int wait = number(values, "--worker-wait-ms", 10000);
        if (interval < 1 || timeout <= interval || wait < 1 || wait > 300000) {
            throw new IllegalArgumentException("Invalid heartbeat interval, timeout, or worker wait");
        }
        boolean checkpointed = values.containsKey("--checkpoint-dir");
        if (checkpointed != values.containsKey("--job-id")) {
            throw new IllegalArgumentException("--checkpoint-dir and --job-id must be supplied together");
        }
        return new Monitoring(Duration.ofMillis(interval), Duration.ofMillis(timeout), Duration.ofMillis(wait),
                checkpointed ? Path.of(values.get("--checkpoint-dir")) : null,
                checkpointed ? UUID.fromString(values.get("--job-id")) : null);
    }

    private static int number(Map<String,String> values, String key, int defaultValue) {
        return values.containsKey(key) ? Integer.parseInt(values.get(key)) : defaultValue;
    }
    private static void printAttempt(PrintStream out, TaskAttempt attempt) {
        out.printf(Locale.ROOT, "Task=%s Index=%d Attempt=%d Worker=%s Outcome=%s ExchangeMs=%.4f%n",
                attempt.taskId(), attempt.taskIndex(), attempt.attemptNumber(), attempt.workerId(),
                attempt.outcome(), attempt.elapsedMilliseconds());
    }
    private static void printHelp(PrintStream out) {
        out.println("DSLA distributed coordinator");
        out.println("Set DSLA_REQUIRE_TLS=true and configure TLS stores for authenticated transport.");
        out.println("Required: --dataset <CSV> --workers <id@IPv4:port,...>");
        out.println("Options: --mode SEQUENTIAL|MULTITHREADED|FORK_JOIN (default FORK_JOIN)");
        out.println("--partition-size 1024 --parallelism 4 (1 for sequential by default)");
        out.println("--task-threshold 128 --failure-threshold 5 --concurrency 3");
        out.println("--max-attempts 3 --retry-delay-ms 50");
        out.println("--connect-timeout-ms 2000 --read-timeout-ms 15000 --operation-timeout-ms 30000");
        out.println("--verify (full structured sequential comparison) --attempts (print attempt telemetry)");
        out.println("--monitor-workers [--heartbeat-interval-ms 1000 --heartbeat-timeout-ms 5000 --worker-wait-ms 10000]");
        out.println("--checkpoint-dir <path> --job-id <UUID> (optional, requires --monitor-workers)");
        out.println("--report <path> (optional security report export; written only after success)");
    }
}
