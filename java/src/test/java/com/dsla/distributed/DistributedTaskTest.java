
package com.dsla.distributed;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.ProcessingMode;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DistributedTaskTest {

    private NetworkLogRecord record() {

        return NetworkLogRecord.of(
                "2026-12-07 09:00:00",
                "192.168.1.10",
                "admin",
                "FAILED"
        );
    }

    private DistributedTask task(
            int start,
            int parallelism,
            int threshold,
            int failureThreshold,
            List<NetworkLogRecord> records) {

        return new DistributedTask(
                UUID.randomUUID(),
                start,
                ProcessingMode.FORK_JOIN,
                parallelism,
                threshold,
                failureThreshold,
                records
        );
    }

    @Test
    void calculatesOriginalRange() {

        var task = task(
                100, 4, 16, 5,
                List.of(record(), record())
        );

        assertEquals(100, task.startIndex());

        assertEquals(2, task.recordCount());

        assertEquals(102, task.endExclusive());
    }

    @Test
    void preservesUniqueTaskIdentity() {

        UUID id = UUID.randomUUID();

        var task = new DistributedTask(
                id,
                0,
                ProcessingMode.SEQUENTIAL,
                1,
                16,
                5,
                List.of(record())
        );

        assertEquals(id, task.taskId());
    }

    @Test
    void protectsInputRecords() {

        var records =
                new ArrayList<>(
                        List.of(record())
                );

        var task = task(
                0, 4, 16, 5, records
        );

        records.clear();

        assertEquals(1, task.recordCount());

        assertThrows(
                UnsupportedOperationException.class,
                () -> task.records().clear()
        );
    }

    @Test
    void rejectsNegativeStart() {

        assertThrows(
                IllegalArgumentException.class,
                () -> task(
                        -1, 4, 16, 5,
                        List.of(record())
                )
        );
    }

    @Test
    void rejectsEmptyPartition() {

        assertThrows(
                IllegalArgumentException.class,
                () -> task(
                        0, 4, 16, 5,
                        List.of()
                )
        );
    }

    @Test
    void acceptsMaximumPartitionSize() {

        var task = task(
                0, 4, 16, 5,
                Collections.nCopies(
                        4096, record()
                )
        );

        assertEquals(
                4096,
                task.recordCount()
        );
    }

    @Test
    void rejectsOversizedPartition() {

        assertThrows(
                IllegalArgumentException.class,
                () -> task(
                        0, 4, 16, 5,
                        Collections.nCopies(
                                4097, record()
                        )
                )
        );
    }

    @Test
    void rejectsInvalidParallelism() {

        for (int p : new int[]{0, -1, 33}) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> task(
                            0, p, 16, 5,
                            List.of(record())
                    )
            );
        }
    }

    @Test
    void rejectsInvalidThresholds() {

        assertThrows(
                IllegalArgumentException.class,
                () -> task(
                        0, 4, 0, 5,
                        List.of(record())
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> task(
                        0, 4, 16, 0,
                        List.of(record())
                )
        );
    }

    @Test
    void rejectsRangeOverflow() {

        assertThrows(
                ArithmeticException.class,
                () -> task(
                        Integer.MAX_VALUE,
                        4, 16, 5,
                        List.of(record())
                )
        );
    }
}
