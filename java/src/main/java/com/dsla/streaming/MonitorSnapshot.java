package com.dsla.streaming;

import java.time.LocalDateTime;

/** Immutable counters suitable for polling from a UI thread. */
public record MonitorSnapshot(long successful, long failed, long invalid, long late,
                              long alerts, int windowSuccessful, int windowFailed,
                              long capacityEvictions, LocalDateTime eventTime) {
}
