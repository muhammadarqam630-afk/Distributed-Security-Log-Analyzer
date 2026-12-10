package com.dsla.streaming;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class StreamingBackpressureStressTest {
    @TempDir Path directory;

    @Test
    void retainsEveryRecordDuringBurstAppendsThroughATinyQueue() throws Exception {
        var path = Files.createFile(directory.resolve("auth.csv"));
        var config = new MonitorConfiguration(path, 2, Duration.ofSeconds(60), 2000, 2,
                Duration.ofMillis(1));
        var lastAlert = new CountDownLatch(1);
        try (var monitor = LogMonitor.startWithEvents(config, alert -> {
            if (alert.alert().getRule().equals("SUCCESS_AFTER_FAILURES")) {
                lastAlert.countDown();
            }
        })) {
            for (int i = 0; i < 20; i++) {
                Files.writeString(path, "2026-12-10 00:00:00,192.0.2.1,alice,FAILED\n".repeat(100),
                        StandardOpenOption.APPEND);
            }
            Files.writeString(path, "2026-12-10 00:00:01,192.0.2.1,alice,SUCCESS\n", StandardOpenOption.APPEND);
            assertTrue(lastAlert.await(8, TimeUnit.SECONDS));
            assertEquals(2000, monitor.snapshot().failed());
            assertEquals(1, monitor.snapshot().successful());
            assertEquals(0, monitor.snapshot().invalid());
            assertEquals(2, monitor.snapshot().alerts());
        }
    }
}
