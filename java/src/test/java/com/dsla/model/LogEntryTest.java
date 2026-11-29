
package com.dsla.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LogEntryTest {

    @Test
    void shouldStoreLogInformation() {

        LogEntry log = new LogEntry(
                "2026-11-25 10:00:01",
                "192.168.1.10",
                "admin",
                "FAILED"
        );

        assertEquals(
                "2026-11-25 10:00:01",
                log.getTimestamp()
        );

        assertEquals(
                "192.168.1.10",
                log.getIpAddress()
        );

        assertEquals("admin", log.getUsername());

        assertEquals("FAILED", log.getStatus());
    }

    @Test
    void shouldIdentifyFailedLogin() {

        LogEntry log = new LogEntry(
                "2026-11-25 10:00:01",
                "192.168.1.10",
                "admin",
                "FAILED"
        );

        assertTrue(log.isFailedLogin());

        assertFalse(log.isSuccessfulLogin());
    }

    @Test
    void shouldIdentifySuccessfulLogin() {

        LogEntry log = new LogEntry(
                "2026-11-25 10:00:01",
                "192.168.1.20",
                "user1",
                "SUCCESS"
        );

        assertTrue(log.isSuccessfulLogin());

        assertFalse(log.isFailedLogin());
    }
}
