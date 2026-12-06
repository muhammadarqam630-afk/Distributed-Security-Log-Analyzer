
package com.dsla.forkjoin;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ForkJoinTaskStatisticsTest {

    @Test
    void shouldStartWithZeroStatistics() {

        var snapshot =
                new ForkJoinTaskStatistics().snapshot();

        assertEquals(0, snapshot.totalTasks());
        assertEquals(0, snapshot.leafTasks());
        assertEquals(0, snapshot.processedRecords());
        assertEquals(0, snapshot.maximumDepth());
        assertTrue(snapshot.isConsistent());
    }

    @Test
    void shouldTrackMaximumDepth() {

        var stats = new ForkJoinTaskStatistics();

        stats.recordTask(0);
        stats.recordTask(3);
        stats.recordTask(1);

        assertEquals(
                3,
                stats.snapshot().maximumDepth()
        );
    }

    @Test
    void shouldTrackLeafSizes() {

        var stats = new ForkJoinTaskStatistics();

        stats.recordLeaf(10);
        stats.recordLeaf(20);
        stats.recordLeaf(5);

        var result = stats.snapshot();

        assertEquals(5, result.minimumLeafSize());
        assertEquals(20, result.maximumLeafSize());

        assertEquals(
                35.0 / 3,
                result.averageLeafSize(),
                0.0001
        );
    }

    @Test
    void shouldTrackBinaryTaskTree() {

        var stats = new ForkJoinTaskStatistics();

        stats.recordTask(0);
        stats.recordSplit();

        stats.recordTask(1);
        stats.recordLeaf(56);

        stats.recordTask(1);
        stats.recordLeaf(56);

        var snapshot = stats.snapshot();

        assertEquals(3, snapshot.totalTasks());
        assertEquals(2, snapshot.leafTasks());
        assertEquals(1, snapshot.splitTasks());
        assertEquals(112, snapshot.processedRecords());

        assertTrue(snapshot.isConsistent());
    }

    @Test
    void shouldRejectNegativeDepth() {

        var stats = new ForkJoinTaskStatistics();

        assertThrows(
                IllegalArgumentException.class,
                () -> stats.recordTask(-1)
        );
    }

    @Test
    void shouldRejectNegativeRecordCount() {

        var stats = new ForkJoinTaskStatistics();

        assertThrows(
                IllegalArgumentException.class,
                () -> stats.recordLeaf(-1)
        );
    }

    @Test
    void shouldProtectSnapshotMaps() {

        var stats = new ForkJoinTaskStatistics();

        stats.recordTask(0);
        stats.recordLeaf(10);

        var snapshot = stats.snapshot();

        assertThrows(
                UnsupportedOperationException.class,
                () -> snapshot.recordsByWorker()
                        .put("fake-worker", 100L)
        );
    }

    @Test
    void shouldCountConcurrentWorkerActivity()
            throws InterruptedException {

        var stats = new ForkJoinTaskStatistics();

        List<Thread> threads =
                new ArrayList<>();

        for (int i = 0; i < 4; i++) {

            Thread worker = new Thread(() -> {

                for (int j = 0; j < 1000; j++) {

                    stats.recordTask(1);
                    stats.recordLeaf(10);
                }

            }, "test-worker-" + i);

            threads.add(worker);
            worker.start();
        }

        for (Thread worker : threads) {

            worker.join();
        }

        var snapshot = stats.snapshot();

        assertEquals(4000, snapshot.totalTasks());
        assertEquals(4000, snapshot.leafTasks());
        assertEquals(40000, snapshot.processedRecords());

        assertEquals(
                4,
                snapshot.participatingWorkers()
        );

        // Independent counter updates are not
        // a single binary decomposition tree.
        assertFalse(snapshot.isConsistent());
    }
}
