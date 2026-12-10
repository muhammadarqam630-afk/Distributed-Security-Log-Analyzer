package com.dsla.streaming;

import com.dsla.model.SecurityAlert;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class LogMonitorTest {
    @TempDir Path directory;

    @Test
    void emitsLiveAlertAndDrainsBufferedRecordsAtShutdown() throws Exception {
        Path path = directory.resolve("auth.log");
        Files.writeString(path, """
                timestamp,ip,username,status
                invalid
                2026-12-10 00:00:00,192.0.2.1,alice,FAILED
                2026-12-10 00:00:01,192.0.2.1,alice,FAILED
                2026-12-10 00:00:02,192.0.2.1,alice,SUCCESS
                """);
        var alerts = new LinkedBlockingQueue<SecurityAlert>();
        var config = new MonitorConfiguration(path, 2, Duration.ofMinutes(1), 10, 1,
                Duration.ofMillis(2));
        var monitor = LogMonitor.start(config, alerts::add);
        try (monitor) {
            assertNotNull(alerts.poll(5, TimeUnit.SECONDS));
            assertEquals(2, monitor.snapshot().failed());
        }
        assertEquals(1, monitor.snapshot().successful());
        assertEquals(1, monitor.snapshot().invalid());
        assertEquals(2, monitor.snapshot().alerts());
    }

    @Test
    void reportsReaderFailureToTheBackendCaller() {
        var monitor = LogMonitor.start(MonitorConfiguration.defaults(directory), alert -> {});
        assertThrows(java.util.concurrent.ExecutionException.class,
                () -> monitor.completion().toCompletableFuture().get(5, TimeUnit.SECONDS));
        assertThrows(CompletionException.class, monitor::close);
        assertTrue(monitor.completion().toCompletableFuture().isCompletedExceptionally());
    }

    @Test
    void deliversOrderedAlertEnvelopesWithTheirSourceTimes() throws Exception {
        Path path = directory.resolve("auth.log");
        Files.writeString(path, """
                2026-12-10 00:00:00,192.0.2.1,alice,FAILED
                2026-12-10 00:00:01,192.0.2.1,alice,FAILED
                2026-12-10 00:00:02,192.0.2.1,alice,SUCCESS
                """);
        var output = new LinkedBlockingQueue<MonitorAlert>();
        var config = new MonitorConfiguration(path, 2, Duration.ofMinutes(1), 10, 3,
                Duration.ofMillis(2));
        try (var monitor = LogMonitor.startWithEvents(config, output::add)) {
            var first = output.poll(5, TimeUnit.SECONDS);
            var second = output.poll(5, TimeUnit.SECONDS);
            assertNotNull(first);
            assertNotNull(second);
            assertEquals(1, first.sequence());
            assertEquals(2, second.sequence());
            assertEquals(LocalDateTime.of(2026, 12, 10, 0, 0, 2), second.eventTime());
            assertEquals("SUCCESS_AFTER_FAILURES", second.alert().getRule());
        }
    }

    @Test
    void reportsQueuePressureWithoutDroppingInput() throws Exception {
        Path path = directory.resolve("auth.log");
        Files.writeString(path, "2026-12-10 00:00:00,192.0.2.1,alice,FAILED\n".repeat(100));
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var config = new MonitorConfiguration(path, 1, Duration.ofMinutes(1), 100, 1,
                Duration.ofMillis(2));
        try (var monitor = LogMonitor.start(config, alert -> {
            entered.countDown();
            try {
                release.await();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        })) {
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                monitor.requestStop();
            } finally {
                release.countDown();
            }
            monitor.completion().toCompletableFuture().get(5, TimeUnit.SECONDS);
            assertEquals(100, monitor.snapshot().failed());
            assertTrue(monitor.backpressureEvents() > 0);
        }
    }

    @Test
    void reportsListenerFailureAndStopsAWriterBlockedByTheQueue() throws Exception {
        Path path = directory.resolve("auth.log");
        Files.writeString(path, "2026-12-10 00:00:00,192.0.2.1,alice,FAILED\n".repeat(100));
        var cause = new IllegalStateException("listener failed");
        var config = new MonitorConfiguration(path, 1, Duration.ofMinutes(1), 100, 1,
                Duration.ofMillis(2));
        var monitor = LogMonitor.start(config, alert -> { throw cause; });
        var completion = monitor.completion().toCompletableFuture();
        var error = assertThrows(java.util.concurrent.ExecutionException.class,
                () -> completion.get(5, TimeUnit.SECONDS));
        assertSame(cause, error.getCause());
        assertSame(cause, assertThrows(CompletionException.class, monitor::close).getCause());
    }
}
