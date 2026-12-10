package com.dsla.benchmark.profile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class ProfileMainTest {
    @TempDir Path directory;

    @Test
    void exportsOnlyMeasuredTrialsAfterReferenceValidation() throws Exception {
        Path input = directory.resolve("auth.csv");
        Path output = directory.resolve("report");
        Files.writeString(input, "timestamp,ip,username,status\n"
                + "2026-12-10 00:00:00,192.0.2.1,alice,FAILED\n");
        String[] args = {input.toString(), output.toString(), "FORK_JOIN", "2", "1", "3", "2", "5", "test"};
        ProfileMain.main(args);
        assertEquals(3, Files.readAllLines(output.resolve("jvm-trials.csv")).size());
        assertTrue(Files.isRegularFile(output.resolve("PASS.txt")));
        assertThrows(IllegalArgumentException.class, () -> ProfileMain.main(args));
    }
}
