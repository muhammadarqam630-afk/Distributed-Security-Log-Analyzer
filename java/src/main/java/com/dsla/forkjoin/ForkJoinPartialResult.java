
package com.dsla.forkjoin;

import com.dsla.model.LogEntry;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Locale;
import java.util.Objects;

import java.util.concurrent.CancellationException;

public record ForkJoinPartialResult(
        int totalLogs,
        int successfulLogins,
        int failedLogins,
        int invalidLogs,
        Map<String, Integer> failuresByIp,
        Map<String, Integer> failuresByUsername) {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter
                    .ofPattern("uuuu-MM-dd HH:mm:ss")
                    .withResolverStyle(ResolverStyle.STRICT);

    public ForkJoinPartialResult {

        failuresByIp = Map.copyOf(failuresByIp);

        failuresByUsername =
                Map.copyOf(failuresByUsername);

        if (totalLogs < 0
                || successfulLogins < 0
                || failedLogins < 0
                || invalidLogs < 0) {

            throw new IllegalArgumentException(
                    "Statistics cannot be negative"
            );
        }

        if ((long) successfulLogins
                + failedLogins
                + invalidLogs != totalLogs) {

            throw new IllegalArgumentException(
                    "Inconsistent record counts"
            );
        }

        validateMap(failuresByIp, failedLogins);

        validateMap(failuresByUsername, failedLogins);
    }

    private static void validateMap(
            Map<String, Integer> map,
            int expectedFailures) {

        long sum = 0;

        for (int count : map.values()) {

            if (count < 1) {

                throw new IllegalArgumentException(
                        "Failure counts must be positive"
                );
            }

            sum += count;
        }

        if (sum != expectedFailures) {

            throw new IllegalArgumentException(
                    "Failure map count mismatch"
            );
        }
    }

    public static ForkJoinPartialResult empty() {

        return new ForkJoinPartialResult(
                0, 0, 0, 0,
                Map.of(),
                Map.of()
        );
    }

    public enum Classification {

        SUCCESS,
        FAILED,
        INVALID
    }

    public static Classification classify(LogEntry log) {

        if (log == null
                || log.getTimestamp() == null
                || log.getStatus() == null
                || log.getIpAddress() == null
                || log.getIpAddress().trim().isEmpty()
                || log.getUsername() == null
                || log.getUsername().trim().isEmpty()) {

            return Classification.INVALID;
        }

        try {

            LocalDateTime.parse(
                    log.getTimestamp(),
                    FORMATTER
            );

        } catch (DateTimeParseException error) {

            return Classification.INVALID;
        }

        return switch (
                log.getStatus().toUpperCase(Locale.ROOT)) {

            case "SUCCESS" -> Classification.SUCCESS;

            case "FAILED" -> Classification.FAILED;

            default -> Classification.INVALID;
        };
    }

    public static ForkJoinPartialResult analyzeRange(
            List<LogEntry> logs,
            int from,
            int to) {

        Objects.requireNonNull(logs);

        Objects.checkFromToIndex(
                from,
                to,
                logs.size()
        );

        int successful = 0;
        int failed = 0;
        int invalid = 0;

        Map<String, Integer> byIp =
                new HashMap<>();

        Map<String, Integer> byUsername =
                new HashMap<>();

        for (int i = from; i < to; i++) {

            if (Thread.currentThread().isInterrupted()) {

                throw new CancellationException(
                        "Fork/Join worker interrupted"
                );
            }

            LogEntry log = logs.get(i);

            switch (classify(log)) {

                case SUCCESS -> successful++;

                case FAILED -> {

                    failed++;

                    byIp.merge(
                            log.getIpAddress(),
                            1,
                            Integer::sum
                    );

                    byUsername.merge(
                            log.getUsername(),
                            1,
                            Integer::sum
                    );
                }

                case INVALID -> invalid++;
            }
        }

        return new ForkJoinPartialResult(
                to - from,
                successful,
                failed,
                invalid,
                byIp,
                byUsername
        );
    }

    public ForkJoinPartialResult merge(
            ForkJoinPartialResult other) {

        Objects.requireNonNull(other);

        Map<String, Integer> mergedIps =
                new HashMap<>(failuresByIp);

        Map<String, Integer> mergedUsernames =
                new HashMap<>(failuresByUsername);

        other.failuresByIp().forEach(
                (key, value) -> mergedIps.merge(
                        key,
                        value,
                        Math::addExact
                )
        );

        other.failuresByUsername().forEach(
                (key, value) -> mergedUsernames.merge(
                        key,
                        value,
                        Math::addExact
                )
        );

        return new ForkJoinPartialResult(
                Math.addExact(totalLogs, other.totalLogs()),
                Math.addExact(
                        successfulLogins,
                        other.successfulLogins()
                ),
                Math.addExact(
                        failedLogins,
                        other.failedLogins()
                ),
                Math.addExact(
                        invalidLogs,
                        other.invalidLogs()
                ),
                mergedIps,
                mergedUsernames
        );
    }

    public int validLogs() {

        return successfulLogins + failedLogins;
    }
}
