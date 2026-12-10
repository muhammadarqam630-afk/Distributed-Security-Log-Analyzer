package com.dsla.streaming;

import com.dsla.detection.AlertRisk;
import com.dsla.model.SecurityAlert;
import com.dsla.parser.AuthenticationLogDecoder.Attempt;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
    private LocalDateTime latest;

    LiveThreatAnalyzer(int threshold, Duration window, int capacity) {
        if (threshold < 1 || threshold > capacity) {
            throw new IllegalArgumentException("Threshold must be within window capacity");
        }
        this.threshold = threshold;
        failures = new SlidingIndex<>(window, capacity);
        recovery = new SlidingIndex<>(window, capacity);
        spray = new DistinctFailureDetector(window, capacity, threshold, Attempt::ip, Attempt::username,
                AlertRisk.Signal.PASSWORD_SPRAY, "Failed logins from one IP against multiple accounts");
        distributed = new DistinctFailureDetector(window, capacity, threshold, Attempt::username, Attempt::ip,
                AlertRisk.Signal.DISTRIBUTED_BRUTE_FORCE, "Failed logins against one account from multiple IPs");
    }

    Result accept(Attempt event) {
        if (latest != null && event.timestamp().isBefore(latest)) {
            return new Result(List.of(), true);
        }
        latest = event.timestamp();
        failures.advance(latest);
        recovery.advance(latest);
        var alerts = new ArrayList<SecurityAlert>();
        var source = new AccountSource(event.ip(), event.username());
        if ("FAILED".equals(event.status())) {
            recovery.add(latest, source, true);
            int previous = failures.count(source, true);
            failures.add(latest, source, true);
            int current = failures.count(source, true);
            if (previous < threshold && current >= threshold) {
                alerts.add(new SecurityAlert("BRUTE_FORCE_BURST", source.display(), current,
                        "HIGH", "Repeated failed logins within the configured live window"));
            }
        } else {
            int previous = recovery.count(source, true);
            recovery.clear(source);
            if (previous >= threshold) {
                alerts.add(AlertRisk.alert(AlertRisk.Signal.SUCCESS_AFTER_FAILURES, source.display(),
                        previous, previous, threshold, "Successful login after repeated failures from the same IP"));
            }
        }
        var sprayAlert = spray.accept(event);
        if (sprayAlert != null) {
            alerts.add(sprayAlert);
        }
        var distributedAlert = distributed.accept(event);
        if (distributedAlert != null) {
            alerts.add(distributedAlert);
        }
        return new Result(alerts, false);
    }

    long capacityEvictions() {
        return failures.capacityEvictions() + recovery.capacityEvictions()
                + spray.capacityEvictions() + distributed.capacityEvictions();
    }
}
