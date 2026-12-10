package com.dsla.streaming;

import com.dsla.detection.AlertRisk;
import com.dsla.model.SecurityAlert;
import com.dsla.parser.AuthenticationLogDecoder.Attempt;

import java.time.Duration;
import java.util.function.Function;

final class DistinctFailureDetector {
    private final SlidingIndex<String, String> failures;
    private final int threshold;
    private final Function<Attempt, String> group;
    private final Function<Attempt, String> target;
    private final AlertRisk.Signal signal;
    private final String description;

    DistinctFailureDetector(Duration window, int capacity, int threshold,
                            Function<Attempt, String> group, Function<Attempt, String> target,
                            AlertRisk.Signal signal, String description) {
        failures = new SlidingIndex<>(window, capacity);
        this.threshold = Math.max(2, threshold);
        this.group = group;
        this.target = target;
        this.signal = signal;
        this.description = description;
    }

    SecurityAlert accept(Attempt event) {
        failures.advance(event.timestamp());
        if (!"FAILED".equals(event.status())) {
            return null;
        }
        String key = group.apply(event);
        int previous = failures.distinct(key);
        failures.add(event.timestamp(), key, target.apply(event));
        int current = failures.distinct(key);
        if (previous < threshold && current >= threshold) {
            return AlertRisk.alert(signal, key, current, current, threshold, description);
        }
        return null;
    }

    long capacityEvictions() {
        return failures.capacityEvictions();
    }
}
