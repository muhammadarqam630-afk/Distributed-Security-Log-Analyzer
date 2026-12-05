
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record ProducerConsumerResult(
        int producedCount,
        int successfulLogins,
        int failedLogins,
        int otherRecords,
        Map<String, Integer> failuresByIp,
        Map<String, Integer> failuresByUsername,
        List<LogEntry> orderedRecords,
        List<ConsumerResult> consumers) {

    public ProducerConsumerResult {

        failuresByIp = Map.copyOf(failuresByIp);

        failuresByUsername =
                Map.copyOf(failuresByUsername);

        orderedRecords = List.copyOf(orderedRecords);

        consumers = List.copyOf(consumers);
    }

    public int totalLogs() {

        return orderedRecords.size();
    }

    public static ProducerConsumerResult merge(
            int expectedRecords,
            int producedCount,
            List<ConsumerResult> results) {

        if (expectedRecords < 0
                || producedCount != expectedRecords) {

            throw new IllegalStateException(
                    "Producer record count mismatch"
            );
        }

        List<ConsumerResult> snapshot =
                List.copyOf(results);

        LogEntry[] ordered =
                new LogEntry[expectedRecords];

        int successful = 0;
        int failed = 0;
        int other = 0;
        int processed = 0;

        Map<String, Integer> byIp =
                new HashMap<>();

        Map<String, Integer> byUsername =
                new HashMap<>();

        Set<Integer> consumerIds =
                new HashSet<>();

        for (ConsumerResult result : snapshot) {

            if (!consumerIds.add(result.consumerId())) {

                throw new IllegalStateException(
                        "Duplicate consumer ID"
                );
            }

            successful = Math.addExact(
                    successful, result.successfulLogins()
            );

            failed = Math.addExact(
                    failed, result.failedLogins()
            );

            other = Math.addExact(
                    other, result.otherRecords()
            );

            result.failuresByIp().forEach(
                    (key, value) -> byIp.merge(
                            key, value, Math::addExact
                    )
            );

            result.failuresByUsername().forEach(
                    (key, value) -> byUsername.merge(
                            key, value, Math::addExact
                    )
            );

            for (QueueMessage message : result.messages()) {

                int index = message.index();

                if (index < 0
                        || index >= expectedRecords
                        || ordered[index] != null) {

                    throw new IllegalStateException(
                            "Duplicate or invalid record index: "
                                    + index
                    );
                }

                ordered[index] = message.log();

                processed++;
            }
        }

        if (processed != expectedRecords
                || (long) successful + failed + other
                   != expectedRecords) {

            throw new IllegalStateException(
                    "Missing records or inconsistent statistics"
            );
        }

        long ipFailures = byIp.values()
                .stream()
                .mapToLong(Integer::longValue)
                .sum();

        long usernameFailures = byUsername.values()
                .stream()
                .mapToLong(Integer::longValue)
                .sum();

        if (ipFailures != failed
                || usernameFailures != failed) {

            throw new IllegalStateException(
                    "Failure-map count mismatch"
            );
        }

        return new ProducerConsumerResult(
                producedCount,
                successful,
                failed,
                other,
                byIp,
                byUsername,
                Arrays.asList(ordered),
                snapshot
        );
    }
}
