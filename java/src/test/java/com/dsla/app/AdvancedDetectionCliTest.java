package com.dsla.app;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdvancedDetectionCliTest {
    @TempDir
    Path work;

    @Test
    void readsCsvAndReportsScoredFindings() throws Exception {
        var input = work.resolve("auth.csv");
        Files.writeString(input, """
                timestamp,ip,username,status
                2026-01-01 02:00:00,192.0.2.1,alice,FAILED
                2026-01-01 02:00:01,192.0.2.1,alice,FAILED
                2026-01-01 02:00:02,192.0.2.1,alice,SUCCESS
                """);
        var bytes = new ByteArrayOutputStream();
        try (var output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            AdvancedDetectionCli.execute(new String[]{"advanced-detection", input.toString(),
                    "2", "60", "60", "60", "09:00", "17:00"}, output);
        }
        var report = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(report.contains("Total Logs: 3"));
        assertTrue(report.contains("[HIGH] SUCCESS_AFTER_FAILURES"));
        assertTrue(report.contains("Risk score: 70"));
        assertTrue(report.contains("[MEDIUM] UNUSUAL_LOGIN_TIME"));
    }

    @Test
    void rejectsAnIncompleteLoginHoursPair() {
        assertThrows(IllegalArgumentException.class, () -> AdvancedDetectionCli.execute(
                new String[]{"advanced-detection", "unused.csv", "2", "60", "60", "60", "09:00"},
                System.out));
    }
}
