
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LogConsumer {

    private final int consumerId;

    private final LogBuffer buffer;

    private final AtomicBoolean started =
            new AtomicBoolean(false);

    private volatile ConsumerResult result;

    public LogConsumer(
            int consumerId,
            LogBuffer buffer) {

        if (consumerId < 0) {
            throw new IllegalArgumentException(
                    "Consumer ID cannot be negative"
            );
        }

        this.consumerId = consumerId;

        this.buffer = Objects.requireNonNull(buffer);
    }

    public void consume()
            throws InterruptedException {

        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException(
                    "Consumer cannot run twice"
            );
        }

        int successful = 0;
        int failed = 0;
        int other = 0;

        List<QueueMessage> processed =
                new ArrayList<>();

        Map<String, Integer> byIp =
                new HashMap<>();

        Map<String, Integer> byUsername =
                new HashMap<>();

        while (true) {

            QueueMessage message = buffer.take();

            if (message.termination()) {

                break;
            }

            LogEntry log = message.log();

            processed.add(message);

            if (log.isSuccessfulLogin()) {

                successful++;

            } else if (log.isFailedLogin()) {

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

            } else {

                other++;
            }
        }

        result = new ConsumerResult(
                consumerId,
                processed,
                successful,
                failed,
                other,
                byIp,
                byUsername
        );
    }

    public ConsumerResult getResult() {

        if (result == null) {
            throw new IllegalStateException(
                    "Consumer did not finish successfully"
            );
        }

        return result;
    }
}
