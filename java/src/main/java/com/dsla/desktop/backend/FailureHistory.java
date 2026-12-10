package com.dsla.desktop.backend;

import com.dsla.detection.GlobalThreatAnalysis;
import com.dsla.detection.ThreatDetector;
import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/** Stores sorted failure runs on disk so even a single huge burst needs no in-memory window. */
final class FailureHistory implements AutoCloseable {
    private record Event(String target, long second) {}
    private static final Comparator<Event> ORDER =
            Comparator.comparing(Event::target).thenComparingLong(Event::second);

    private final Path directory;
    private final List<Path> runs = new ArrayList<>();

    FailureHistory(Path directory) {
        this.directory = directory;
    }

    int append(List<LogEntry> logs) throws IOException {
        var events = new ArrayList<Event>();
        for (LogEntry log : logs) {
            if (log.isFailedLogin()) {
                try {
                    long second = GlobalThreatAnalysis.parseTimestamp(log).toEpochSecond(ZoneOffset.UTC);
                    events.add(new Event(log.getIpAddress() + " | " + log.getUsername(), second));
                } catch (DateTimeParseException invalidTimestamp) {
                    // The CSV parser lets engines count malformed timestamps as invalid.
                }
            }
        }
        if (events.isEmpty()) {
            return 0;
        }
        events.sort(ORDER);
        Path run = Files.createTempFile(directory, "failure-history-", ".txt");
        runs.add(run);
        try (var writer = Files.newBufferedWriter(run)) {
            for (Event event : events) {
                writer.write(Long.toString(event.second()));
                writer.write('\t');
                writer.write(event.target());
                writer.newLine();
            }
        }
        return events.size();
    }

    void addBurstAlerts(AnalysisResult result, int threshold) throws IOException {
        try (var left = new Merge(runs); var right = new Merge(runs)) {
            Event low = left.next(), high;
            String target = null;
            int first = 0, last = 0, maximum = 0;
            while ((high = right.next()) != null) {
                if (!high.target().equals(target)) {
                    if (target != null) {
                        ThreatDetector.addBurstAlert(result, threshold, target, maximum);
                    }
                    target = high.target();
                    maximum = 0;
                }
                while (!low.target().equals(target) || high.second() - low.second() > ThreatDetector.WINDOW_SECONDS) {
                    low = left.next();
                    first++;
                }
                maximum = Math.max(maximum, ++last - first);
            }
            if (target != null) {
                ThreatDetector.addBurstAlert(result, threshold, target, maximum);
            }
        }
    }

    @Override
    public void close() throws IOException {
        for (Path run : runs) {
            Files.deleteIfExists(run);
        }
    }

    private static final class Merge implements AutoCloseable {
        private record Head(Event event, BufferedReader reader) {}
        private final List<BufferedReader> readers = new ArrayList<>();
        private final PriorityQueue<Head> heads = new PriorityQueue<>(Comparator.comparing(Head::event, ORDER));

        Merge(List<Path> runs) throws IOException {
            try {
                for (Path path : runs) {
                    BufferedReader reader = Files.newBufferedReader(path);
                    readers.add(reader);
                    advance(reader);
                }
            } catch (IOException | RuntimeException failure) {
                try {
                    close();
                } catch (IOException cleanup) {
                    failure.addSuppressed(cleanup);
                }
                throw failure;
            }
        }

        Event next() throws IOException {
            Head head = heads.poll();
            if (head == null) {
                return null;
            }
            advance(head.reader());
            return head.event();
        }

        private void advance(BufferedReader reader) throws IOException {
            String line = reader.readLine();
            if (line != null) {
                int separator = line.indexOf('\t');
                long second = Long.parseLong(line.substring(0, separator));
                heads.add(new Head(new Event(line.substring(separator + 1), second), reader));
            }
        }

        @Override
        public void close() throws IOException {
            IOException failure = null;
            for (BufferedReader reader : readers) {
                try {
                    reader.close();
                } catch (IOException e) {
                    if (failure == null) {
                        failure = e;
                    } else {
                        failure.addSuppressed(e);
                    }
                }
            }
            if (failure != null) {
                throw failure;
            }
        }
    }
}
