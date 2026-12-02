
package com.dsla.parallel;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnalysisRunnableTest {

    private List<LogEntry> createLogs() {

        return List.of(
                new LogEntry(
                        "2026-11-25 10:00:01",
                        "192.168.1.10",
                        "admin",
                        "FAILED"
                )
        );
    }

    @Test
    void shouldAnalyzeUsingRunnable()
            throws InterruptedException {

        AnalysisRunnable worker =
                new AnalysisRunnable(0, createLogs());

        Thread thread = new Thread(worker);

        thread.start();
        thread.join();

        assertTrue(worker.isCompletedSuccessfully());

        assertEquals(
                1,
                worker.getResult().getFailedLogins()
        );
    }

    @Test
    void shouldRejectResultBeforeExecution() {

        AnalysisRunnable worker =
                new AnalysisRunnable(0, createLogs());

        assertThrows(
                IllegalStateException.class,
                worker::getResult
        );
    }

    @Test
    void shouldPreservePartitionId() {

        AnalysisRunnable worker =
                new AnalysisRunnable(3, createLogs());

        worker.run();

        assertEquals(
                3,
                worker.getResult().getPartitionId()
        );
    }

    @Test
    void shouldRejectRepeatedExecution() {

        AnalysisRunnable worker =
                new AnalysisRunnable(0, createLogs());

        worker.run();

        assertThrows(
                IllegalStateException.class,
                worker::run
        );
    }

    @Test
    void shouldReportInterruptedWorkerFailure()
            throws InterruptedException {

        AnalysisRunnable worker =
                new AnalysisRunnable(0, createLogs());

        Thread thread = new Thread(() -> {

            Thread.currentThread().interrupt();

            worker.run();
        });

        thread.start();
        thread.join();

        assertFalse(worker.isCompletedSuccessfully());

        assertThrows(
                IllegalStateException.class,
                worker::getResult
        );
    }
}
