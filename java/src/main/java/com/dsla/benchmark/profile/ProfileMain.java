package com.dsla.benchmark.profile;

import com.dsla.finalbench.ComparisonMain;
import com.dsla.mpi.MpiSecurity;
import com.dsla.reader.LogReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Runs one engine per JVM over pre-parsed authentication records. */
public final class ProfileMain {
    private ProfileMain() {}

    public static void main(String[] args) throws Exception {
        if (args.length < 9 || args.length > 10) {
            throw new IllegalArgumentException(
                    "Usage: ProfileMain INPUT OUTPUT ENGINE THREADS THRESHOLD WARMUPS RUNS SAMPLE_MS ENV [CUDA_EXE]");
        }
        Path dataset = Path.of(args[0]);
        Path output = Path.of(args[1]);
        var engine = ProfileEngine.valueOf(args[2]);
        int threads = bounded(args[3], 1, 64);
        int threshold = bounded(args[4], 1, Integer.MAX_VALUE);
        int warmups = bounded(args[5], 0, 20);
        int runs = bounded(args[6], 1, 50);
        int interval = bounded(args[7], 1, 1000);
        String environment = args[8];
        if (!environment.matches("[A-Za-z0-9._-]{1,80}") || (engine == ProfileEngine.CUDA) != (args.length == 10)) {
            throw new IllegalArgumentException("Invalid environment identifier or missing/unexpected CUDA executable");
        }
        Path cuda = args.length == 10 ? Path.of(args[9]) : null;
        if (Files.exists(output)) {
            throw new IllegalArgumentException("Output already exists");
        }
        String inputHash = ComparisonMain.sha(dataset);
        var reader = new LogReader();
        var logs = List.copyOf(reader.readLogs(dataset.toString()));
        var reference = ProfileEngine.SEQUENTIAL.analyze(logs, reader.getInvalidRecords(), 1, threshold, null);
        if (logs.isEmpty() || reference.getInvalidLogs() > 0) {
            throw new IllegalArgumentException("Profiling requires nonempty, valid authentication logs");
        }
        String fingerprint = MpiSecurity.digest(reference);

        for (int i = 0; i < warmups; i++) {
            MpiSecurity.requireMatch(reference, engine.analyze(logs, 0, threads, threshold, cuda));
        }
        Files.createDirectory(output);
        try (var trials = Files.newBufferedWriter(output.resolve("jvm-trials.csv"));
             var collections = Files.newBufferedWriter(output.resolve("gc-trials.csv"))) {
            ProfileCsv.writeHeaders(trials, collections);
            for (int trial = 1; trial <= runs; trial++) {
                var reading = JvmProfiler.measure(() -> engine.analyze(logs, 0, threads, threshold, cuda), interval);
                MpiSecurity.requireMatch(reference, reading.value());
                ProfileCsv.writeTrial(trials, collections, engine, logs.size(), threads, threshold, trial,
                        environment, inputHash, fingerprint, reading);
            }
        }
        if (!inputHash.equals(ComparisonMain.sha(dataset))) {
            throw new IllegalStateException("Dataset changed during profiling");
        }
        Files.writeString(output.resolve("PASS.txt"), "Every trial matched the sequential security reference.\n");
    }

    private static int bounded(String argument, int minimum, int maximum) {
        int value = Integer.parseInt(argument);
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException("Profile parameter outside supported bounds");
        }
        return value;
    }
}
