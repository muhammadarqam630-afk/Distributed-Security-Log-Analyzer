package com.dsla.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class AnalysisResult {

    private int totalLogs;
    private int successfulLogins;
    private int failedLogins;
    private int invalidLogs;

    private long executionTimeNanos;

    private String executionMode = "Sequential";

    private final Map<String, Integer> failuresByIp =
            new TreeMap<>();

    private final Map<String, Integer> failuresByUsername =
            new TreeMap<>();

    private final Map<String, Integer> suspiciousIps =
            new TreeMap<>();

    private final Map<String, Integer> suspiciousUsernames =
            new TreeMap<>();

    private final List<SecurityAlert> alerts =
            new ArrayList<>();

    // Constructor for Mahnoor's ThreatDetector
    public AnalysisResult() {
    }

    // Original constructor for Arqam's SequentialAnalyzer
    public AnalysisResult(
            int totalLogs,
            int successfulLogins,
            int failedLogins,
            Map<String, Integer> failuresByIp,
            Map<String, Integer> failuresByUsername,
            Map<String, Integer> suspiciousIps,
            Map<String, Integer> suspiciousUsernames) {

        this.totalLogs = totalLogs;
        this.successfulLogins = successfulLogins;
        this.failedLogins = failedLogins;

        this.invalidLogs =
                totalLogs - successfulLogins - failedLogins;

        this.failuresByIp.putAll(failuresByIp);

        this.failuresByUsername.putAll(failuresByUsername);

        this.suspiciousIps.putAll(suspiciousIps);

        this.suspiciousUsernames.putAll(suspiciousUsernames);
    }

    public void incrementSuccessfulLogins() {

        successfulLogins++;
        totalLogs++;
    }

    public void incrementFailedLogins() {

        failedLogins++;
        totalLogs++;
    }

    public void incrementInvalidLogs() {

        invalidLogs++;
        totalLogs++;
    }

    public void recordFailure(String ip, String username) {

        incrementFailedLogins();

        failuresByIp.merge(ip, 1, Integer::sum);

        failuresByUsername.merge(
                username, 1, Integer::sum
        );
    }

    public void addAlert(SecurityAlert alert) {

        alerts.add(alert);

        if ("SUSPICIOUS_IP".equals(alert.getRule())) {

            suspiciousIps.put(
                    alert.getTarget(),
                    alert.getFailedAttempts()
            );

        } else if ("TARGETED_ACCOUNT".equals(alert.getRule())) {

            suspiciousUsernames.put(
                    alert.getTarget(),
                    alert.getFailedAttempts()
            );
        }
    }

    public int getTotalLogs() {

        return totalLogs;
    }

    public int getValidLogs() {

        return successfulLogins + failedLogins;
    }

    public int getSuccessfulLogins() {

        return successfulLogins;
    }

    public int getFailedLogins() {

        return failedLogins;
    }

    public int getInvalidLogs() {

        return invalidLogs;
    }

    public Map<String, Integer> getFailuresByIp() {

        return Collections.unmodifiableMap(failuresByIp);
    }

    public Map<String, Integer> getFailuresByUsername() {

        return Collections.unmodifiableMap(
                failuresByUsername
        );
    }

    public Map<String, Integer> getSuspiciousIps() {

        return Collections.unmodifiableMap(suspiciousIps);
    }

    public Map<String, Integer> getSuspiciousUsernames() {

        return Collections.unmodifiableMap(
                suspiciousUsernames
        );
    }

    public List<SecurityAlert> getAlerts() {

        return Collections.unmodifiableList(alerts);
    }

    public int getTotalAlerts() {

        return alerts.size();
    }

    public long getExecutionTimeNanos() {

        return executionTimeNanos;
    }

    public double getExecutionTimeMillis() {

        return executionTimeNanos / 1_000_000.0;
    }

    public void setExecutionTimeNanos(long time) {

        this.executionTimeNanos = time;
    }

    public String getExecutionMode() {

        return executionMode;
    }

    public void setExecutionMode(String mode) {

        this.executionMode = mode;
    }
}