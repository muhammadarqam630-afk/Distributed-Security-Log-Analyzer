package com.dsla.app;

import com.dsla.desktop.backend.ReportSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void mixedFixtureReportsEachAdvancedRuleAndOmitsExpiredRecovery() throws Exception {
        var fixture = Path.of(getClass().getResource("/phase-13/advanced-scenarios.csv").toURI());
        var bytes = new ByteArrayOutputStream();
        try (var output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            AdvancedDetectionCli.execute(new String[]{"advanced-detection", fixture.toString(),
                    "2", "60", "60", "60", "09:00", "17:00"}, output);
        }
        var report = ReportSnapshot.parse(bytes.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"));
        var rules = report.rules();
        assertEquals(12, report.total());
        for (var rule : Map.of("SUCCESS_AFTER_FAILURES", 1L, "PASSWORD_SPRAY", 1L,
                "DISTRIBUTED_BRUTE_FORCE", 1L, "UNUSUAL_LOGIN_TIME", 1L).entrySet()) {
            assertEquals(rule.getValue(), rules.get(rule.getKey()));
        }
        assertFalse(report.alerts().stream().anyMatch(alert ->
                "SUCCESS_AFTER_FAILURES".equals(alert.rule()) && alert.details().contains("expired")));
        assertTrue(report.report().contains("Distinct accounts: 2"));
        assertTrue(report.report().contains("Distinct IPs: 2"));
        var expectedScores = Map.of("SUCCESS_AFTER_FAILURES", 70, "PASSWORD_SPRAY", 60,
                "DISTRIBUTED_BRUTE_FORCE", 65, "UNUSUAL_LOGIN_TIME", 35);
        for (var alert : report.alerts()) {
            assertTrue(alert.target().isPresent());
            if (expectedScores.containsKey(alert.rule())) {
                assertEquals(expectedScores.get(alert.rule()).intValue(), alert.riskScore().orElseThrow());
            } else {
                assertTrue(alert.riskScore().isEmpty());
            }
        }
    }

    @Test
    void parallelCommandPreservesTheSequentialReportFindings() throws Exception {
        var fixture = Path.of(getClass().getResource("/phase-13/advanced-scenarios.csv").toURI());
        var sequential = new ByteArrayOutputStream();
        var parallel = new ByteArrayOutputStream();
        try (var first = new PrintStream(sequential, true, StandardCharsets.UTF_8);
             var second = new PrintStream(parallel, true, StandardCharsets.UTF_8)) {
            AdvancedDetectionCli.execute(new String[]{"advanced-detection", fixture.toString(),
                    "2", "60", "60", "60", "09:00", "17:00"}, first);
            AdvancedDetectionCli.execute(new String[]{"advanced-detection-parallel", fixture.toString(),
                    "2", "60", "60", "60", "4", "1", "09:00", "17:00"}, second);
        }
        var reference = ReportSnapshot.parse(sequential.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"));
        var candidate = ReportSnapshot.parse(parallel.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"));
        assertEquals(reference.total(), candidate.total());
        assertEquals(reference.alerts(), candidate.alerts());
        assertTrue(candidate.report().contains("Execution Mode: Parallel threat detection"));
    }

    @Test
    void helpPrintsUsageWithoutReadingAnInputFile() throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            AdvancedDetectionCli.execute(new String[]{"advanced-detection", "--help"}, output);
        }
        assertEquals(AdvancedDetectionCli.USAGE, bytes.toString(StandardCharsets.UTF_8).strip());
    }

    @Test
    void rejectsInvalidParallelControlsBeforeOpeningTheDataset() {
        assertThrows(IllegalArgumentException.class, () -> AdvancedDetectionCli.execute(
                new String[]{"advanced-detection-parallel", "unused.csv", "2", "60", "60", "60", "0", "128"},
                System.out));
        assertThrows(IllegalArgumentException.class, () -> AdvancedDetectionCli.execute(new String[0], System.out));
    }

    @Test
    void rejectsAnIncompleteLoginHoursPair() {
        assertThrows(IllegalArgumentException.class, () -> AdvancedDetectionCli.execute(
                new String[]{"advanced-detection", "unused.csv", "2", "60", "60", "60", "09:00"},
                System.out));
    }
}
