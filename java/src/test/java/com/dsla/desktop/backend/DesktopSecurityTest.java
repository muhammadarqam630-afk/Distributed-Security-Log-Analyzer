package com.dsla.desktop.backend;

import com.dsla.distributed.security.SecurityAudit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DesktopSecurityTest {
    @TempDir Path directory;

    @Test void profileUsesOnlyFileReferencesAndRequiresTls() {
        var profile = new DesktopTlsProfile(directory.resolve("identity.p12"), directory.resolve("identity.pass"),
                directory.resolve("trust.p12"), directory.resolve("trust.pass"));
        Map<String, String> environment = profile.environment();
        assertEquals("true", environment.get("DSLA_REQUIRE_TLS"));
        assertEquals(directory.resolve("trust.pass").toString(), environment.get("DSLA_TLS_TRUST_PASSWORD_FILE"));
        assertEquals(5, environment.size());
        assertThrows(IOException.class, profile::validate);
    }

    @Test void auditReaderRejectsUnknownOrUnstructuredMessages() {
        String valid = """
                INFO: {"time":"2026-12-10T10:00:00Z","event":"TLS_JOB_COMPLETED","actor":"desktop","previousMinuteSuppressed":0}""";
        assertEquals(SecurityAudit.Event.TLS_JOB_COMPLETED, DesktopAuditEntry.parse(valid).orElseThrow().event());
        assertTrue(DesktopAuditEntry.parse(valid.replace("TLS_JOB_COMPLETED", "UNRECOGNIZED")).isEmpty());
        assertTrue(DesktopAuditEntry.parse(valid.replace("\"desktop\"", "\"192.0.2.1 alice\"")).isEmpty());
        assertTrue(DesktopAuditEntry.parse("arbitrary console text").isEmpty());
    }
}
