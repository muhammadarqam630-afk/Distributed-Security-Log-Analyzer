package com.dsla.model;

public class SecurityAlert {

    private final String rule;
    private final String target;
    private final int failedAttempts;
    private final String severity;
    private final String description;

    public SecurityAlert(
            String rule,
            String target,
            int failedAttempts,
            String severity,
            String description) {

        this.rule = rule;
        this.target = target;
        this.failedAttempts = failedAttempts;
        this.severity = severity;
        this.description = description;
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

    @Override
    public String toString() {
        return "[" + severity + "] "
                + rule
                + " | Target: " + target
                + " | Failed attempts: " + failedAttempts
                + " | " + description;
    }
}