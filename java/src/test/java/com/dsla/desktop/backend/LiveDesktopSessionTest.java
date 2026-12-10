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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveDesktopSessionTest {
    @Test void nonFileSourceCompletesWithAnErrorWithoutLeavingSessionThreads() throws Exception {
        var session = new LiveDesktopSession(MonitorConfiguration.defaults(directory));
        assertThrows(java.util.concurrent.ExecutionException.class,
                () -> session.completion().toCompletableFuture().get(5, TimeUnit.SECONDS));
        session.requestStop();
        assertEquals(0, session.snapshot().queueSize());
    }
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

    @Test void longSessionBoundsBothAlertsAndEvents() throws Exception {
        var source = new StringBuilder(HEADER);
        var start = java.time.LocalDateTime.parse("2026-12-10T09:00:00");
        var format = java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");
        for (int index = 0; index < 520; index++) {
            var time = start.plusMinutes(index);
            source.append(time.format(format)).append(",192.0.2.1,user").append(index).append(",FAILED\n");
            source.append(time.plusSeconds(1).format(format)).append(",192.0.2.1,user").append(index).append(",FAILED\n");
        }
        Path input = Files.writeString(directory.resolve("alert-stream.csv"), source);
        var window = Duration.ofSeconds(30);
        var config = new MonitorConfiguration(input, 2, window, 2048, 32, Duration.ofMillis(20));
        var session = new LiveDesktopSession(config);
        try {
            await(() -> session.snapshot().statistics().failed() == 1040 && session.snapshot().alerts().size() == 500);
            var view = session.snapshot();
            assertEquals(520, view.statistics().alerts());
            assertEquals(500, view.events().size());
        } finally {
            stop(session);
        }
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) Thread.sleep(20);
        assertTrue(condition.getAsBoolean(), "monitor observation timed out");
    }
}
