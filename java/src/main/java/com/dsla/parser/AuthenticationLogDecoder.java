package com.dsla.parser;

import com.dsla.model.LogEntry;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

/** Decodes log records for the detector using the same rules in each analysis mode. */
public final class AuthenticationLogDecoder {
    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

    private AuthenticationLogDecoder() {}

    public record Attempt(LocalDateTime timestamp, String ip, String username, String status) {}

    public static Attempt decode(LogEntry log) {
        if (log == null || log.getTimestamp() == null || log.getStatus() == null) {
            return null;
        }

        try {
            var timestamp = LocalDateTime.parse(log.getTimestamp(), TIMESTAMP_FORMAT);
            return new Attempt(timestamp, log.getIpAddress(), log.getUsername(),
                    log.getStatus().toUpperCase(Locale.ROOT));
        } catch (DateTimeParseException invalidTimestamp) {
            return null;
        }
    }
}
