package com.dsla.app;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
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

    private AdvancedDetectionCli() {}

    static void execute(String[] args, PrintStream output) throws IOException {
        if (args.length == 2 && "--help".equals(args[1])) {
            output.println(USAGE);
            return;
        }
        if (args.length != 6 && args.length != 8) {
            throw new IllegalArgumentException("Usage: " + USAGE);
        }

        int threshold = Integer.parseInt(args[2]);
        var windows = new DetectionWindows(Duration.ofSeconds(Long.parseLong(args[3])),
                Duration.ofSeconds(Long.parseLong(args[4])), Duration.ofSeconds(Long.parseLong(args[5])));
        LoginHours hours = null;
        if (args.length == 8) {
            try {
                hours = new LoginHours(LocalTime.parse(args[6]), LocalTime.parse(args[7]));
            } catch (DateTimeParseException invalidTime) {
                throw new IllegalArgumentException("Login hours must be valid local times", invalidTime);
            }
        }

        var analyzer = SequentialAnalyzer.withAdvancedDetection(threshold, windows, hours);
        var reader = new LogReader();
        var logs = reader.readLogs(args[1]);
        var result = analyzer.analyze(logs, reader.getInvalidRecords());
        output.println(new ReportGenerator().generateReport(result));
    }
}
