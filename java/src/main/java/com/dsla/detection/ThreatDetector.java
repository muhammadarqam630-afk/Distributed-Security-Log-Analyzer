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

    private static final int WINDOW_SECONDS = 60;

    private final Map<String, Integer> ipFailures =
            new TreeMap<>();

    private final Map<String, Integer> usernameFailures =
            new TreeMap<>();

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

            ipFailures.put(
                ip,
                ipFailures.getOrDefault(ip, 0) + 1
            );

            usernameFailures.put(
                username,
                usernameFailures.getOrDefault(username, 0) + 1
            );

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

    private void detectSuspiciousIPs() {

        for (Map.Entry<String, Integer> entry
                : ipFailures.entrySet()) {

            if (entry.getValue() >= failureThreshold) {

                result.addAlert(
                    new SecurityAlert(
                        "SUSPICIOUS_IP",
                        entry.getKey(),
                        entry.getValue(),
                        "HIGH",
                        "Repeated failed logins from one IP"
                    )
                );
            }
        }
    }

    private void detectTargetedAccounts() {

        for (Map.Entry<String, Integer> entry
                : usernameFailures.entrySet()) {

            if (entry.getValue() >= failureThreshold) {

                result.addAlert(
                    new SecurityAlert(
                        "TARGETED_ACCOUNT",
                        entry.getKey(),
                        entry.getValue(),
                        "HIGH",
                        "Repeated failed logins against an account"
                    )
                );
            }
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

            if (maximumFailures >= failureThreshold) {

                result.addAlert(
                    new SecurityAlert(
                        "BRUTE_FORCE_BURST",
                        entry.getKey(),
                        maximumFailures,
                        "HIGH",
                        "failureThreshold + \" or more failures within 60 seconds\""
                    )
                );
            }
        }
    }

    public AnalysisResult finish() {

        if (!finished) {

            detectSuspiciousIPs();

            detectTargetedAccounts();

            detectBruteForceBursts();

            finished = true;
        }

        return result;
    }
}