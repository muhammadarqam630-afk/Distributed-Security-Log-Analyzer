package com.dsla.reader;

import com.dsla.model.LogEntry;
import com.dsla.parser.LogParser;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class LogReader {

    private final LogParser parser = new LogParser();

    private int invalidRecords;

    public int getInvalidRecords() {
        return invalidRecords;
    }

    public List<LogEntry> readLogs(String filePath)
            throws IOException {

        List<LogEntry> logs = new ArrayList<>();

        invalidRecords = 0;

        try (BufferedReader reader =
                Files.newBufferedReader(
                    Path.of(filePath),
                    StandardCharsets.UTF_8
                )) {

            String header = reader.readLine();

            if (header == null) {
                return logs;
            }

            requireHeader(header);

            String line;

            while ((line = reader.readLine()) != null) {

                LogEntry log = parser.parse(line);

                if (log != null) {

                    logs.add(log);

                } else {

                    invalidRecords++;
                }
            }
        }

        if (invalidRecords > 0) {

            System.err.println(
                "Invalid records skipped: "
                + invalidRecords
            );
        }

        return logs;
    }

    public static void requireHeader(String header) throws IOException {
        String normalized = header.replace("\uFEFF", "").trim();
        if (!normalized.equalsIgnoreCase("timestamp,ip,username,status")) {
            throw new IOException("Invalid CSV header: " + normalized);
        }
    }
}
