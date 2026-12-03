package com.dsla.benchmark;

import com.dsla.dataset.DatasetGenerator;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.parallel.MultithreadedAnalyzer.WorkerMode;
import com.dsla.reader.LogReader;
import com.dsla.report.ReportGenerator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class BenchmarkCli {

    public static boolean handles(String[] args) {

        if (args.length == 0) {
            return false;
        }

        return switch (args[0]) {

            case "generate",
                 "parallel",
                 "benchmark",
                 "--help" -> true;

            default -> false;
        };
    }

    public void execute(String[] args)
            throws IOException, InterruptedException {

        if (args.length == 0) {

            printUsage();

            return;
        }

        switch (args[0]) {

            case "generate" -> generate(args);

            case "parallel" -> runParallel(args);

            case "benchmark" -> runBenchmark(args);

            case "--help" -> printUsage();

            default -> throw new IllegalArgumentException(
                "Unknown command: " + args[0]
            );
        }
    }

    private void generate(String[] args)
            throws IOException {

        if (args.length < 3 || args.length > 4) {

            throw new IllegalArgumentException(
                "Usage: generate <output.csv> "
                + "<records> [seed]"
            );
        }

        DatasetGenerator.main(
            Arrays.copyOfRange(
                args,
                1,
                args.length
            )
        );
    }

    private void runParallel(String[] args)
            throws IOException, InterruptedException {

        if (args.length < 4 || args.length > 5) {

            throw new IllegalArgumentException(
                "Usage: parallel <dataset.csv> "
                + "<threads> <RUNNABLE|THREAD> "
                + "[report.txt]"
            );
        }

        String dataset = args[1];

        int requestedThreads =
                Integer.parseInt(args[2]);

        WorkerMode mode = WorkerMode.valueOf(
            args[3].toUpperCase(Locale.ROOT)
        );

        LogReader reader = new LogReader();

        long readingStart = System.nanoTime();

        List<LogEntry> logs =
                reader.readLogs(dataset);

        double readingMillis =
                (System.nanoTime() - readingStart)
                / 1_000_000.0;

        MultithreadedAnalyzer analyzer =
                new MultithreadedAnalyzer(
                    requestedThreads,
                    mode
                );

        long analysisStart = System.nanoTime();

        AnalysisResult result =
                analyzer.analyze(logs, 5);

        // Include malformed records skipped by LogReader.
        for (int i = 0;
                i < reader.getInvalidRecords();
                i++) {

            result.incrementInvalidLogs();
        }

        result.setExecutionTimeNanos(
            System.nanoTime() - analysisStart
        );

        result.setExecutionMode(
            "Multithreaded-" + mode.name()
        );

        int actualThreads =
                analyzer.getActualThreadCount(
                    logs.size()
                );

        System.out.println("Dataset: " + dataset);

        System.out.println(
            "Requested workers: " + requestedThreads
        );

        System.out.println(
            "Actual workers: " + actualThreads
        );

        System.out.printf(
            Locale.ROOT,
            "File reading time: %.4f ms%n",
            readingMillis
        );

        ReportGenerator generator =
                new ReportGenerator();

        generator.printReport(result);

        if (args.length == 5) {

            Path output = Path.of(args[4]);

            generator.saveReport(result, output);

            System.out.println(
                "Report saved to: " + output
            );
        }
    }

    private void runBenchmark(String[] args)
            throws IOException, InterruptedException {

        if (args.length < 7) {

            throw new IllegalArgumentException(
                "Usage: benchmark <output-directory> "
                + "<warmups> <runs> <threads-csv> "
                + "<modes-csv> <dataset.csv>..."
            );
        }

        Path outputDirectory =
                Path.of(args[1]);

        int warmups =
                Integer.parseInt(args[2]);

        int runs =
                Integer.parseInt(args[3]);

        int[] threadCounts =
                parseThreads(args[4]);

        WorkerMode[] workerModes =
                parseModes(args[5]);

        BenchmarkRunner runner =
                new BenchmarkRunner(
                    warmups,
                    runs,
                    5
                );

        List<BenchmarkResult> allResults =
                new ArrayList<>();

        for (int i = 6; i < args.length; i++) {

            String dataset = args[i];

            LogReader reader = new LogReader();

            List<LogEntry> logs =
                    reader.readLogs(dataset);

            // Benchmark clean input to avoid mixing
            // parser error handling with analysis timing.
            if (reader.getInvalidRecords() > 0) {

                throw new IllegalArgumentException(
                    "Benchmark dataset contains "
                    + "malformed records: "
                    + dataset
                );
            }

            System.out.println(
                "\nBenchmarking: " + dataset
            );

            System.out.println(
                "Records: " + logs.size()
            );

            for (WorkerMode mode : workerModes) {

                for (int threads : threadCounts) {

                    BenchmarkResult result =
                            runner.benchmark(
                                dataset,
                                logs,
                                threads,
                                mode
                            );

                    allResults.add(result);

                    printResult(result);
                }
            }
        }

        BenchmarkReportExporter exporter =
                new BenchmarkReportExporter();

        exporter.exportAll(
            allResults,
            outputDirectory
        );

        System.out.println(
            "\nBenchmark configurations: "
            + allResults.size()
        );

        System.out.println(
            "Reports saved to: "
            + outputDirectory
        );
    }

    private int[] parseThreads(String value) {

        int[] threads = Arrays.stream(
                value.split(",", -1)
            )
            .map(String::trim)
            .mapToInt(Integer::parseInt)
            .toArray();

        for (int count : threads) {

            if (count < 1) {

                throw new IllegalArgumentException(
                    "Thread counts must be positive"
                );
            }
        }

        return threads;
    }

    private WorkerMode[] parseModes(String value) {

        return Arrays.stream(
                value.split(",", -1)
            )
            .map(String::trim)
            .map(s -> s.toUpperCase(Locale.ROOT))
            .map(WorkerMode::valueOf)
            .toArray(WorkerMode[]::new);
    }

    private void printResult(
            BenchmarkResult result) {

        System.out.printf(
            Locale.ROOT,

            "%-8s | requested=%d | actual=%d "
            + "| sequential=%.3f ms "
            + "| parallel=%.3f ms "
            + "| speedup=%.4f "
            + "| efficiency=%.2f%% "
            + "| validation=%s%n",

            result.getWorkerMode(),
            result.getRequestedThreads(),
            result.getActualThreads(),
            result.getSequentialMedian(),
            result.getParallelMedian(),
            result.getSpeedup(),
            result.getEfficiency(),

            result.isResultsMatch()
                    ? "PASS"
                    : "FAIL"
        );
    }

    public static void printUsage() {

        System.out.println("""
            Distributed Security Log Analyzer

            Original sequential mode:
              Main <dataset.csv> [report.txt]

            Dataset generation:
              Main generate <output.csv> <records> [seed]

            Parallel analysis:
              Main parallel <dataset.csv> <threads> <RUNNABLE|THREAD> [report.txt]

            Performance benchmark:
              Main benchmark <output-dir> <warmups> <runs> <threads-csv> <modes-csv> <dataset.csv>...

            Help:
              Main --help
            """);
    }
}