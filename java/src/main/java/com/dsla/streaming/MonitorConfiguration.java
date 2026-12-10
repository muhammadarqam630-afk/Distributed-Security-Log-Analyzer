package com.dsla.streaming;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

public record MonitorConfiguration(Path path, int threshold, Duration window,
                                   int retainedEvents, int queueCapacity, Duration pollInterval,
                                   DetectionWindows correlationWindows, StartPosition startPosition,
                                   LoginHours loginHours) {
    public enum StartPosition { BEGINNING, END }

    public MonitorConfiguration(Path path, int threshold, Duration window,
                                int retainedEvents, int queueCapacity, Duration pollInterval,
                                DetectionWindows correlationWindows, StartPosition startPosition) {
        this(path, threshold, window, retainedEvents, queueCapacity, pollInterval, correlationWindows,
                startPosition, null);
    }

    public MonitorConfiguration(Path path, int threshold, Duration window,
                                int retainedEvents, int queueCapacity, Duration pollInterval,
                                DetectionWindows correlationWindows) {
        this(path, threshold, window, retainedEvents, queueCapacity, pollInterval,
                correlationWindows, StartPosition.BEGINNING);
    }
    public MonitorConfiguration(Path path, int threshold, Duration window,
                                int retainedEvents, int queueCapacity, Duration pollInterval) {
        this(path, threshold, window, retainedEvents, queueCapacity, pollInterval,
                DetectionWindows.uniform(window));
    }

    public MonitorConfiguration {
        Objects.requireNonNull(path, "Log path");
        Objects.requireNonNull(window, "Window");
        Objects.requireNonNull(pollInterval, "Poll interval");
        Objects.requireNonNull(correlationWindows, "Correlation windows");
        Objects.requireNonNull(startPosition, "Start position");
        if (threshold < 1 || retainedEvents < threshold || retainedEvents > 1_000_000
                || queueCapacity < 1 || queueCapacity > 65_536
                || window.isNegative() || window.isZero()
                || pollInterval.compareTo(Duration.ofMillis(1)) < 0
                || pollInterval.compareTo(Duration.ofSeconds(10)) > 0) {
            throw new IllegalArgumentException("Invalid monitor window, threshold, queue, or poll interval");
        }
    }

    public static MonitorConfiguration defaults(Path path) {
        return new MonitorConfiguration(path, 5, Duration.ofSeconds(60), 100_000,
                1024, Duration.ofMillis(100));
    }
}
