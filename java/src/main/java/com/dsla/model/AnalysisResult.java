package com.dsla.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AnalysisResult {

    private int totalLogs;
    private int successfulLogins;
    private int failedLogins;
    private int invalidLogs;

    private long executionTimeNanos;

    private String executionMode = "Sequential";

    private final List<SecurityAlert> alerts =
            new ArrayList<>();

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

    public void addAlert(SecurityAlert alert) {
        alerts.add(alert);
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