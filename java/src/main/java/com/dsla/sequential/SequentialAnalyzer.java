
package com.dsla.sequential;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

public class SequentialAnalyzer {

    private final int failureThreshold;

    public SequentialAnalyzer() {
        this(5);
    }

    public SequentialAnalyzer(int failureThreshold) {

        if (failureThreshold < 1) {
            throw new IllegalArgumentException(
                    "Threshold must be positive"
            );
        }

        this.failureThreshold = failureThreshold;
    }

    public AnalysisResult analyze(List<LogEntry> logs) {

        int successfulLogins = 0;
        int failedLogins = 0;

        Map<String, Integer> failuresByIp =
                new HashMap<>();

        Map<String, Integer> failuresByUsername =
                new HashMap<>();

        for (LogEntry log : logs) {

            if (log.isSuccessfulLogin()) {

                successfulLogins++;

            } else if (log.isFailedLogin()) {

                failedLogins++;

                String ip = log.getIpAddress();
                String username = log.getUsername();

                failuresByIp.put(
                        ip,
                        failuresByIp.getOrDefault(ip, 0) + 1
                );

                failuresByUsername.put(
                        username,
                        failuresByUsername.getOrDefault(
                                username, 0) + 1
                );
            }
        }

        Map<String, Integer> suspiciousIps =
                new HashMap<>();

        Map<String, Integer> suspiciousUsernames =
                new HashMap<>();

        for (Map.Entry<String, Integer> entry
                : failuresByIp.entrySet()) {

            if (entry.getValue() >= failureThreshold) {

                suspiciousIps.put(
                        entry.getKey(),
                        entry.getValue()
                );
            }
        }

        for (Map.Entry<String, Integer> entry
                : failuresByUsername.entrySet()) {

            if (entry.getValue() >= failureThreshold) {

                suspiciousUsernames.put(
                        entry.getKey(),
                        entry.getValue()
                );
            }
        }

        return new AnalysisResult(
                logs.size(),
                successfulLogins,
                failedLogins,
                failuresByIp,
                failuresByUsername,
                suspiciousIps,
                suspiciousUsernames
        );
    }
}
