package com.dsla.desktop.backend;

import com.dsla.distributed.security.SecurityAudit;

import java.time.Instant;
import java.util.Optional;
import java.util.regex.Pattern;

/** Allowlisted and structured view of the existing security audit output. */
public record DesktopAuditEntry(Instant time, SecurityAudit.Event event, String actor, long suppressed) {
    private static final Pattern EVENT = Pattern.compile(
            "^(?:INFO: )?\\{\"time\":\"([0-9T:Z.\\-]+)\",\"event\":\"([A-Z_]+)\","
                    + "\"actor\":\"([A-Za-z0-9._-]{1,64})\",\"previousMinuteSuppressed\":([0-9]+)\\}$");

    public static Optional<DesktopAuditEntry> parse(String line) {
        var match = EVENT.matcher(line);
        if (!match.matches()) return Optional.empty();
        try {
            return Optional.of(new DesktopAuditEntry(Instant.parse(match.group(1)),
                    SecurityAudit.Event.valueOf(match.group(2)), match.group(3), Long.parseLong(match.group(4))));
        } catch (IllegalArgumentException | java.time.DateTimeException malformed) {
            return Optional.empty();
        }
    }
}
