package com.dsla.detection;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

final class FailureRecoveryRule {
    record Attempt(LocalDateTime timestamp, boolean successful) {}

    private FailureRecoveryRule() {}

    /**
     * Returns the largest run of failures followed by a success in the window.
     * Attempts must be in timestamp order. Input order breaks timestamp ties.
     */
    static int maximumFailuresBeforeSuccess(List<Attempt> attempts, Duration window) {
        Deque<LocalDateTime> failures = new ArrayDeque<>();
        int maximum = 0;

        for (Attempt attempt : attempts) {
            if (!attempt.successful()) {
                failures.addLast(attempt.timestamp());
                continue;
            }

            while (!failures.isEmpty()
                    && Duration.between(failures.getFirst(), attempt.timestamp()).compareTo(window) > 0) {
                failures.removeFirst();
            }

            maximum = Math.max(maximum, failures.size());
            failures.clear();
        }

        return maximum;
    }
}
