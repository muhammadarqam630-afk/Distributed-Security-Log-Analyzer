package com.dsla.detection;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class DistinctFailureWindow {
    record Failure(LocalDateTime timestamp, String counterpart) {}

    private DistinctFailureWindow() {}

    /**
     * Counts the largest number of distinct counterparts in an inclusive window.
     * The caller supplies failures in timestamp order.
     */
    static int maximumDistinctFailures(List<Failure> failures, Duration window) {
        Map<String, Integer> occurrences = new HashMap<>();
        int left = 0;
        int maximum = 0;

        for (Failure current : failures) {
            while (Duration.between(failures.get(left).timestamp(), current.timestamp())
                    .compareTo(window) > 0) {
                String expired = failures.get(left++).counterpart();
                occurrences.computeIfPresent(expired, (key, count) -> count == 1 ? null : count - 1);
            }

            occurrences.merge(current.counterpart(), 1, Integer::sum);
            maximum = Math.max(maximum, occurrences.size());
        }

        return maximum;
    }
}
