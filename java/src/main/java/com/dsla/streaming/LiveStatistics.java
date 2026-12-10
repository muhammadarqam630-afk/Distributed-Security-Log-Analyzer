package com.dsla.streaming;

import com.dsla.parser.AuthenticationLogDecoder.Attempt;

import java.time.Duration;
import java.time.LocalDateTime;

final class LiveStatistics {
    private final SlidingIndex<Boolean, Boolean> window;
    private long successful, failed, invalid, late, alerts;
    private LocalDateTime latest;

    LiveStatistics(Duration size, int capacity) {
        window = new SlidingIndex<>(size, capacity);
    }

    void recordInvalid() {
        invalid++;
    }

    void accept(Attempt attempt, LiveThreatAnalyzer.Result result) {
        if (result.late()) {
            late++;
            return;
        }
        latest = attempt.timestamp();
        boolean success = "SUCCESS".equals(attempt.status());
        if (success) {
            successful++;
        } else {
            failed++;
        }
        window.advance(latest);
        window.add(latest, success, true);
        alerts += result.alerts().size();
    }

    MonitorSnapshot snapshot(long detectorEvictions) {
        return new MonitorSnapshot(successful, failed, invalid, late, alerts,
                window.count(true, true), window.count(false, true),
                window.capacityEvictions() + detectorEvictions, latest);
    }
}
