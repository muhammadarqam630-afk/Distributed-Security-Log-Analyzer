package com.dsla.app;
import com.dsla.benchmark.BenchmarkCli;
import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.metrics.ExecutionTimer;
import com.dsla.report.ReportGenerator;
import com.dsla.benchmark.phase4.Phase4Cli;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import com.dsla.benchmark.phase6.Phase6Cli;
import java.nio.file.Path;
import com.dsla.benchmark.phase5.Phase5Cli;
public class Main {

    public static void main(String[] args) {
        if (args.length > 0 && "monitor".equals(args[0])) {
            try {
                MonitoringCli.execute(args, System.out);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                System.err.println("Log monitoring interrupted.");
                System.exit(1);
            } catch (java.util.concurrent.ExecutionException | IllegalArgumentException failure) {
                System.err.println("Log monitoring failed: " + failure.getMessage());
                System.exit(1);
            }
            return;
        }
        if (args.length > 0 && ("advanced-detection".equals(args[0])
                || "advanced-detection-parallel".equals(args[0]))) {
            try {
                AdvancedDetectionCli.execute(args, System.out);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                System.err.println("Advanced detection interrupted.");
                System.exit(1);
            } catch (IOException | IllegalArgumentException failure) {
                System.err.println("Advanced detection failed: " + failure.getMessage());
                System.exit(1);
            }
            return;
        }
        if (args.length == 1 && "--help".equals(args[0])) {
            System.out.println(MonitoringCli.USAGE);
            System.out.println(AdvancedDetectionCli.USAGE);
            System.out.println(AdvancedDetectionCli.PARALLEL_USAGE);
        }

        // DSLA MPI dispatch
        if (args.length > 0 && "mpi".equals(args[0])) {
            try {
                String python = System.getenv("DSLA_PYTHON");

                if (python == null || python.isBlank()) {
                    python = "python";
                }

                java.nio.file.Path launcher =
                    java.nio.file.Path.of("scripts", "phase7", "launch.py")
                        .toAbsolutePath();

                if (!java.nio.file.Files.isRegularFile(launcher)) {
                    throw new java.io.IOException(
                        "MPI launcher not found. Run from repository root."
                    );
                }

                java.util.List<String> command =
                    new java.util.ArrayList<>();

                command.add(python);
                command.add(launcher.toString());

                command.addAll(java.util.Arrays.asList(
                    java.util.Arrays.copyOfRange(args, 1, args.length)
                ));

                Process process = new ProcessBuilder(command)
                    .inheritIO()
                    .start();

                try {
                    int exitCode = process.waitFor();

                    if (exitCode != 0) {
                        System.exit(exitCode);
                    }
                } catch (InterruptedException e) {
                    process.descendants().forEach(
                        ProcessHandle::destroyForcibly
                    );
                    process.destroyForcibly();
                    throw e;
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("MPI execution interrupted.");
                System.exit(1);

            } catch (Exception e) {
                System.err.println(
                    "MPI execution failed: " + e.getMessage()
                );
                System.exit(1);
            }

            return;
        }

        // DSLA CUDA dispatch (Arqam)
        if (args.length > 0 && "cuda".equals(args[0])) {
            com.dsla.cuda.CudaCli.main(java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
        if (Phase6Cli.handles(args)) {

    try {

        new Phase6Cli().execute(args);

    } catch (InterruptedException e) {

        Thread.currentThread().interrupt();

        System.err.println(
            "Phase 6 execution interrupted."
        );

        System.exit(1);

    } catch (Exception e) {

        System.err.println(
            "Phase 6 command failed: "
            + e.getMessage()
        );

        System.exit(1);
    }

    return;
}
        if (args.length == 1 && "--help".equals(args[0])) {
            Phase6Cli.printUsage();
        }
        if (Phase5Cli.handles(args)) {

    try {

        new Phase5Cli().execute(args);

    } catch (InterruptedException e) {

        Thread.currentThread().interrupt();

        System.err.println(
            "Phase 5 execution interrupted."
        );

        System.exit(1);

    } catch (Exception e) {

        System.err.println(
            "Phase 5 command failed: "
            + e.getMessage()
        );

        System.exit(1);
    }

    return;
}
        if (Phase4Cli.handles(args)) {

    try {

        new Phase4Cli().execute(args);

    } catch (InterruptedException e) {

        Thread.currentThread().interrupt();

        System.err.println(
            "Phase 4 execution interrupted."
        );

        System.exit(1);

    } catch (Exception e) {

        System.err.println(
            "Phase 4 command failed: "
            + e.getMessage()
        );

        System.exit(1);
    }

    return;
}
if (args.length == 1
        && "--help".equals(args[0])) {

    Phase5Cli.printUsage();
}
if (args.length == 1 && "--help".equals(args[0])) {

    Phase4Cli.printUsage();
}
        if (BenchmarkCli.handles(args)) {

            try {

                new BenchmarkCli().execute(args);

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                System.err.println(
                    "Parallel execution interrupted."
                );

                System.exit(1);

            } catch (IOException
                    | IllegalArgumentException
                    | IllegalStateException e) {

                System.err.println(
                    "Command failed: "
                    + e.getMessage()
                );

                System.exit(1);
            }

            return;
        }
        String filePath = args.length > 0
                ? args[0]
                : "datasets/sample/auth_sample.csv";

        try {

            LogReader reader = new LogReader();

            SequentialAnalyzer analyzer =
                    new SequentialAnalyzer();

            ReportGenerator generator =
                    new ReportGenerator();

            ExecutionTimer readingTimer =
                    new ExecutionTimer();

            System.out.println(
                "Dataset: " + filePath
            );

            System.out.println(
                "Reading security logs..."
            );

            readingTimer.start();

            List<LogEntry> logs =
                    reader.readLogs(filePath);

            readingTimer.stop();

            System.out.println(
                "Analyzing logs sequentially..."
            );

            AnalysisResult result = analyzer.analyze(
                logs,
                reader.getInvalidRecords()
            );

            generator.printReport(result);

            System.out.println(
                "\n--- Failed Logins by IP ---"
            );

            printMap(result.getFailuresByIp());

            System.out.println(
                "\n--- Failed Logins by Username ---"
            );

            printMap(result.getFailuresByUsername());

            System.out.println(
                "\n========== PERFORMANCE =========="
            );

            System.out.printf(
                Locale.ROOT,
                "File reading time: %.4f ms%n",
                readingTimer.getElapsedMilliseconds()
            );

            System.out.printf(
                Locale.ROOT,
                "Analysis time: %.4f ms%n",
                result.getExecutionTimeMillis()
            );

            System.out.printf(
                Locale.ROOT,
                "Reading + analysis time: %.4f ms%n",
                readingTimer.getElapsedMilliseconds()
                    + result.getExecutionTimeMillis()
            );

            if (args.length > 1) {

                Path output = Path.of(args[1]);

                generator.saveReport(result, output);

                System.out.println(
                    "Report saved to: " + output
                );
            }

            System.out.println(
                "\nAnalysis completed successfully."
            );

        } catch (IOException e) {

            System.err.println(
                "File operation failed: "
                + e.getMessage()
            );

            System.exit(1);
        }
    }

    private static void printMap(
            Map<String, Integer> map) {

        if (map.isEmpty()) {

            System.out.println("None");

            return;
        }

        for (Map.Entry<String, Integer> entry
                : map.entrySet()) {

            System.out.println(
                entry.getKey()
                + " -> "
                + entry.getValue()
                + " failed attempts"
            );
        }
    }
}
