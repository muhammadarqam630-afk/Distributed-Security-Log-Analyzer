
package com.dsla.reader;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LogReaderTest {

    @TempDir
    Path tempDirectory;

    @Test
    void shouldReadValidRecords() throws IOException {

        Path file = tempDirectory.resolve("test.csv");

        Files.writeString(file,
                "timestamp,ip,username,status\n"
                + "2026-11-25 10:00:01,"
                + "192.168.1.10,admin,FAILED\n"
                + "2026-11-25 10:00:02,"
                + "192.168.1.20,user1,SUCCESS\n"
        );

        LogReader reader = new LogReader();

        List<LogEntry> logs =
                reader.readLogs(file.toString());

        assertEquals(2, logs.size());

        assertTrue(logs.get(0).isFailedLogin());

        assertTrue(logs.get(1).isSuccessfulLogin());
    }

    @Test
    void shouldSkipMalformedRecords() throws IOException {

        Path file = tempDirectory.resolve("invalid.csv");

        Files.writeString(file,
                "timestamp,ip,username,status\n"
                + "invalid,record\n"
                + "2026-11-25 10:00:01,"
                + "192.168.1.10,admin,FAILED\n"
        );

        LogReader reader = new LogReader();

        List<LogEntry> logs =
                reader.readLogs(file.toString());

        assertEquals(1, logs.size());
    }

    @Test
    void shouldHandleEmptyFile() throws IOException {

        Path file = tempDirectory.resolve("empty.csv");

        Files.writeString(file, "");

        LogReader reader = new LogReader();

        assertTrue(
                reader.readLogs(file.toString()).isEmpty()
        );
    }

    @Test
    void shouldRejectInvalidHeader() throws IOException {

        Path file = tempDirectory.resolve("header.csv");

        Files.writeString(file, "wrong,header\n");

        LogReader reader = new LogReader();

        assertThrows(
                IOException.class,
                () -> reader.readLogs(file.toString())
        );
    }

    @Test
    void shouldReportMissingFile() {

        LogReader reader = new LogReader();

        Path file = tempDirectory.resolve("missing.csv");

        assertThrows(
                IOException.class,
                () -> reader.readLogs(file.toString())
        );
    }
}
