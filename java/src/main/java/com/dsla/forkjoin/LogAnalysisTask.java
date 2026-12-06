
package com.dsla.forkjoin;

import com.dsla.model.LogEntry;

import java.util.List;
import java.util.Objects;

import java.util.concurrent.RecursiveTask;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LogAnalysisTask
        extends RecursiveTask<ForkJoinPartialResult> {

    private final List<LogEntry> logs;

    private final int from;

    private final int to;

    private final int threshold;

    private final int depth;

    private final ForkJoinTaskStatistics statistics;

    private final AtomicBoolean cancelled;

    public LogAnalysisTask(
            List<LogEntry> logs,
            int from,
            int to,
            int threshold,
            int depth,
            ForkJoinTaskStatistics statistics,
            AtomicBoolean cancelled) {

        this.logs = Objects.requireNonNull(logs);

        Objects.checkFromToIndex(
                from, to, logs.size()
        );

        if (threshold < 1 || depth < 0) {

            throw new IllegalArgumentException(
                    "Invalid recursive task configuration"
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
                    "Recursive analysis cancelled"
            );
        }
    }

    @Override
    protected ForkJoinPartialResult compute() {

        try {

            checkCancellation();

            statistics.recordTask(depth);

            int size = to - from;

            if (size <= threshold) {

                ForkJoinPartialResult result =
                        ForkJoinPartialResult.analyzeRange(
                                logs,
                                from,
                                to
                        );

                checkCancellation();

                statistics.recordLeaf(size);

                return result;
            }

            statistics.recordSplit();

            int middle = from + size / 2;

            LogAnalysisTask left =
                    new LogAnalysisTask(
                            logs,
                            from,
                            middle,
                            threshold,
                            depth + 1,
                            statistics,
                            cancelled
                    );

            LogAnalysisTask right =
                    new LogAnalysisTask(
                            logs,
                            middle,
                            to,
                            threshold,
                            depth + 1,
                            statistics,
                            cancelled
                    );

            left.fork();

            try {

                ForkJoinPartialResult rightResult =
                        right.compute();

                ForkJoinPartialResult leftResult =
                        left.join();

                checkCancellation();

                return leftResult.merge(rightResult);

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
