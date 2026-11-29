
package com.dsla.model;

import java.util.Map;
import java.util.TreeMap;
import java.util.Collections;

public class AnalysisResult {

    private final int totalLogs;
    private final int successfulLogins;
    private final int failedLogins;

    private final Map<String, Integer> failuresByIp;
    private final Map<String, Integer> failuresByUsername;

    private final Map<String, Integer> suspiciousIps;
    private final Map<String, Integer> suspiciousUsernames;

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

        this.failuresByIp = Collections.unmodifiableMap(
                new TreeMap<>(failuresByIp));

        this.failuresByUsername = Collections.unmodifiableMap(
                new TreeMap<>(failuresByUsername));

        this.suspiciousIps = Collections.unmodifiableMap(
                new TreeMap<>(suspiciousIps));

        this.suspiciousUsernames = Collections.unmodifiableMap(
                new TreeMap<>(suspiciousUsernames));
    }

    public int getTotalLogs() {
        return totalLogs;
    }

    public int getSuccessfulLogins() {
        return successfulLogins;
    }

    public int getFailedLogins() {
        return failedLogins;
    }

    public Map<String, Integer> getFailuresByIp() {
        return failuresByIp;
    }

    public Map<String, Integer> getFailuresByUsername() {
        return failuresByUsername;
    }

    public Map<String, Integer> getSuspiciousIps() {
        return suspiciousIps;
    }

    public Map<String, Integer> getSuspiciousUsernames() {
        return suspiciousUsernames;
    }
}
