
package com.dsla.parallel;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnalysisThreadTest {

    private AnalysisThread createWorker() {

        return new AnalysisThread(
                0,
                List.of(
                        new LogEntry(
                                "2026-11-25 10:00:01",
                                "192.168.1.10",
                                "admin",
                                "FAILED"
                        )
                )
        );
    }

    @Test
    void shouldStartInNewState() {

        AnalysisThread worker = createWorker();

        assertEquals(
                Thread.State.NEW,
                worker.getState()
        );
    }

    @Test
    void shouldCompleteAnalysis()
            throws InterruptedException {

        AnalysisThread worker = createWorker();

        worker.start();
        worker.join();

        assertTrue(worker.isCompletedSuccessfully());

        assertEquals(
                1,
                worker.getResult().getTotalLogs()
        );
    }

    @Test
    void shouldTerminateAfterJoining()
            throws InterruptedException {

        AnalysisThread worker = createWorker();

        worker.start();
        worker.join();

        assertEquals(
                Thread.State.TERMINATED,
                worker.getState()
        );

        assertFalse(worker.isAlive());
    }

    @Test
    void shouldHaveMeaningfulThreadName() {

        assertEquals(
                "dsla-thread-0",
                createWorker().getName()
        );
    }

    @Test
    void shouldRejectRestartingThread()
            throws InterruptedException {

        AnalysisThread worker = createWorker();

        worker.start();
        worker.join();

        assertThrows(
                IllegalThreadStateException.class,
                worker::start
        );
    }
}
