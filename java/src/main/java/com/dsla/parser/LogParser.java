
package com.dsla.parser;

import com.dsla.model.LogEntry;
import java.util.Locale;

public class LogParser {

    public LogEntry parse(String line) {

        if (line == null || line.isBlank()) {
            return null;
        }

        String[] fields = line.split(",", -1);

        if (fields.length != 4) {
            return null;
        }

        String timestamp = fields[0].trim();
        String ipAddress = fields[1].trim();
        String username = fields[2].trim();
        String status = fields[3].trim()
                .toUpperCase(Locale.ROOT);

        if (timestamp.isEmpty()
                || ipAddress.isEmpty()
                || username.isEmpty()) {

            return null;
        }

        if (!status.equals("SUCCESS")
                && !status.equals("FAILED")) {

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
