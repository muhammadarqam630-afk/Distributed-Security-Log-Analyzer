package com.dsla.benchmark;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.finalbench.ComparisonMain;
import com.dsla.model.AnalysisResult;
import com.dsla.mpi.MpiSecurity;
import com.dsla.parallel.ParallelThreatAnalyzer;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;

public final class ParallelDetectionBenchmark {
    private ParallelDetectionBenchmark() {}

    public static void main(String[] args) throws Exception {
        execute(args, System.out);
    }

    static void execute(String[] args, PrintStream output) throws Exception {
        if (args.length != 6) {
            throw new IllegalArgumentException("Usage: <csv> <threshold> <threads> <batch-size> <warmups> <runs>");
        }

        var dataset = Path.of(args[0]);
        int threshold = Integer.parseInt(args[1]);
        int threads = Integer.parseInt(args[2]);
        int batchSize = Integer.parseInt(args[3]);
        int warmups = Integer.parseInt(args[4]);
        int runs = Integer.parseInt(args[5]);
        if (warmups < 0 || runs < 1 || warmups > 100 || runs > 100) {
            throw new IllegalArgumentException("Use 0–100 warmups and 1–100 measured runs");
        }

        var windows = DetectionWindows.uniform(Duration.ofMinutes(1));
        var hours = new LoginHours(LocalTime.of(9, 0), LocalTime.of(17, 0));
        var sequential = SequentialAnalyzer.withAdvancedDetection(threshold, windows, hours);
        var parallel = new ParallelThreatAnalyzer(threshold, windows, hours, threads, batchSize);
        var datasetHash = ComparisonMain.sha(dataset);
        var reader = new LogReader();
        var records = reader.readLogs(dataset.toString());
        int invalid = reader.getInvalidRecords();
        if (records.isEmpty()) {
            throw new IllegalArgumentException("Benchmark requires at least one parsed record");
        }
        if (!datasetHash.equals(ComparisonMain.sha(dataset))) {
            throw new IllegalStateException("Dataset changed while being read");
        }

        output.println("run,parsed_records,reader_invalid,threshold,threads_limit,batch_size,dataset_sha256,"
                + "sequential_ns,parallel_ns,workers_used,security_sha256");
        var validator = new ResultValidator();
        for (int trial = 0; trial < warmups + runs; trial++) {
            AnalysisResult reference;
            ParallelThreatAnalyzer.Execution execution;
            if (trial % 2 == 0) {
                reference = sequential.analyze(records, invalid);
                execution = parallel.execute(records, invalid);
            } else {
                execution = parallel.execute(records, invalid);
                reference = sequential.analyze(records, invalid);
            }

            AnalysisResult candidate = execution.result();
            validator.requireMatch(reference, candidate);
            String fingerprint = MpiSecurity.digest(reference);
            if (!fingerprint.equals(MpiSecurity.digest(candidate))) {
                throw new IllegalStateException("Security fingerprint mismatch");
            }
            if (trial >= warmups) {
                output.println(String.join(",", Integer.toString(trial - warmups + 1),
                        Integer.toString(records.size()), Integer.toString(invalid), Integer.toString(threshold),
                        Integer.toString(threads), Integer.toString(batchSize), datasetHash,
                        Long.toString(reference.getExecutionTimeNanos()),
                        Long.toString(candidate.getExecutionTimeNanos()), Integer.toString(execution.workersUsed()),
                        fingerprint));
            }
        }
    }
}
