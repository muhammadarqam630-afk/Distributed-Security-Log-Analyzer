package com.dsla.detection;

import com.dsla.model.AnalysisResult;
import com.dsla.model.SecurityAlert;

import java.time.LocalDateTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.IntStream;
import java.util.function.Consumer;

public class ThreatDetector {

    private final int failureThreshold;
    private final DetectionWindows windows;
    private final LoginHours loginHours;
    private final Map<String, Integer> unusualLogins = new TreeMap<>();
    private final Map<String, List<DistinctFailureWindow.Failure>> sprayFailures = new TreeMap<>();
    private final Map<String, List<DistinctFailureWindow.Failure>> distributedFailures = new TreeMap<>();
    private final Map<AccountSource, List<FailureRecoveryRule.Attempt>> recoveryAttempts =
            new LinkedHashMap<>();

    private record AccountSource(String ip, String username) {}

    public ThreatDetector() {
        this(5);
    }

    public ThreatDetector(int failureThreshold) {
        this(failureThreshold, (DetectionWindows) null);
    }

    /** Enables correlation with the same positive window for each rule. */
    public ThreatDetector(int failureThreshold, Duration window) {
        this(failureThreshold, window == null ? null : DetectionWindows.uniform(window));
    }

    public static ThreatDetector withWindows(int failureThreshold, DetectionWindows windows) {
        return new ThreatDetector(failureThreshold, Objects.requireNonNull(windows, "Detection windows"));
    }

    public static ThreatDetector withLoginHours(int failureThreshold, DetectionWindows windows, LoginHours hours) {
        return new ThreatDetector(failureThreshold, Objects.requireNonNull(windows, "Detection windows"),
                Objects.requireNonNull(hours, "Login hours"));
    }

    private ThreatDetector(int failureThreshold, DetectionWindows windows) {
        this(failureThreshold, windows, null);
    }

    private ThreatDetector(int failureThreshold, DetectionWindows windows, LoginHours loginHours) {
        if (failureThreshold < 1) {
            throw new IllegalArgumentException("Threshold must be positive");
        }
        this.failureThreshold = failureThreshold;
        this.windows = windows;
        this.loginHours = loginHours;
    }

    public static final int WINDOW_SECONDS = 60;
    private static final Duration BRUTE_FORCE_WINDOW = Duration.ofSeconds(WINDOW_SECONDS);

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
            if (loginHours != null && !loginHours.contains(timestamp.toLocalTime())) {
                unusualLogins.merge(username, 1, Integer::sum);
            }
            trackRecoveryAttempt(timestamp, ip, username, true);

        } else if ("FAILED".equals(status)) {

            result.recordFailure(ip, username);
            trackRecoveryAttempt(timestamp, ip, username, false);
            if (windows != null) {
                sprayFailures.computeIfAbsent(ip, key -> new ArrayList<>())
                        .add(new DistinctFailureWindow.Failure(timestamp, username));
                distributedFailures.computeIfAbsent(username, key -> new ArrayList<>())
                        .add(new DistinctFailureWindow.Failure(timestamp, ip));
            }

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

    private void trackRecoveryAttempt(LocalDateTime timestamp, String ip,
                                      String username, boolean successful) {
        if (windows != null) {
            recoveryAttempts.computeIfAbsent(new AccountSource(ip, username), key -> new ArrayList<>())
                    .add(new FailureRecoveryRule.Attempt(timestamp, successful));
        }
    }

    private void detectFailureRecovery(Consumer<SecurityAlert> alerts) {
        for (var entry : recoveryAttempts.entrySet()) {
            var attempts = entry.getValue();
            attempts.sort(Comparator.comparing(FailureRecoveryRule.Attempt::timestamp));
            int failures = FailureRecoveryRule.maximumFailuresBeforeSuccess(attempts, windows.recovery());
            if (failures >= failureThreshold) {
                AccountSource source = entry.getKey();
                addScoredAlert(alerts, AlertRisk.Signal.SUCCESS_AFTER_FAILURES, source.ip() + " | " + source.username(),
                        failures, failures, failureThreshold,
                        "Successful login after repeated failures from the same IP");
            }
        }
    }

    private void detectPasswordSpray(Consumer<SecurityAlert> alerts) {
        int threshold = Math.max(2, failureThreshold);
        for (var entry : sprayFailures.entrySet()) {
            var failures = entry.getValue();
            failures.sort(Comparator.comparing(DistinctFailureWindow.Failure::timestamp));
            int targets = DistinctFailureWindow.maximumDistinctFailures(failures, windows.passwordSpray());
            if (targets >= threshold) {
                addScoredAlert(alerts, AlertRisk.Signal.PASSWORD_SPRAY, entry.getKey(), targets, targets, threshold,
                        "Failed logins from one IP against multiple accounts");
            }
        }
    }

    private void detectDistributedBruteForce(Consumer<SecurityAlert> alerts) {
        int threshold = Math.max(2, failureThreshold);
        for (var entry : distributedFailures.entrySet()) {
            var failures = entry.getValue();
            failures.sort(Comparator.comparing(DistinctFailureWindow.Failure::timestamp));
            int sources = DistinctFailureWindow.maximumDistinctFailures(failures, windows.distributedBruteForce());
            if (sources >= threshold) {
                addScoredAlert(alerts, AlertRisk.Signal.DISTRIBUTED_BRUTE_FORCE, entry.getKey(), sources, sources, threshold,
                        "Failed logins against one account from multiple IPs");
            }
        }
    }

    private void detectUnusualLoginTimes(Consumer<SecurityAlert> alerts) {
        unusualLogins.forEach((account, count) ->
                addScoredAlert(alerts, AlertRisk.Signal.UNUSUAL_LOGIN_TIME, account, 0, count, 1,
                        count + " successful login(s) outside configured login hours"));
    }

    private void addScoredAlert(Consumer<SecurityAlert> alerts, AlertRisk.Signal signal, String target, int failures,
                                int observations, int threshold, String description) {
        alerts.accept(AlertRisk.alert(signal, target, failures, observations, threshold, description));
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
        addCountAlerts(result.getFailuresByIp(), threshold, "SUSPICIOUS_IP",
                "Repeated failed logins from one IP", result::addAlert);
        addCountAlerts(result.getFailuresByUsername(), threshold, "TARGETED_ACCOUNT",
                "Repeated failed logins against an account", result::addAlert);
    }

    private void detectSuspiciousIPs(Consumer<SecurityAlert> alerts) {
        addCountAlerts(result.getFailuresByIp(), failureThreshold, "SUSPICIOUS_IP",
                "Repeated failed logins from one IP", alerts);
    }

    private void detectTargetedAccounts(Consumer<SecurityAlert> alerts) {
        addCountAlerts(result.getFailuresByUsername(), failureThreshold, "TARGETED_ACCOUNT",
                "Repeated failed logins against an account", alerts);
    }

    private static void addCountAlerts(Map<String, Integer> counts, int threshold, String rule,
            String description, Consumer<SecurityAlert> alerts) {
        counts.forEach((target, count) -> {
            if (count >= threshold) alerts.accept(new SecurityAlert(rule, target, count, "HIGH", description));
        });
    }

    public static void addBurstAlert(AnalysisResult result, int threshold, String target, int maximum) {
        addBurstAlert(result::addAlert, threshold, target, maximum);
    }

    private static void addBurstAlert(Consumer<SecurityAlert> alerts, int threshold, String target, int maximum) {
        if (maximum >= threshold) alerts.accept(new SecurityAlert("BRUTE_FORCE_BURST", target, maximum, "HIGH",
                threshold + " or more failures within 60 seconds"));
    }

    private void detectBruteForceBursts(Consumer<SecurityAlert> alerts) {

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
                        BRUTE_FORCE_WINDOW
                    ) > 0) {

                    left++;
                }

                int currentFailures = right - left + 1;

                maximumFailures = Math.max(
                    maximumFailures,
                    currentFailures
                );
            }

            addBurstAlert(alerts, failureThreshold, entry.getKey(), maximumFailures);
        }
    }

    @FunctionalInterface
    private interface Rule {
        void evaluate(Consumer<SecurityAlert> alerts);
    }

    private record RuleWork(Rule rule, int estimate) {}

    private List<RuleWork> rules() {
        int failures = result.getFailedLogins();
        int advancedFailures = windows == null ? 0 : failures;
        return List.of(
                new RuleWork(this::detectSuspiciousIPs, result.getFailuresByIp().size()),
                new RuleWork(this::detectTargetedAccounts, result.getFailuresByUsername().size()),
                new RuleWork(this::detectBruteForceBursts, failures),
                new RuleWork(this::detectFailureRecovery, windows == null ? 0 : result.getValidLogs()),
                new RuleWork(this::detectPasswordSpray, advancedFailures),
                new RuleWork(this::detectDistributedBruteForce, advancedFailures),
                new RuleWork(this::detectUnusualLoginTimes, unusualLogins.size()));
    }

    public AnalysisResult finish() {
        if (!finished) {
            rules().forEach(work -> work.rule().evaluate(result::addAlert));
            complete();
        }
        return result;
    }

    /**
     * Evaluates independent rules with the supplied executor and merges their findings in rule order.
     * Invoke outside the executor and only after all input has been processed.
     */
    public AnalysisResult finishInParallel(Executor executor) {
        Objects.requireNonNull(executor, "Rule executor");
        if (finished) {
            return result;
        }

        var rules = rules();
        var pending = new ArrayList<CompletableFuture<List<SecurityAlert>>>(
                Collections.nCopies(rules.size(), null));
        var schedule = IntStream.range(0, rules.size()).boxed()
                .sorted(Comparator.comparingInt((Integer index) -> rules.get(index).estimate()).reversed())
                .toList();
        try {
            for (int index : schedule) {
                Rule rule = rules.get(index).rule();
                pending.set(index, CompletableFuture.supplyAsync(() -> {
                    var alerts = new ArrayList<SecurityAlert>();
                    rule.evaluate(alerts::add);
                    return alerts;
                }, executor));
            }
        } finally {
            // Wait for accepted tasks even if an executor rejects a later rule.
            CompletableFuture.allOf(pending.stream().filter(Objects::nonNull)
                    .toArray(CompletableFuture[]::new)).join();
        }

        pending.forEach(findings -> findings.join().forEach(result::addAlert));
        complete();
        return result;
    }

    private void complete() {
        loginHistory.clear();
        recoveryAttempts.clear();
        sprayFailures.clear();
        distributedFailures.clear();
        unusualLogins.clear();
        finished = true;
    }
}
