package com.dsla.sequential;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.detection.ThreatDetector;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public class SequentialAnalyzer {

    private final int failureThreshold;
    private final DetectionWindows windows;
    private final LoginHours loginHours;

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter
                .ofPattern("uuuu-MM-dd HH:mm:ss")
                .withResolverStyle(ResolverStyle.STRICT);

    public SequentialAnalyzer() {

        this(5);
    }

    public SequentialAnalyzer(int failureThreshold) {
        this(failureThreshold, null);
    }

    public SequentialAnalyzer(int failureThreshold, Duration window) {
        this(failureThreshold, window == null ? null : DetectionWindows.uniform(window), null);
    }

    public static SequentialAnalyzer withAdvancedDetection(int failureThreshold, DetectionWindows windows,
                                                           LoginHours loginHours) {
        return new SequentialAnalyzer(failureThreshold, Objects.requireNonNull(windows, "Detection windows"),
                loginHours);
    }

    private SequentialAnalyzer(int failureThreshold, DetectionWindows windows, LoginHours loginHours) {

        if (failureThreshold < 1) {

            throw new IllegalArgumentException(
                "Threshold must be positive"
            );
        }

        this.failureThreshold = failureThreshold;
        this.windows = windows;
        this.loginHours = loginHours;
    }

    private ThreatDetector newDetector() {
        if (windows == null) {
            return new ThreatDetector(failureThreshold);
        }
        if (loginHours == null) {
            return ThreatDetector.withWindows(failureThreshold, windows);
        }
        return ThreatDetector.withLoginHours(failureThreshold, windows, loginHours);
    }

    public AnalysisResult analyze(List<LogEntry> logs) {

        return analyze(logs, 0);
    }

    public AnalysisResult analyze(
            List<LogEntry> logs,
            int invalidRecords) {

        if (invalidRecords < 0) {
            throw new IllegalArgumentException(
                "Invalid record count cannot be negative"
            );
        }

        long startTime = System.nanoTime();

        ThreatDetector detector = newDetector();

        for (int i = 0; i < invalidRecords; i++) {

            detector.recordInvalidLog();
        }

        for (LogEntry log : logs) {

            try {

                if (log == null
                        || log.getTimestamp() == null
                        || log.getStatus() == null) {

                    detector.recordInvalidLog();

                    continue;
                }

                LocalDateTime timestamp =
                        LocalDateTime.parse(
                            log.getTimestamp(),
                            FORMATTER
                        );

                detector.processLog(
                    timestamp,
                    log.getIpAddress(),
                    log.getUsername(),
                    log.getStatus().toUpperCase(Locale.ROOT)
                );

            } catch (DateTimeParseException e) {

                detector.recordInvalidLog();
            }
        }

        AnalysisResult result = detector.finish();

        long endTime = System.nanoTime();

        result.setExecutionTimeNanos(
            endTime - startTime
        );

        result.setExecutionMode("Sequential");

        return result;
    }
}