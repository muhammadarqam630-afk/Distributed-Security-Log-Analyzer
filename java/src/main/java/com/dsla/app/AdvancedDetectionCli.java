package com.dsla.app;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.model.AnalysisResult;
import com.dsla.parallel.ParallelThreatAnalyzer;
import com.dsla.reader.LogReader;
import com.dsla.report.ReportGenerator;
import com.dsla.sequential.SequentialAnalyzer;

import java.io.IOException;
import java.io.PrintStream;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

final class AdvancedDetectionCli {
    static final String USAGE = "advanced-detection <csv> <threshold> <recovery-seconds> "
            + "<spray-seconds> <distributed-seconds> [<start-HH:mm> <end-HH:mm>]";

    static final String PARALLEL_USAGE = "advanced-detection-parallel <csv> <threshold> <recovery-seconds> "
            + "<spray-seconds> <distributed-seconds> <threads> <batch-size> [<start-HH:mm> <end-HH:mm>]";

    private AdvancedDetectionCli() {}

    static void execute(String[] args, PrintStream output) throws IOException, InterruptedException {
        boolean parallel = args.length > 0 && "advanced-detection-parallel".equals(args[0]);
        String usage = parallel ? PARALLEL_USAGE : USAGE;
        int hoursOffset = parallel ? 8 : 6;
        if (args.length == 2 && "--help".equals(args[1])) {
            output.println(usage);
            return;
        }
        if (args.length != hoursOffset && args.length != hoursOffset + 2) {
            throw new IllegalArgumentException("Usage: " + usage);
        }

        int threshold = Integer.parseInt(args[2]);
        var windows = new DetectionWindows(Duration.ofSeconds(Long.parseLong(args[3])),
                Duration.ofSeconds(Long.parseLong(args[4])), Duration.ofSeconds(Long.parseLong(args[5])));
        LoginHours hours = null;
        if (args.length == hoursOffset + 2) {
            try {
                hours = new LoginHours(LocalTime.parse(args[hoursOffset]), LocalTime.parse(args[hoursOffset + 1]));
            } catch (DateTimeParseException invalidTime) {
                throw new IllegalArgumentException("Login hours must be valid local times", invalidTime);
            }
        }

        var parallelAnalyzer = parallel ? new ParallelThreatAnalyzer(threshold, windows, hours,
                Integer.parseInt(args[6]), Integer.parseInt(args[7])) : null;
        var sequentialAnalyzer = parallel ? null
                : SequentialAnalyzer.withAdvancedDetection(threshold, windows, hours);
        var reader = new LogReader();
        var logs = reader.readLogs(args[1]);
        AnalysisResult result = parallel ? parallelAnalyzer.analyze(logs, reader.getInvalidRecords())
                : sequentialAnalyzer.analyze(logs, reader.getInvalidRecords());
        output.println(new ReportGenerator().generateReport(result));
    }
}
