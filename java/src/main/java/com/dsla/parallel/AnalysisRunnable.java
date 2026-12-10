
package com.dsla.parallel;

import com.dsla.model.LogEntry;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AnalysisRunnable implements Runnable {

    private final int partitionId;
    private final List<LogEntry> records;
    private final boolean validateFields;

    private final AtomicBoolean started =
            new AtomicBoolean(false);

    private volatile PartialAnalysisResult result;

    private volatile Throwable failure;

    public AnalysisRunnable(
            int partitionId,
            List<LogEntry> records) {

        this(partitionId, records, false);
    }

    AnalysisRunnable(int partitionId, List<LogEntry> records, boolean validateFields) {

        if (partitionId < 0) {
            throw new IllegalArgumentException(
                    "Partition ID cannot be negative"
            );
        }

        this.partitionId = partitionId;
        this.records = List.copyOf(records);
        this.validateFields = validateFields;
    }

    @Override
    public void run() {

        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException(
                    "Worker cannot run twice"
            );
        }

        try {

            result = PartialAnalysisResult.analyze(
                    partitionId,
                    records,
                    validateFields
            );

        } catch (Throwable error) {

            failure = error;

            if (error instanceof Error) {
                throw (Error) error;
            }
        }
    }

    public PartialAnalysisResult getResult() {

        if (failure != null) {
            throw new IllegalStateException(
                    "Worker failed for partition "
                            + partitionId,
                    failure
            );
        }

        if (result == null) {
            throw new IllegalStateException(
                    "Worker has not completed"
            );
        }

        return result;
    }

    public boolean isCompletedSuccessfully() {

        return result != null && failure == null;
    }

    public int getPartitionId() {
        return partitionId;
    }
}
