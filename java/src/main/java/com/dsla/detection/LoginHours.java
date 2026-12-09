package com.dsla.detection;

import java.time.LocalTime;
import java.util.Objects;

/** Expected login hours in the same local time used by the input log. */
public record LoginHours(LocalTime startInclusive, LocalTime endExclusive) {
    public LoginHours {
        Objects.requireNonNull(startInclusive, "Start time");
        Objects.requireNonNull(endExclusive, "End time");
        if (startInclusive.equals(endExclusive)) {
            throw new IllegalArgumentException("Login hours must have different start and end times");
        }
    }

    public boolean contains(LocalTime time) {
        Objects.requireNonNull(time, "Login time");
        boolean atOrAfterStart = !time.isBefore(startInclusive);
        boolean beforeEnd = time.isBefore(endExclusive);
        if (startInclusive.isBefore(endExclusive)) {
            return atOrAfterStart && beforeEnd;
        }
        return atOrAfterStart || beforeEnd;
    }
}
