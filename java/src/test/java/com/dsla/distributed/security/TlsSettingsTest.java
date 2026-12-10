package com.dsla.distributed.security;

import org.junit.jupiter.api.Test;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TlsSettingsTest {
    @Test
    void acceptsCompleteSettingsAndRejectsPartialConfiguration() {
        assertTrue(TlsSettings.fromEnvironment(Map.of()).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> TlsSettings.fromEnvironment(Map.of("DSLA_REQUIRE_TLS", "true")));
        assertThrows(IllegalArgumentException.class,
                () -> TlsSettings.fromEnvironment(Map.of("DSLA_REQUIRE_TLS", "maybe")));
        assertThrows(IllegalArgumentException.class,
                () -> TlsSettings.fromEnvironment(Map.of("DSLA_TLS_IDENTITY", "key.p12")));
        var settings = TlsSettings.fromEnvironment(Map.of(
                "DSLA_TLS_IDENTITY", "key.p12",
                "DSLA_TLS_IDENTITY_PASSWORD_FILE", "private/key-password",
                "DSLA_TLS_TRUST", "trust.p12",
                "DSLA_TLS_TRUST_PASSWORD_FILE", "private/trust-password")).orElseThrow();
        assertEquals(Path.of("private/key-password"), settings.identityPassword());
    }
}
