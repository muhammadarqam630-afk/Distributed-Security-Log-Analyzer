package com.dsla.distributed.security;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Deployment configuration contains file paths only. Secret values stay in the files. */
public record TlsSettings(Path identity, Path identityPassword, Path trust, Path trustPassword) {
    private static final List<String> VARIABLES = List.of(
            "DSLA_TLS_IDENTITY", "DSLA_TLS_IDENTITY_PASSWORD_FILE",
            "DSLA_TLS_TRUST", "DSLA_TLS_TRUST_PASSWORD_FILE");

    public static Optional<TlsSettings> fromEnvironment(Map<String, String> environment) {
        String required = environment.getOrDefault("DSLA_REQUIRE_TLS", "false");
        if (!"true".equalsIgnoreCase(required) && !"false".equalsIgnoreCase(required)) {
            throw new IllegalArgumentException("DSLA_REQUIRE_TLS must be true or false");
        }
        if (VARIABLES.stream().noneMatch(environment::containsKey)) {
            if ("true".equalsIgnoreCase(required)) {
                throw new IllegalArgumentException("TLS is required but no TLS stores were configured");
            }
            return Optional.empty();
        }
        for (String variable : VARIABLES) {
            var value = environment.get(variable);
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("Missing TLS configuration variable " + variable);
            }
        }
        var paths = VARIABLES.stream().map(variable -> Path.of(environment.get(variable))).toList();
        return Optional.of(new TlsSettings(paths.get(0), paths.get(1), paths.get(2), paths.get(3)));
    }

    public static TlsTransport loadEnvironment() throws IOException {
        var configured = fromEnvironment(System.getenv());
        return configured.isPresent() ? configured.get().load() : null;
    }

    public TlsTransport load() throws IOException {
        return new TlsTransport(TlsMaterial.load(identity, identityPassword, trust, trustPassword));
    }
}
