package com.dsla.model;

import java.util.OptionalInt;

public class SecurityAlert {

    private final String rule;
    private final String target;
    private final int failedAttempts;
    private final String severity;
    private final String description;
    private final Integer riskScore;

    public SecurityAlert(
            String rule,
            String target,
            int failedAttempts,
            String severity,
            String description) {
        this(rule, target, failedAttempts, severity, description, null);
    }

    public SecurityAlert(String rule, String target, int failedAttempts, String severity,
                         String description, Integer riskScore) {
        if (riskScore != null && (riskScore < 0 || riskScore > 100)) {
            throw new IllegalArgumentException("Risk score must be between 0 and 100");
        }

        this.rule = rule;
        this.target = target;
        this.failedAttempts = failedAttempts;
        this.severity = severity;
        this.description = description;
        this.riskScore = riskScore;
    }

    public String getRule() {
        return rule;
    }

    public String getTarget() {
        return target;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public String getSeverity() {
        return severity;
    }

    public String getDescription() {
        return description;
    }

    public OptionalInt getRiskScore() {
        return riskScore == null ? OptionalInt.empty() : OptionalInt.of(riskScore);
    }

    private String countLabel() {
        if ("PASSWORD_SPRAY".equals(rule)) {
            return "Distinct accounts";
        }
        if ("DISTRIBUTED_BRUTE_FORCE".equals(rule)) {
            return "Distinct IPs";
        }
        return "Failed attempts";
    }

    @Override
    public String toString() {
        return "[" + severity + "] "
                + rule
                + " | Target: " + target
                + " | " + countLabel() + ": " + failedAttempts
                + (riskScore == null ? "" : " | Risk score: " + riskScore)
                + " | " + description;
    }
}