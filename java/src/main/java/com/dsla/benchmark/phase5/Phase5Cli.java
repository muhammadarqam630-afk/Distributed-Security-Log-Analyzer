package com.dsla.benchmark.phase5;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.reader.LogReader;
import com.dsla.report.ReportGenerator;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.benchmark.ResultValidator;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class Phase5Cli {

    public static boolean handles(String[] args) {

        if (args.length == 0) {
            return false;
        }

        return switch (args[0]) {

            case "forkjoin",
                 "forkjoin-benchmark",
                 "forkjoin-confirm",
                 "work-stealing" -> true;

            default -> false;
        };
    }

    private final ForkJoinEngine engine;

    public Phase5Cli() {

        this(new ForkJoinAdapter());
    }

    public Phase5Cli(ForkJoinEngine engine) {

        this.engine =
            java.util.Objects.requireNonNull(engine);
    }

    public void execute(String[] args)
            throws Exception {

        if (!handles(args)) {

            throw new IllegalArgumentException(
                "Unknown Phase 5 command"
            );
        }

        switch (args[0]) {

            case "forkjoin" -> runAnalysis(args);

            case "forkjoin-benchmark" ->
                runBenchmark(args);

            case "forkjoin-confirm" ->
                runConfirmation(args);

            case "work-stealing" ->
                WorkStealingExperiment.main(
                    Arrays.copyOfRange(
                        args, 1, args.length
                    )
                );

            default -> throw new IllegalArgumentException(
                "Unknown command"
            );
        }
    }

    private void runAnalysis(String[] args)
            throws Exception {

        if (args.length < 4 || args.length > 5) {

            throw new IllegalArgumentException(
                "Usage: forkjoin <dataset> "
                + "<parallelism> <threshold> [report]"
            );
        }

        LogReader reader = new LogReader();

        List<LogEntry> logs =
                reader.readLogs(args[1]);

        int parallelism = positive(args[2]);

        int threshold = positive(args[3]);

        long start = System.nanoTime();

        ForkJoinEngine.Execution execution =
                engine.analyze(
                    logs,
                    parallelism,
                    threshold,
                    5
                );

        AnalysisResult result =
                execution.result();

        // Reader-rejected rows are accounted for once.

        for (int i = 0;
                i < reader.getInvalidRecords(); i++) {

            result.incrementInvalidLogs();
        }

        result.setExecutionTimeNanos(
            System.nanoTime() - start
        );

        result.setExecutionMode("Fork/Join");

        // Validate the complete security report.

        AnalysisResult reference =
            new SequentialAnalyzer(5).analyze(
                logs,
                reader.getInvalidRecords()
            );

        new ResultValidator().requireMatch(
            reference, result
        );

        ReportGenerator generator =
                new ReportGenerator();

        generator.printReport(result);

        System.out.println(
            "Steal count: "
            + execution.stealCount()
        );

        System.out.println(
            "Leaf tasks: "
            + execution.leafTasks()
        );

        System.out.println(
            "Security validation: PASS"
        );

        if (args.length == 5) {

            generator.saveReport(
                result,
                Path.of(args[4])
            );
        }
    }

    private void runBenchmark(String[] args)
            throws Exception {

        if (args.length < 8) {

            throw new IllegalArgumentException(
                "Usage: forkjoin-benchmark "
                + "<output> <warmups> <runs> "
                + "<parallelism-csv> <thresholds-csv> "
                + "<queue-capacity> <dataset>..."
            );
        }

        Path output = Path.of(args[1]);

        int warmups = Integer.parseInt(args[2]);

        int runs = positive(args[3]);

        int[] parallelism = numbers(args[4]);

        int[] thresholds = numbers(args[5]);

        int queueCapacity = positive(args[6]);

        FourModeBenchmark benchmark =
                new FourModeBenchmark(engine);

        List<FourModeBenchmark.Experiment> experiments =
                new ArrayList<>();

        for (int i = 7; i < args.length; i++) {

            List<LogEntry> logs =
                    cleanLogs(args[i]);

            for (int p : parallelism) {

                for (int threshold : thresholds) {

                    var settings =
                        new FourModeBenchmark.Settings(
                            p,
                            threshold,
                            queueCapacity,
                            5,
                            warmups,
                            runs
                        );

                    var result = benchmark.benchmark(
                        args[i],
                        logs,
                        settings
                    );

                    requireTelemetry(result);

                    experiments.add(result);

                    printResult(result);
                }
            }
        }

        new ForkJoinReportExporter().export(
            experiments,
            output
        );

        System.out.println(
            "Configurations completed: "
            + experiments.size()
        );
    }

    private void runConfirmation(String[] args)
            throws Exception {

        if (args.length != 8) {

            throw new IllegalArgumentException(
                "Usage: forkjoin-confirm "
                + "<output> <warmups> <runs> "
                + "<parallelism> <selected-threshold> "
                + "<queue-capacity> <dataset>"
            );
        }

        Path output = Path.of(args[1]);

        int warmups = Integer.parseInt(args[2]);

        int runs = positive(args[3]);

        int p = positive(args[4]);

        int selected = positive(args[5]);

        int capacity = positive(args[6]);

        List<LogEntry> logs = cleanLogs(args[7]);

        // Recheck the selected threshold against
        // two fixed baseline threshold candidates.

        int[] candidates = Arrays.stream(
                new int[]{selected, 1024, 8192}
            )
            .distinct()
            .toArray();

        FourModeBenchmark benchmark =
                new FourModeBenchmark(engine);

        List<FourModeBenchmark.Experiment> results =
                new ArrayList<>();

        for (int threshold : candidates) {

            var settings =
                new FourModeBenchmark.Settings(
                    p, threshold, capacity,
                    5, warmups, runs
                );

            var result = benchmark.benchmark(
                args[7], logs, settings
            );

            requireTelemetry(result);

            results.add(result);

            printResult(result);
        }

        new ForkJoinReportExporter().export(
            results, output
        );

        System.out.println(
            "Original selected threshold: "
            + selected
        );

        System.out.println(
            "Confirmation configurations: "
            + results.size()
        );
    }

    private void requireTelemetry(
            FourModeBenchmark.Experiment experiment) {

        for (var row : experiment.forMode(
                FourModeBenchmark.Mode.FORK_JOIN)) {

            if (row.steals() < 0
                    || row.leafTasks() < 1) {

                throw new IllegalStateException(
                    "Actual Fork/Join telemetry unavailable. "
                    + "Check analyzer instrumentation."
                );
            }
        }
    }

    private List<LogEntry> cleanLogs(String path)
            throws Exception {

        LogReader reader = new LogReader();

        List<LogEntry> logs = reader.readLogs(path);

        if (reader.getInvalidRecords() != 0
                || logs.isEmpty()) {

            throw new IllegalArgumentException(
                "Benchmark requires nonempty clean data"
            );
        }

        return logs;
    }

    private int positive(String text) {

        int value = Integer.parseInt(text);

        if (value < 1) {

            throw new IllegalArgumentException(
                "Expected positive integer"
            );
        }

        return value;
    }

    private int[] numbers(String text) {

        return Arrays.stream(text.split(",", -1))
            .map(String::trim)
            .mapToInt(this::positive)
            .distinct()
            .toArray();
    }

    private void printResult(
            FourModeBenchmark.Experiment result) {

        var mode =
            FourModeBenchmark.Mode.FORK_JOIN;

        System.out.printf(
            Locale.ROOT,

            "Records=%d | p=%d | threshold=%d "
            + "| ForkJoin=%.4f ms "
            + "| speedup=%.4f | validation=PASS%n",

            result.records(),
            result.settings().parallelism(),
            result.settings().threshold(),
            result.median(mode),
            result.speedup(mode)
        );
    }

    public static void printUsage() {

        System.out.println("""
            Phase 5 commands:

            forkjoin <dataset> <parallelism> <threshold> [report]

            forkjoin-benchmark <output> <warmups> <runs> <parallelism-csv> <thresholds-csv> <queue-capacity> <dataset>...

            forkjoin-confirm <output> <warmups> <runs> <parallelism> <selected-threshold> <queue-capacity> <dataset>

            work-stealing <output> <elements> <warmups> <runs>
            """);
    }
}