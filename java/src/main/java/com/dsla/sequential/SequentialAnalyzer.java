package com.dsla.sequential;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.detection.ThreatDetector;

import java.util.List;
import java.util.Locale;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public class SequentialAnalyzer {

    private final int failureThreshold;
    private final Duration recoveryWindow;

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

    public SequentialAnalyzer(int failureThreshold, Duration recoveryWindow) {

        if (failureThreshold < 1) {

            throw new IllegalArgumentException(
                "Threshold must be positive"
            );
        }

        if (recoveryWindow != null && (recoveryWindow.isZero() || recoveryWindow.isNegative())) {
            throw new IllegalArgumentException("Recovery window must be positive");
        }

        this.failureThreshold = failureThreshold;
        this.recoveryWindow = recoveryWindow;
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

        ThreatDetector detector =
                new ThreatDetector(failureThreshold, recoveryWindow);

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