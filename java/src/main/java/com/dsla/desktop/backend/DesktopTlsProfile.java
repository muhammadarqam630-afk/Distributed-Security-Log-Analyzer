package com.dsla.desktop.backend;

import com.dsla.distributed.security.TlsSettings;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

/** Session-only references to the existing TLS material files. */
public record DesktopTlsProfile(Path identity, Path identityPassword, Path trust, Path trustPassword) {
    public void validate() throws IOException {
        new TlsSettings(identity, identityPassword, trust, trustPassword).load();
    }

    public Map<String, String> environment() {
        return Map.of("DSLA_REQUIRE_TLS", "true",
                "DSLA_TLS_IDENTITY", identity.toAbsolutePath().normalize().toString(),
                "DSLA_TLS_IDENTITY_PASSWORD_FILE", identityPassword.toAbsolutePath().normalize().toString(),
                "DSLA_TLS_TRUST", trust.toAbsolutePath().normalize().toString(),
                "DSLA_TLS_TRUST_PASSWORD_FILE", trustPassword.toAbsolutePath().normalize().toString());
    }
}
