
package com.dsla.distributed.model;

import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.model.LogEntry;

import java.nio.charset.StandardCharsets;

public record NetworkLogRecord(
        boolean present,
        String timestamp,
        String ipAddress,
        String username,
        String status) {

    public NetworkLogRecord {

        if (!present
                && (timestamp != null
                    || ipAddress != null
                    || username != null
                    || status != null)) {

            throw new IllegalArgumentException(
                    "Absent record must not contain fields"
            );
        }

        validateField(timestamp);
        validateField(ipAddress);
        validateField(username);
        validateField(status);
    }

    private static void validateField(String value) {

        if (value != null
                && value.getBytes(
                        StandardCharsets.UTF_8
                ).length
                   > ProtocolConstants.MAX_STRING_BYTES) {

            throw new IllegalArgumentException(
                    "Network record field exceeds byte limit"
            );
        }
    }

    public static NetworkLogRecord absent() {

        return new NetworkLogRecord(
                false,
                null,
                null,
                null,
                null
        );
    }

    public static NetworkLogRecord of(
            String timestamp,
            String ipAddress,
            String username,
            String status) {

        return new NetworkLogRecord(
                true,
                timestamp,
                ipAddress,
                username,
                status
        );
    }

    public static NetworkLogRecord fromLogEntry(
            LogEntry log) {

        if (log == null) {

            return absent();
        }

        return of(
                log.getTimestamp(),
                log.getIpAddress(),
                log.getUsername(),
                log.getStatus()
        );
    }

    public LogEntry toLogEntry() {

        if (!present) {

            return null;
        }

        return new LogEntry(
                timestamp,
                ipAddress,
                username,
                status
        );
    }
}
