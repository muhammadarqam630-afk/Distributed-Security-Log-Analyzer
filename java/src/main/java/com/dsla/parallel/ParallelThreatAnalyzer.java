package com.dsla.parallel;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.detection.ThreatDetector;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.parser.AuthenticationLogDecoder;
import com.dsla.parser.AuthenticationLogDecoder.Attempt;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Decodes ordered batches and evaluates independent correlation rules concurrently. */
public final class ParallelThreatAnalyzer {
    private final int failureThreshold;
    private final DetectionWindows windows;
    private final LoginHours hours;
    private final int maxThreads;
    private final int batchSize;

    public ParallelThreatAnalyzer(int failureThreshold, DetectionWindows windows, LoginHours hours,
                                  int maxThreads, int batchSize) {
        if (failureThreshold < 1 || maxThreads < 1 || batchSize < 1) {
            throw new IllegalArgumentException("Failure threshold, thread limit, and batch size must be positive");
        }
        this.failureThreshold = failureThreshold;
        this.windows = Objects.requireNonNull(windows, "Detection windows");
        this.hours = hours;
        this.maxThreads = maxThreads;
        this.batchSize = batchSize;
    }

    public record Execution(AnalysisResult result, int workersUsed) {}

    public AnalysisResult analyze(List<LogEntry> logs, int invalidRecords) throws InterruptedException {
        return execute(logs, invalidRecords).result();
    }

    public Execution execute(List<LogEntry> logs, int invalidRecords) throws InterruptedException {
        if (invalidRecords < 0) {
            throw new IllegalArgumentException("Invalid record count cannot be negative");
        }

        checkInterrupted();
        long start = System.nanoTime();
        Objects.requireNonNull(logs, "Log records");
        var detector = hours == null ? ThreatDetector.withWindows(failureThreshold, windows)
                : ThreatDetector.withLoginHours(failureThreshold, windows, hours);
        for (int i = 0; i < invalidRecords; i++) {
            detector.recordInvalidLog();
        }

        int batches = (int) ((logs.size() + (long) batchSize - 1) / batchSize);
        int workers = Math.min(batches, Math.min(maxThreads, Runtime.getRuntime().availableProcessors()));
        AnalysisResult result;
        if (workers <= 1) {
            for (LogEntry log : logs) {
                checkInterrupted();
                apply(detector, AuthenticationLogDecoder.decode(log));
            }
            result = detector.finish();
        } else {
            var pool = Executors.newFixedThreadPool(workers);
            try {
                decodeBatches(detector, logs.toArray(LogEntry[]::new), workers, pool);
                result = detector.finishInParallel(pool);
                checkInterrupted();
            } finally {
                pool.shutdownNow();
            }
        }
        result.setExecutionMode("Parallel threat detection");
        result.setExecutionTimeNanos(System.nanoTime() - start);
        return new Execution(result, workers);
    }

    private void decodeBatches(ThreatDetector detector, LogEntry[] logs, int workers, ExecutorService pool)
            throws InterruptedException {
        var completed = new ExecutorCompletionService<DecodedBatch>(pool);
        var pending = new HashSet<Future<DecodedBatch>>();
        var ready = new HashMap<Integer, Attempt[]>();
        int nextSubmit = 0;
        int nextApply = 0;
        long batchLimit = 2L * workers;

        try {
            while (nextApply < logs.length) {
                while (nextSubmit < logs.length && (long) pending.size() + ready.size() < batchLimit) {
                    int start = nextSubmit;
                    int end = start + Math.min(batchSize, logs.length - start);
                    pending.add(completed.submit(() -> new DecodedBatch(start, decode(logs, start, end))));
                    nextSubmit = end;
                }

                var future = completed.take();
                pending.remove(future);
                var batch = future.get();
                ready.put(batch.offset(), batch.attempts());

                Attempt[] ordered;
                while ((ordered = ready.remove(nextApply)) != null) {
                    for (Attempt attempt : ordered) {
                        checkInterrupted();
                        apply(detector, attempt);
                    }
                    nextApply += ordered.length;
                }
            }
        } catch (ExecutionException failedBatch) {
            throw new IllegalStateException("Authentication log batch failed", failedBatch.getCause());
        } finally {
            pending.forEach(future -> future.cancel(true));
        }
    }

    private record DecodedBatch(int offset, Attempt[] attempts) {}

    private static void checkInterrupted() throws InterruptedException {
        if (Thread.interrupted()) {
            throw new InterruptedException("Parallel threat analysis interrupted");
        }
    }

    private static Attempt[] decode(LogEntry[] logs, int start, int end) throws InterruptedException {
        var decoded = new Attempt[end - start];
        for (int i = start; i < end; i++) {
            if (Thread.interrupted()) {
                throw new InterruptedException("Authentication log batch interrupted");
            }
            decoded[i - start] = AuthenticationLogDecoder.decode(logs[i]);
        }
        return decoded;
    }

    private static void apply(ThreatDetector detector, Attempt attempt) {
        if (attempt == null) {
            detector.recordInvalidLog();
        } else {
            detector.processLog(attempt.timestamp(), attempt.ip(), attempt.username(), attempt.status());
        }
    }
}
