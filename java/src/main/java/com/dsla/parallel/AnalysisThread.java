
package com.dsla.parallel;

import com.dsla.model.LogEntry;

import java.util.List;

public final class AnalysisThread extends Thread {

    private final AnalysisRunnable worker;

    public AnalysisThread(
            int partitionId,
            List<LogEntry> records) {

        this(partitionId, records, false);
    }

    AnalysisThread(int partitionId, List<LogEntry> records, boolean validateFields) {

        super("dsla-thread-" + partitionId);

        this.worker = new AnalysisRunnable(
                partitionId,
                records,
                validateFields
        );
    }

    @Override
    public void run() {

        worker.run();
    }

    public PartialAnalysisResult getResult() {

        return worker.getResult();
    }

    public int getPartitionId() {

        return worker.getPartitionId();
    }

    public boolean isCompletedSuccessfully() {

        return worker.isCompletedSuccessfully();
    }
}
