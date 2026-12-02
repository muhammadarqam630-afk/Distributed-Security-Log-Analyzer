
package com.dsla.parallel;

import com.dsla.model.LogEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class LogPartitioner {

    private LogPartitioner() {
    }

    public static List<List<LogEntry>> partition(
            List<LogEntry> logs,
            int requestedThreads) {

        Objects.requireNonNull(logs, "Logs cannot be null");

        if (requestedThreads < 1) {
            throw new IllegalArgumentException(
                    "Thread count must be positive"
            );
        }

        List<LogEntry> snapshot = List.copyOf(logs);

        if (snapshot.isEmpty()) {
            return List.of();
        }

        int actualThreads = Math.min(
                requestedThreads,
                snapshot.size()
        );

        int baseSize = snapshot.size() / actualThreads;
        int remainder = snapshot.size() % actualThreads;

        List<List<LogEntry>> partitions =
                new ArrayList<>();

        int start = 0;

        for (int i = 0; i < actualThreads; i++) {

            int size = baseSize
                    + (i < remainder ? 1 : 0);

            int end = start + size;

            partitions.add(
                    List.copyOf(
                            snapshot.subList(start, end)
                    )
            );

            start = end;
        }

        return List.copyOf(partitions);
    }
}
