package com.dsla.streaming;

import com.dsla.model.SecurityAlert;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletionException;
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
        assertEquals(1, monitor.snapshot().alerts());
    }

    @Test
    void reportsReaderFailureToTheBackendCaller() {
        var monitor = LogMonitor.start(MonitorConfiguration.defaults(directory), alert -> {});
        assertThrows(CompletionException.class, monitor::close);
        assertTrue(monitor.completion().toCompletableFuture().isCompletedExceptionally());
    }
}
