package com.dsla.desktop.backend;

import com.dsla.benchmark.phase6.DistributedEngine.Worker;
import com.dsla.detection.ThreatDetector;
import com.dsla.finalbench.MpiProcessAdapter;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.mpi.MpiSecurity;
import com.dsla.parser.LogParser;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Runs real engines on bounded batches and reconstructs the complete dataset report. */
final class LargeDatasetAnalysis {
    static final int BATCH_RECORDS = 500_000;
    static final long FILE_THRESHOLD_BYTES = 256L * 1024 * 1024;
    private static final String HEADER = "timestamp,ip,username,status";

    private LargeDatasetAnalysis() {}

    static boolean applies(Path dataset) throws IOException {
        return Files.size(dataset) >= FILE_THRESHOLD_BYTES;
    }

    static AnalysisResult run(RunRequest request, Path output, int batchRecords) throws Exception {
        if (batchRecords < 1) {
            throw new IllegalArgumentException("Invalid batch size");
        }
        if (request.engine() == Engine.DISTRIBUTED && request.workerFile() == null) {
            try (var workers = new LocalWorkers(output, request.workers())) {
                return run(request, output, batchRecords, workers.list());
            }
        }
        List<Worker> workers = request.engine() == Engine.DISTRIBUTED
                ? LocalWorkers.read(request.workerFile()) : List.of();
        return run(request, output, batchRecords, workers);
    }

    private static AnalysisResult run(RunRequest request, Path output, int batchRecords, List<Worker> workers)
            throws Exception {
        var parser = new LogParser();
        var sequential = new SequentialAnalyzer(request.threshold());
        Map<String, Integer> byIp = new HashMap<>(), byUser = new HashMap<>();
        int total = 0, successful = 0, failed = 0;
        long analysisNanos = 0;
        try (var reader = Files.newBufferedReader(request.dataset()); var history = new FailureHistory(output)) {
            String header = reader.readLine();
            if (header != null) {
                LogReader.requireHeader(header);
            }
            boolean mpi = request.engine() == Engine.MPI;
            for (int batch = 1; ; batch++) {
                var logs = new ArrayList<LogEntry>();
                int invalid = 0;
                Path input = mpi ? Files.createTempFile(output, "mpi-input-", ".csv") : null;
                AnalysisResult result;
                try {
                    try (var writer = mpi ? Files.newBufferedWriter(input) : null) {
                        if (writer != null) {
                            writer.write(HEADER);
                            writer.newLine();
                        }
                        for (int i = 0; i < batchRecords; i++) {
                            String line = reader.readLine();
                            if (line == null) {
                                break;
                            }
                            if (writer != null) {
                                writer.write(line);
                                writer.newLine();
                            }
                            LogEntry log = parser.parse(line);
                            if (log == null) {
                                invalid++;
                            } else {
                                logs.add(log);
                            }
                        }
                    }
                    if (logs.isEmpty() && invalid == 0) {
                        break;
                    }
                    if (mpi) {
                        result = verifiedMpiBatch(request, output, batch, input,
                                sequential.analyze(logs, invalid));
                    } else {
                        result = AnalysisJob.runEngine(request, logs, invalid, workers, output);
                        if (request.engine() != Engine.SEQUENTIAL) {
                            MpiSecurity.requireMatch(sequential.analyze(logs, invalid), result);
                        }
                    }
                } finally {
                    if (input != null) {
                        Files.deleteIfExists(input);
                    }
                }
                analysisNanos += result.getExecutionTimeNanos();
                long started = System.nanoTime();
                total = Math.addExact(total, result.getTotalLogs());
                successful = Math.addExact(successful, result.getSuccessfulLogins());
                failed = Math.addExact(failed, result.getFailedLogins());
                result.getFailuresByIp().forEach((key, count) -> byIp.merge(key, count, Math::addExact));
                result.getFailuresByUsername().forEach((key, count) -> byUser.merge(key, count, Math::addExact));
                if (history.append(logs) != result.getFailedLogins()) {
                    throw new IOException("Batch failed-event history does not match the engine result");
                }
                analysisNanos += System.nanoTime() - started;
                System.out.println("Verified batch " + batch + " | records processed: " + total);
            }
            long started = System.nanoTime();
            AnalysisResult combined = new AnalysisResult(total, successful, failed, byIp, byUser, Map.of(), Map.of());
            ThreatDetector.addCountAlerts(combined, request.threshold());
            history.addBurstAlerts(combined, request.threshold());
            combined.setExecutionTimeNanos(analysisNanos + System.nanoTime() - started);
            combined.setExecutionMode(request.engine().toString());
            return combined;
        }
    }

    private static AnalysisResult verifiedMpiBatch(RunRequest request, Path output, int batch, Path input,
            AnalysisResult reference) throws Exception {
        var evidence = new MpiProcessAdapter().execute(Path.of("."), request.python(),
                new MpiProcessAdapter.Request(input, output.resolve("mpi-batch-" + batch),
                        request.ranks(), request.threshold(), 0, 1,
                        Duration.ofSeconds(Math.max(2, request.timeoutSeconds() - 2))));
        // The verified MPI fingerprint covers the counts and maps supplied by the reference.
        if (!MpiSecurity.digest(reference).equals(evidence.securitySha256())) {
            throw new IOException("MPI batch security fingerprint mismatch");
        }
        var snapshot = ReportSnapshot.parse(Files.readString(evidence.output().resolve("security.txt"))
                .replace("\r\n", "\n"));
        reference.setExecutionTimeNanos(Math.round(snapshot.analysisMillis() * 1_000_000));
        return reference;
    }
}
