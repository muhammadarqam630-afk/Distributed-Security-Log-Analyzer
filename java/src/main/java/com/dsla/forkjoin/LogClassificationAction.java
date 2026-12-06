
package com.dsla.forkjoin;

import com.dsla.model.LogEntry;

import java.util.List;
import java.util.Objects;

import java.util.concurrent.RecursiveAction;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LogClassificationAction
        extends RecursiveAction {

    public static final int SUCCESS = 1;

    public static final int FAILED = -1;

    public static final int INVALID = 0;

    private final List<LogEntry> logs;

    private final int[] classifications;

    private final int from;

    private final int to;

    private final int threshold;

    private final int depth;

    private final ForkJoinTaskStatistics statistics;

    private final AtomicBoolean cancelled;

    public LogClassificationAction(
            List<LogEntry> logs,
            int[] classifications,
            int from,
            int to,
            int threshold,
            int depth,
            ForkJoinTaskStatistics statistics,
            AtomicBoolean cancelled) {

        this.logs = Objects.requireNonNull(logs);

        this.classifications =
                Objects.requireNonNull(classifications);

        if (classifications.length != logs.size()) {

            throw new IllegalArgumentException(
                    "Classification array size mismatch"
            );
        }

        Objects.checkFromToIndex(
                from, to, logs.size()
        );

        if (threshold < 1 || depth < 0) {

            throw new IllegalArgumentException(
                    "Invalid classification task configuration"
            );
        }

        this.from = from;
        this.to = to;
        this.threshold = threshold;
        this.depth = depth;

        this.statistics =
                Objects.requireNonNull(statistics);

        this.cancelled =
                Objects.requireNonNull(cancelled);
    }

    private void checkCancellation() {

        if (cancelled.get()
                || Thread.currentThread().isInterrupted()) {

            throw new CancellationException(
                    "Classification cancelled"
            );
        }
    }

    public static int classifyRecord(LogEntry log) {

        return switch (
                ForkJoinPartialResult.classify(log)) {

            case SUCCESS -> SUCCESS;

            case FAILED -> FAILED;

            case INVALID -> INVALID;
        };
    }

    @Override
    protected void compute() {

        try {

            checkCancellation();

            statistics.recordTask(depth);

            int size = to - from;

            if (size <= threshold) {

                for (int i = from; i < to; i++) {

                    checkCancellation();

                    classifications[i] =
                            classifyRecord(logs.get(i));
                }

                statistics.recordLeaf(size);

                return;
            }

            statistics.recordSplit();

            int middle = from + size / 2;

            LogClassificationAction left =
                    new LogClassificationAction(
                            logs,
                            classifications,
                            from,
                            middle,
                            threshold,
                            depth + 1,
                            statistics,
                            cancelled
                    );

            LogClassificationAction right =
                    new LogClassificationAction(
                            logs,
                            classifications,
                            middle,
                            to,
                            threshold,
                            depth + 1,
                            statistics,
                            cancelled
                    );

            left.fork();

            try {

                right.compute();

                left.join();

                checkCancellation();

            } catch (RuntimeException | Error error) {

                cancelled.set(true);

                left.cancel(false);

                throw error;
            }

        } catch (RuntimeException | Error error) {

            cancelled.set(true);

            throw error;
        }
    }
}
