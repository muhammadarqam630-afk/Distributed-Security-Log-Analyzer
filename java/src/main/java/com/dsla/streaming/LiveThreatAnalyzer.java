package com.dsla.streaming;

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
    private LocalDateTime latest;

    LiveThreatAnalyzer(int threshold, Duration window, int capacity) {
        if (threshold < 1 || threshold > capacity) {
            throw new IllegalArgumentException("Threshold must be within window capacity");
        }
        this.threshold = threshold;
        failures = new SlidingIndex<>(window, capacity);
    }

    Result accept(Attempt event) {
        if (latest != null && event.timestamp().isBefore(latest)) {
            return new Result(List.of(), true);
        }
        latest = event.timestamp();
        failures.advance(latest);
        var alerts = new ArrayList<SecurityAlert>();
        if ("FAILED".equals(event.status())) {
            var source = new AccountSource(event.ip(), event.username());
            int previous = failures.count(source, true);
            failures.add(latest, source, true);
            int current = failures.count(source, true);
            if (previous < threshold && current >= threshold) {
                alerts.add(new SecurityAlert("BRUTE_FORCE_BURST", source.display(), current,
                        "HIGH", "Repeated failed logins within the configured live window"));
            }
        }
        return new Result(alerts, false);
    }

    long capacityEvictions() {
        return failures.capacityEvictions();
    }
}
