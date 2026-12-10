package com.dsla.desktop.backend;

import com.dsla.detection.DetectionWindows;
import com.dsla.streaming.MonitorConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveDesktopSessionTest {
    private static final String HEADER = "timestamp,ip,username,status\n";
    private static final String LOGIN = "2026-12-10 09:00:00,192.0.2.1,alice,SUCCESS\n";
    @TempDir Path directory;

    @Test void boundsDisplayedRowsWhileCountingAllEvents() throws Exception {
        Path input = Files.writeString(directory.resolve("burst.csv"), HEADER + LOGIN.repeat(750));
        var session = new LiveDesktopSession(MonitorConfiguration.defaults(input));
        try {
            await(() -> session.snapshot().statistics().successful() == 750
                    && session.snapshot().events().size() == LiveDesktopSession.DISPLAY_LIMIT);
            assertEquals(500, session.snapshot().events().size());
        } finally {
            stop(session);
        }
    }

    @Test void followNewRowsWaitsForAnActualAppend() throws Exception {
        Path input = Files.writeString(directory.resolve("append.csv"), HEADER + LOGIN);
        var defaults = MonitorConfiguration.defaults(input);
        var session = new LiveDesktopSession(new MonitorConfiguration(input, 5, defaults.window(), 2048, 32,
                Duration.ofMillis(20), DetectionWindows.uniform(defaults.window()),
                MonitorConfiguration.StartPosition.END));
        try {
            await(() -> session.snapshot().sourcePresent());
            assertEquals(0, session.snapshot().statistics().successful());
            Files.writeString(input, LOGIN, StandardOpenOption.APPEND);
            await(() -> session.snapshot().statistics().successful() == 1);
        } finally {
            stop(session);
        }
    }

    private static void stop(LiveDesktopSession session) throws Exception {
        session.requestStop();
        session.completion().toCompletableFuture().get(5, TimeUnit.SECONDS);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) Thread.sleep(20);
        assertTrue(condition.getAsBoolean(), "monitor observation timed out");
    }
}
