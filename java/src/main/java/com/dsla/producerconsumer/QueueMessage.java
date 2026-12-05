
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;
import java.util.Objects;

public record QueueMessage(
        int index,
        LogEntry log,
        boolean termination) {

    public QueueMessage {

        if (termination) {
            if (index != -1 || log != null) {
                throw new IllegalArgumentException(
                        "Invalid termination message"
                );
            }
        } else {
            if (index < 0) {
                throw new IllegalArgumentException(
                        "Record index must be non-negative"
                );
            }

            Objects.requireNonNull(log, "Log cannot be null");
        }
    }

    public static QueueMessage data(
            int index, LogEntry log) {

        return new QueueMessage(index, log, false);
    }

    public static QueueMessage poisonPill() {

        return new QueueMessage(-1, null, true);
    }
}
