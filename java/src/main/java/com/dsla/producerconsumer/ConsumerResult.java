
package com.dsla.producerconsumer;

import java.util.List;
import java.util.Map;

public record ConsumerResult(
        int consumerId,
        List<QueueMessage> messages,
        int successfulLogins,
        int failedLogins,
        int otherRecords,
        Map<String, Integer> failuresByIp,
        Map<String, Integer> failuresByUsername) {

    public ConsumerResult {

        if (consumerId < 0) {
            throw new IllegalArgumentException(
                    "Invalid consumer ID"
            );
        }

        messages = List.copyOf(messages);

        failuresByIp = Map.copyOf(failuresByIp);

        failuresByUsername =
                Map.copyOf(failuresByUsername);

        if (successfulLogins < 0
                || failedLogins < 0
                || otherRecords < 0
                || (long) successfulLogins
                   + failedLogins
                   + otherRecords != messages.size()) {

            throw new IllegalArgumentException(
                    "Inconsistent consumer statistics"
            );
        }

        if (messages.stream()
                .anyMatch(QueueMessage::termination)) {

            throw new IllegalArgumentException(
                    "Termination messages cannot be results"
            );
        }
    }

    public int totalLogs() {

        return messages.size();
    }
}
