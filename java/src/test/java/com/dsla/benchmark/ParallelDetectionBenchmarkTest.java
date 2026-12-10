package com.dsla.benchmark;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParallelDetectionBenchmarkTest {
    @Test
    void reportsOnlyMeasuredTrialsAndOneStableSecurityFingerprint() throws Exception {
        var source = Path.of(getClass().getResource("/phase-13/advanced-scenarios.csv").toURI());
        var bytes = new ByteArrayOutputStream();
        try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            ParallelDetectionBenchmark.execute(new String[]{source.toString(), "2", "4", "1", "1", "3"}, out);
        }
        var rows = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertEquals(4, rows.size());
        assertTrue(rows.get(0).endsWith("security_sha256"));
        String digest = rows.get(1).split(",")[10];
        for (int i = 1; i < rows.size(); i++) {
            var columns = rows.get(i).split(",");
            assertEquals(Integer.toString(i), columns[0]);
            assertEquals("12", columns[1]);
            assertEquals(digest, columns[10]);
            assertEquals(Math.min(4, Runtime.getRuntime().availableProcessors()), Integer.parseInt(columns[9]));
            assertTrue(Long.parseLong(columns[7]) > 0);
            assertTrue(Long.parseLong(columns[8]) > 0);
        }
    }

    @Test
    void rejectsZeroMeasuredRunsBeforeOpeningInput() {
        assertThrows(IllegalArgumentException.class, () -> ParallelDetectionBenchmark.execute(
                new String[]{"unused.csv", "2", "4", "1", "0", "0"}, System.out));
    }
}
