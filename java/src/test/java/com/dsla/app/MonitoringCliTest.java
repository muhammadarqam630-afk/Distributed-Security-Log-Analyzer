package com.dsla.app;

import com.dsla.streaming.MonitorConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class MonitoringCliTest {
    @TempDir Path directory;

    @Test
    void rejectsDuplicateUnknownAndOutOfRangeOptions() {
        assertThrows(IllegalArgumentException.class, () -> MonitoringCli.parse(
                new String[]{"monitor", "auth.csv", "--queue", "2", "--queue", "4"}));
        assertThrows(IllegalArgumentException.class, () -> MonitoringCli.parse(
                new String[]{"monitor", "auth.csv", "--unknown", "1"}));
        assertThrows(IllegalArgumentException.class, () -> MonitoringCli.parse(
                new String[]{"monitor", "auth.csv", "--run-seconds", "0"}));
    }

    @Test
    void reportsAlertAndFinalSnapshotDuringTimedRun() throws Exception {
        Path path = directory.resolve("auth.csv");
        Files.writeString(path, """
                timestamp,ip,username,status
                2026-12-10 00:00:00,192.0.2.1,alice,FAILED
                2026-12-10 00:00:01,192.0.2.1,alice,FAILED
                """);
        var bytes = new ByteArrayOutputStream();
        try (var output = new PrintStream(bytes)) {
            MonitoringCli.execute(new String[]{"monitor", path.toString(),
                    "--threshold", "2", "--run-seconds", "1"}, output);
        }
        assertTrue(bytes.toString().contains("BRUTE_FORCE_BURST"));
        assertTrue(bytes.toString().contains("failed=2"));
    }

    @Test
    void supportsTailModeAndIndependentWindowOverrides() {
        var options = MonitoringCli.parse(new String[]{"monitor", "auth.csv",
                "--start", "end", "--window-seconds", "45", "--spray-seconds", "12"});
        assertEquals(MonitorConfiguration.StartPosition.END, options.config().startPosition());
        assertEquals(Duration.ofSeconds(45), options.config().correlationWindows().recovery());
        assertEquals(Duration.ofSeconds(12), options.config().correlationWindows().passwordSpray());
        assertThrows(IllegalArgumentException.class, () -> MonitoringCli.parse(
                new String[]{"monitor", "auth.csv", "--start", "middle"}));
    }

    @Test
    void parsesAndValidatesOptionalLoginHours() {
        var options = MonitoringCli.parse(new String[]{"monitor", "auth.csv",
                "--login-hours", "22:00-06:00"});
        assertTrue(options.config().loginHours().contains(LocalTime.MIDNIGHT));
        for (String malformed : new String[]{"25:00-06:00", "12:00", "06:00-06:00"}) {
            assertThrows(IllegalArgumentException.class, () -> MonitoringCli.parse(
                    new String[]{"monitor", "auth.csv", "--login-hours", malformed}));
        }
    }
}
