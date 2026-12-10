package com.dsla.detection;

import com.dsla.model.AnalysisResult;
import com.dsla.model.SecurityAlert;

import java.time.LocalDateTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class ThreatDetector {

    private final int failureThreshold;

public ThreatDetector() {
    this(5);
}

public ThreatDetector(int failureThreshold) {

    if (failureThreshold < 1) {
        throw new IllegalArgumentException(
            "Threshold must be positive"
        );
    }

    this.failureThreshold = failureThreshold;
}

    public static final int WINDOW_SECONDS = 60;

    private final Map<String, List<LocalDateTime>> loginHistory =
            new TreeMap<>();

    private final AnalysisResult result =
            new AnalysisResult();

    private boolean finished = false;

    public void processLog(
            LocalDateTime timestamp,
            String ip,
            String username,
            String status) {

        ensureActive();

        if (timestamp == null
                || ip == null
                || ip.trim().isEmpty()
                || username == null
                || username.trim().isEmpty()
                || status == null) {

            result.incrementInvalidLogs();
            return;
        }

        if ("SUCCESS".equals(status)) {

            result.incrementSuccessfulLogins();

        } else if ("FAILED".equals(status)) {

            result.recordFailure(ip, username);

            String key = ip + " | " + username;

            loginHistory
                .computeIfAbsent(
                    key,
                    k -> new ArrayList<>()
                )
                .add(timestamp);

        } else {

            result.incrementInvalidLogs();
        }
    }

    public void recordInvalidLog() {

        ensureActive();

        result.incrementInvalidLogs();
    }

    private void ensureActive() {

        if (finished) {
            throw new IllegalStateException(
                "Analysis has already finished."
            );
        }
    }

    public static void addCountAlerts(AnalysisResult result, int threshold) {
        addCountAlerts(result, result.getFailuresByIp(), threshold,
                "SUSPICIOUS_IP", "Repeated failed logins from one IP");
        addCountAlerts(result, result.getFailuresByUsername(), threshold,
                "TARGETED_ACCOUNT", "Repeated failed logins against an account");
    }

    private static void addCountAlerts(AnalysisResult result, Map<String, Integer> counts,
            int threshold, String rule, String description) {
        counts.forEach((target, count) -> {
            if (count >= threshold) {
                result.addAlert(new SecurityAlert(rule, target, count, "HIGH", description));
            }
        });
    }

    public static void addBurstAlert(AnalysisResult result, int threshold, String target, int maximum) {
        if (maximum >= threshold) {
            result.addAlert(new SecurityAlert("BRUTE_FORCE_BURST", target, maximum, "HIGH",
                    threshold + " or more failures within 60 seconds"));
        }
    }

    private void detectBruteForceBursts() {

        for (Map.Entry<String, List<LocalDateTime>> entry
                : loginHistory.entrySet()) {

            List<LocalDateTime> timestamps =
                    entry.getValue();

            Collections.sort(timestamps);

            int left = 0;
            int maximumFailures = 0;

            for (int right = 0;
                    right < timestamps.size();
                    right++) {

                while (Duration.between(
                        timestamps.get(left),
                        timestamps.get(right)
                    ).compareTo(
                        Duration.ofSeconds(WINDOW_SECONDS)
                    ) > 0) {

                    left++;
                }

                int currentFailures = right - left + 1;

                maximumFailures = Math.max(
                    maximumFailures,
                    currentFailures
                );
            }

            addBurstAlert(result, failureThreshold, entry.getKey(), maximumFailures);
        }
    }

    public AnalysisResult finish() {

        if (!finished) {

            addCountAlerts(result, failureThreshold);

            detectBruteForceBursts();

            finished = true;
        }

        return result;
    }
}