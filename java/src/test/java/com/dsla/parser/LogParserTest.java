
package com.dsla.parser;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LogParserTest {

    private final LogParser parser = new LogParser();

    @Test
    void shouldParseValidLog() {

        LogEntry log = parser.parse(
                "2026-11-25 10:00:01,"
                + "192.168.1.10,admin,FAILED"
        );

        assertNotNull(log);

        assertEquals(
                "192.168.1.10",
                log.getIpAddress()
        );

        assertEquals("admin", log.getUsername());

        assertTrue(log.isFailedLogin());
    }

    @Test
    void shouldRejectInvalidColumnCount() {

        assertNull(
                parser.parse("invalid,record")
        );
    }

    @Test
    void shouldRejectEmptyLine() {

        assertNull(parser.parse(""));
    }

    @Test
    void shouldRejectUnknownStatus() {

        assertNull(
                parser.parse(
                        "2026-11-25 10:00:01,"
                        + "192.168.1.10,admin,UNKNOWN"
                )
        );
    }

    @Test
    void shouldNormalizeStatusAndWhitespace() {

        LogEntry log = parser.parse(
                "2026-11-25 10:00:01,"
                + " 192.168.1.10 , admin , failed "
        );

        assertNotNull(log);

        assertEquals(
                "192.168.1.10",
                log.getIpAddress()
        );

        assertEquals("FAILED", log.getStatus());
    }

    @Test
    void shouldRejectMissingUsername() {

        assertNull(
                parser.parse(
                        "2026-11-25 10:00:01,"
                        + "192.168.1.10,,FAILED"
                )
        );
    }
}
