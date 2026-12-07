
package com.dsla.distributed;

import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NetworkLogRecordTest {

    @Test
    void convertsExistingLogEntry() {

        LogEntry log = new LogEntry(
                "2026-12-07 09:00:00",
                "192.168.1.10",
                "admin",
                "FAILED"
        );

        NetworkLogRecord record =
                NetworkLogRecord.fromLogEntry(log);

        assertTrue(record.present());

        assertEquals(
                log.getTimestamp(),
                record.timestamp()
        );

        assertEquals(
                log.getIpAddress(),
                record.ipAddress()
        );

        assertEquals(
                log.getUsername(),
                record.username()
        );

        assertEquals(
                log.getStatus(),
                record.status()
        );
    }

    @Test
    void convertsBackToLogEntry() {

        NetworkLogRecord record =
                NetworkLogRecord.of(
                        "2026-12-07 09:00:00",
                        "192.168.1.20",
                        "user",
                        "SUCCESS"
                );

        LogEntry log = record.toLogEntry();

        assertEquals(
                record.timestamp(),
                log.getTimestamp()
        );

        assertEquals(
                record.ipAddress(),
                log.getIpAddress()
        );

        assertEquals(
                record.username(),
                log.getUsername()
        );

        assertEquals(
                record.status(),
                log.getStatus()
        );
    }

    @Test
    void preservesAbsentRecord() {

        var record =
                NetworkLogRecord.fromLogEntry(null);

        assertFalse(record.present());

        assertNull(record.toLogEntry());
    }

    @Test
    void preservesInvalidFields() {

        var record = NetworkLogRecord.of(
                "invalid-date",
                null,
                "",
                "UNKNOWN"
        );

        assertTrue(record.present());

        assertNull(record.ipAddress());

        assertEquals("", record.username());

        assertEquals(
                "UNKNOWN",
                record.status()
        );
    }

    @Test
    void rejectsAbsentRecordWithFields() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new NetworkLogRecord(
                        false,
                        "timestamp",
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    void acceptsMaximumAsciiLength() {

        assertDoesNotThrow(
                () -> NetworkLogRecord.of(
                        null,
                        null,
                        "a".repeat(256),
                        null
                )
        );
    }

    @Test
    void rejectsOversizedAsciiField() {

        assertThrows(
                IllegalArgumentException.class,

                () -> NetworkLogRecord.of(
                        null,
                        null,
                        "a".repeat(257),
                        null
                )
        );
    }

    @Test
    void enforcesUtf8ByteLimit() {

        assertDoesNotThrow(
                () -> NetworkLogRecord.of(
                        null,
                        null,
                        "\u00E9".repeat(128),
                        null
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> NetworkLogRecord.of(
                        null,
                        null,
                        "\u00E9".repeat(129),
                        null
                )
        );
    }
}
