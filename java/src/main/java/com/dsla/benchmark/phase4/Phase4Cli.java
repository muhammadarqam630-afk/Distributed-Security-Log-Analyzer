package com.dsla.benchmark.phase4;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.reader.LogReader;
import com.dsla.report.ReportGenerator;
import com.dsla.synchronization.RaceConditionDemo;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;

public final class Phase4Cli {

    public static boolean handles(String[] args) {

        if (args.length == 0) {
            return false;
        }

        return switch (args[0]) {

            case "race",
                 "sync-benchmark",
                 "producer-consumer",
                 "pipeline-benchmark" -> true;

            default -> false;
        };
    }

    public void execute(String[] args)
            throws Exception {

        switch (args[0]) {

            case "race" ->
                RaceConditionDemo.main(
                    Arrays.copyOfRange(
                        args, 1, args.length
                    )
                );

            case "sync-benchmark" ->
                SynchronizationBenchmark.main(
                    Arrays.copyOfRange(
                        args, 1, args.length
                    )
                );

            case "producer-consumer" ->
                runPipeline(args);

            case "pipeline-benchmark" ->
                runBenchmark(args);

            default ->
                throw new IllegalArgumentException(
                    "Unknown Phase 4 command"
                );
        }
    }

    private void runPipeline(String[] args)
            throws Exception {

        if (args.length < 4 || args.length > 5) {

            throw new IllegalArgumentException(
                "Usage: producer-consumer <dataset.csv> "
                + "<consumers> <capacity> [report.txt]"
            );
        }

        LogReader reader = new LogReader();

        List<LogEntry> logs =
                reader.readLogs(args[1]);

        int consumers = Integer.parseInt(args[2]);

        int capacity = Integer.parseInt(args[3]);

        long start = System.nanoTime();

        AnalysisResult result =
                new ProducerConsumerAdapter().analyze(
                    logs,
                    consumers,
                    capacity
                );

        for (int i = 0; i < reader.getInvalidRecords(); i++) {

            result.incrementInvalidLogs();
        }

        result.setExecutionTimeNanos(
            System.nanoTime() - start
        );

        result.setExecutionMode("Producer-Consumer");

        ReportGenerator generator =
                new ReportGenerator();

        generator.printReport(result);

        if (args.length == 5) {

            generator.saveReport(
                result,
                Path.of(args[4])
            );
        }
    }

    private void runBenchmark(String[] args)
            throws Exception {

        if (args.length < 7) {

            throw new IllegalArgumentException(
                "Usage: pipeline-benchmark <output-directory> "
                + "<warmups> <runs> <consumers-csv> "
                + "<capacities-csv> <dataset.csv>..."
            );
        }

        Path output = Path.of(args[1]);

        int warmups = Integer.parseInt(args[2]);

        int runs = Integer.parseInt(args[3]);

        int[] consumers = parseNumbers(args[4]);

        int[] capacities = parseNumbers(args[5]);

        PipelineBenchmark benchmark =
                new PipelineBenchmark(
                    new ProducerConsumerAdapter()
                );

        List<PipelineBenchmark.Result> results =
                new ArrayList<>();

        for (int i = 6; i < args.length; i++) {

            LogReader reader = new LogReader();

            List<LogEntry> logs =
                    reader.readLogs(args[i]);

            if (reader.getInvalidRecords() != 0) {

                throw new IllegalArgumentException(
                    "Benchmark requires clean records"
                );
            }

            for (int workers : consumers) {

                for (int capacity : capacities) {

                    var result = benchmark.benchmark(
                        args[i],
                        logs,
                        workers,
                        capacity,
                        warmups,
                        runs
                    );

                    results.add(result);

                    System.out.printf(
                        java.util.Locale.ROOT,

                        "%s | consumers=%d | capacity=%d "
                        + "| speedup=%.4f "
                        + "| throughput=%.2f "
                        + "| validation=PASS%n",

                        args[i],
                        workers,
                        capacity,
                        result.speedup(),
                        result.throughput()
                    );
                }
            }
        }

        new PipelineReportExporter().export(
            results,
            output
        );

        System.out.println(
            "Configurations completed: "
            + results.size()
        );
    }

    private int[] parseNumbers(String value) {

        int[] numbers = Arrays.stream(
                value.split(",", -1)
            )
            .map(String::trim)
            .mapToInt(Integer::parseInt)
            .toArray();

        for (int number : numbers) {

            if (number < 1) {

                throw new IllegalArgumentException(
                    "Configuration values must be positive"
                );
            }
        }

        return numbers;
    }

    public static void printUsage() {

        System.out.println("""
            Phase 4 commands:

            race <threads> <increments-per-thread>

            sync-benchmark <output-dir> <operations> <warmups> <runs>

            producer-consumer <dataset.csv> <consumers> <capacity> [report.txt]

            pipeline-benchmark <output-dir> <warmups> <runs> <consumers-csv> <capacities-csv> <dataset.csv>...
            """);
    }
}