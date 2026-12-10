package com.dsla.detection;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Map;

/** Completes validated worker counts with alerts that depend on global event history. */
public final class GlobalThreatAnalysis {
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter
            .ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

    private GlobalThreatAnalysis() {}

    public static LocalDateTime parseTimestamp(LogEntry log) {
        return LocalDateTime.parse(log.getTimestamp(), TIMESTAMP);
    }

    public static boolean hasValidFields(LogEntry log) {
        if (log == null || log.getTimestamp() == null || log.getStatus() == null
                || log.getIpAddress() == null || log.getIpAddress().trim().isEmpty()
                || log.getUsername() == null || log.getUsername().trim().isEmpty()) {
            return false;
        }
        try {
            parseTimestamp(log);
            return true;
        } catch (DateTimeParseException invalidTimestamp) {
            return false;
        }
    }

    public static AnalysisResult finish(List<LogEntry> logs, int readerInvalid, int successful, int failed,
            Map<String, Integer> byIp, Map<String, Integer> byUsername, int threshold) throws InterruptedException {
        ThreatDetector detector = new ThreatDetector(threshold);
        for (LogEntry log : logs) {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Global threat analysis interrupted");
            }
            if (log == null || log.getTimestamp() == null || !log.isFailedLogin()) {
                continue;
            }
            try {
                detector.processLog(parseTimestamp(log), log.getIpAddress(), log.getUsername(), "FAILED");
            } catch (DateTimeParseException invalidTimestamp) {
                // The workers already counted the malformed record.
            }
        }
        AnalysisResult detected = detector.finish();
        if (detected.getFailedLogins() != failed || !detected.getFailuresByIp().equals(byIp)
                || !detected.getFailuresByUsername().equals(byUsername)) {
            throw new IllegalStateException("Worker counts differ from global failed-event history");
        }
        AnalysisResult result = new AnalysisResult(Math.addExact(logs.size(), readerInvalid),
                successful, failed, byIp, byUsername, Map.of(), Map.of());
        detected.getAlerts().forEach(result::addAlert);
        return result;
    }
}
