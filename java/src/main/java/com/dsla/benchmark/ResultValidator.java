package com.dsla.benchmark;

import com.dsla.model.AnalysisResult;
import com.dsla.model.SecurityAlert;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ResultValidator {

    public List<String> compare(
            AnalysisResult sequential,
            AnalysisResult parallel) {

        Objects.requireNonNull(sequential);
        Objects.requireNonNull(parallel);

        List<String> differences =
                new ArrayList<>();

        check(
            differences,
            "Total logs",
            sequential.getTotalLogs(),
            parallel.getTotalLogs()
        );

        check(
            differences,
            "Valid logs",
            sequential.getValidLogs(),
            parallel.getValidLogs()
        );

        check(
            differences,
            "Successful logins",
            sequential.getSuccessfulLogins(),
            parallel.getSuccessfulLogins()
        );

        check(
            differences,
            "Failed logins",
            sequential.getFailedLogins(),
            parallel.getFailedLogins()
        );

        check(
            differences,
            "Invalid logs",
            sequential.getInvalidLogs(),
            parallel.getInvalidLogs()
        );

        check(
            differences,
            "Failures by IP",
            sequential.getFailuresByIp(),
            parallel.getFailuresByIp()
        );

        check(
            differences,
            "Failures by username",
            sequential.getFailuresByUsername(),
            parallel.getFailuresByUsername()
        );

        check(
            differences,
            "Suspicious IPs",
            sequential.getSuspiciousIps(),
            parallel.getSuspiciousIps()
        );

        check(
            differences,
            "Suspicious usernames",
            sequential.getSuspiciousUsernames(),
            parallel.getSuspiciousUsernames()
        );

        check(
            differences,
            "Total security alerts",
            sequential.getTotalAlerts(),
            parallel.getTotalAlerts()
        );

        check(
            differences,
            "Security alert contents",
            alertCounts(sequential.getAlerts()),
            alertCounts(parallel.getAlerts())
        );

        return List.copyOf(differences);
    }

    private void check(
            List<String> differences,
            String field,
            Object expected,
            Object actual) {

        if (!Objects.equals(expected, actual)) {

            differences.add(
                field + " mismatch"
                + " [sequential=" + expected
                + ", parallel=" + actual + "]"
            );
        }
    }

    private Map<AlertKey, Integer> alertCounts(
            List<SecurityAlert> alerts) {

        Map<AlertKey, Integer> counts =
                new HashMap<>();

        for (SecurityAlert alert : alerts) {

            AlertKey key = new AlertKey(
                alert.getRule(),
                alert.getTarget(),
                alert.getFailedAttempts(),
                alert.getSeverity(),
                alert.getDescription(),
                alert.getRiskScore().orElse(-1)
            );

            counts.merge(key, 1, Integer::sum);
        }

        return counts;
    }

    public boolean matches(
            AnalysisResult sequential,
            AnalysisResult parallel) {

        return compare(
            sequential,
            parallel
        ).isEmpty();
    }

    public void requireMatch(
            AnalysisResult sequential,
            AnalysisResult parallel) {

        List<String> differences =
                compare(sequential, parallel);

        if (!differences.isEmpty()) {

            throw new IllegalStateException(
                "Sequential and parallel results differ: "
                + String.join("; ", differences)
            );
        }
    }

    private record AlertKey(
            String rule,
            String target,
            int failedAttempts,
            String severity,
            String description,
            int riskScore) {
    }
}