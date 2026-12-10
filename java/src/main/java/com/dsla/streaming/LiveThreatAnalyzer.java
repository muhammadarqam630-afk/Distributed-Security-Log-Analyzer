package com.dsla.streaming;

import com.dsla.detection.AlertRisk;
import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.model.SecurityAlert;
import com.dsla.parser.AuthenticationLogDecoder.Attempt;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

/** Incrementally analyzes ordered events and emits alerts on threshold crossings. */
final class LiveThreatAnalyzer {
    private record AccountSource(String ip, String username) {
        String display() {
            return ip + " | " + username;
        }
    }

    record Result(List<SecurityAlert> alerts, boolean late) {
        Result {
            alerts = List.copyOf(alerts);
        }
    }

    private final int threshold;
    private final SlidingIndex<AccountSource, Boolean> failures;
    private final SlidingIndex<AccountSource, Boolean> recovery;
    private final DistinctFailureDetector spray;
    private final DistinctFailureDetector distributed;
    private final LoginHours loginHours;
    private LocalDateTime latest;

    LiveThreatAnalyzer(int threshold, Duration window, int capacity) {
        this(threshold, window, capacity, DetectionWindows.uniform(window));
    }

    LiveThreatAnalyzer(int threshold, Duration window, int capacity, DetectionWindows windows) {
        this(threshold, window, capacity, windows, null);
    }

    LiveThreatAnalyzer(int threshold, Duration window, int capacity, DetectionWindows windows,
                       LoginHours loginHours) {
        if (threshold < 1 || threshold > capacity) {
            throw new IllegalArgumentException("Threshold must be within window capacity");
        }
        this.threshold = threshold;
        this.loginHours = loginHours;
        failures = new SlidingIndex<>(window, capacity);
        recovery = new SlidingIndex<>(windows.recovery(), capacity);
        spray = new DistinctFailureDetector(windows.passwordSpray(), capacity, threshold, Attempt::ip, Attempt::username,
                AlertRisk.Signal.PASSWORD_SPRAY, "Failed logins from one IP against multiple accounts");
        distributed = new DistinctFailureDetector(windows.distributedBruteForce(), capacity, threshold, Attempt::username, Attempt::ip,
                AlertRisk.Signal.DISTRIBUTED_BRUTE_FORCE, "Failed logins against one account from multiple IPs");
    }

    Result accept(Attempt event) {
        return acceptBatch(List.of(event), Runnable::run).get(0);
    }

    List<Result> acceptBatch(List<Attempt> events, Executor executor) {
        var ordered = new ArrayList<Attempt>(events.size());
        boolean[] late = new boolean[events.size()];
        for (int i = 0; i < events.size(); i++) {
            Attempt event = events.get(i);
            late[i] = latest != null && event.timestamp().isBefore(latest);
            if (!late[i]) {
                latest = event.timestamp();
                ordered.add(event);
            }
        }
        if (ordered.isEmpty()) {
            return java.util.Collections.nCopies(events.size(), new Result(List.of(), true));
        }
        var account = evaluate(ordered, this::checkAccount, executor);
        var source = evaluate(ordered, spray::accept, executor);
        var target = evaluate(ordered, distributed::accept, executor);
        CompletableFuture.allOf(account, source, target).join();
        var results = new ArrayList<Result>(events.size());
        int accepted = 0;
        for (boolean rejected : late) {
            if (rejected) {
                results.add(new Result(List.of(), true));
                continue;
            }
            var alerts = new ArrayList<SecurityAlert>(3);
            addAlert(alerts, account.join().get(accepted));
            addAlert(alerts, source.join().get(accepted));
            addAlert(alerts, target.join().get(accepted));
            addAlert(alerts, checkLoginTime(ordered.get(accepted)));
            results.add(new Result(alerts, false));
            accepted++;
        }
        return results;
    }

    private static CompletableFuture<List<SecurityAlert>> evaluate(List<Attempt> events,
            Function<Attempt, SecurityAlert> rule, Executor executor) {
        return CompletableFuture.supplyAsync(() -> events.stream().map(rule).toList(), executor);
    }

    private static void addAlert(List<SecurityAlert> alerts, SecurityAlert alert) {
        if (alert != null) {
            alerts.add(alert);
        }
    }

    private SecurityAlert checkAccount(Attempt event) {
        var timestamp = event.timestamp();
        failures.advance(timestamp);
        recovery.advance(timestamp);
        var source = new AccountSource(event.ip(), event.username());
        if ("FAILED".equals(event.status())) {
            recovery.add(timestamp, source, true);
            int previous = failures.count(source, true);
            failures.add(timestamp, source, true);
            int current = failures.count(source, true);
            if (previous < threshold && current >= threshold) {
                return new SecurityAlert("BRUTE_FORCE_BURST", source.display(), current,
                        "HIGH", "Repeated failed logins within the configured live window");
            }
        } else {
            int previous = recovery.count(source, true);
            recovery.clear(source);
            if (previous >= threshold) {
                return AlertRisk.alert(AlertRisk.Signal.SUCCESS_AFTER_FAILURES, source.display(),
                        previous, previous, threshold, "Successful login after repeated failures from the same IP");
            }
        }
        return null;
    }

    private SecurityAlert checkLoginTime(Attempt event) {
        if (loginHours == null || !"SUCCESS".equals(event.status())
                || loginHours.contains(event.timestamp().toLocalTime())) {
            return null;
        }
        return AlertRisk.alert(AlertRisk.Signal.UNUSUAL_LOGIN_TIME, event.username(), 0, 1, 1,
                "Successful login outside configured login hours");
    }

    long capacityEvictions() {
        return failures.capacityEvictions() + recovery.capacityEvictions()
                + spray.capacityEvictions() + distributed.capacityEvictions();
    }
}
