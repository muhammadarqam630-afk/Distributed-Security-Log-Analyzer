package com.dsla.distributed.security;

import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class SecurityAuditTest {
    @Test
    void boundsRepeatedEventsAndKeepsUntrustedActorTextOutOfLogRecords() {
        var records = new ArrayList<String>();
        var clock = Clock.fixed(Instant.parse("2026-12-10T00:00:00Z"), ZoneOffset.UTC);
        var audit = new SecurityAudit("untrusted\nvalue", clock, records::add);
        for (int i = 0; i < 100; i++) {
            audit.record(SecurityAudit.Event.TLS_REJECTED);
        }
        assertEquals(32, records.size());
        assertEquals("{\"time\":\"2026-12-10T00:00:00Z\",\"event\":\"TLS_REJECTED\","
                + "\"actor\":\"unknown\",\"previousMinuteSuppressed\":0}", records.get(0));
        audit.record(SecurityAudit.Event.CONNECTION_LIMIT);
        assertEquals(33, records.size());
    }
}
