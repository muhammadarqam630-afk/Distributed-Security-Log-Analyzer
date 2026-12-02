
package com.dsla.parallel;

import com.dsla.model.LogEntry;

import java.util.List;

public final class AnalysisThread extends Thread {

    private final AnalysisRunnable worker;

    public AnalysisThread(
            int partitionId,
            List<LogEntry> records) {

        super("dsla-thread-" + partitionId);

        this.worker = new AnalysisRunnable(
                partitionId,
                records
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
