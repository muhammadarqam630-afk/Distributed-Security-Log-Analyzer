package com.dsla.detection;

import java.time.Duration;
import java.util.Objects;

public record DetectionWindows(Duration recovery, Duration passwordSpray, Duration distributedBruteForce) {
    public DetectionWindows {
        requirePositive(recovery, "Recovery window");
        requirePositive(passwordSpray, "Password spray window");
        requirePositive(distributedBruteForce, "Distributed brute-force window");
    }

    public static DetectionWindows uniform(Duration window) {
        return new DetectionWindows(window, window, window);
    }

    private static void requirePositive(Duration duration, String label) {
        Objects.requireNonNull(duration, label);
        if (duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException(label + " must be positive");
        }
    }
}
