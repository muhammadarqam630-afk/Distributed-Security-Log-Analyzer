
package com.dsla.parallel;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LogPartitionerTest {

    private List<LogEntry> createLogs(int count) {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < count; i++) {

            logs.add(new LogEntry(
                    "2026-11-25 10:00:01",
                    "192.168.1.10",
                    "user" + i,
                    "FAILED"
            ));
        }

        return logs;
    }

    @Test
    void shouldDivideEqualPartitions() {

        var partitions = LogPartitioner.partition(
                createLogs(12), 4
        );

        assertEquals(4, partitions.size());

        for (var partition : partitions) {

            assertEquals(3, partition.size());
        }
    }

    @Test
    void shouldDistributeRemainderEvenly() {

        var partitions = LogPartitioner.partition(
                createLogs(10), 3
        );

        assertEquals(4, partitions.get(0).size());

        assertEquals(3, partitions.get(1).size());

        assertEquals(3, partitions.get(2).size());
    }

    @Test
    void shouldPreserveOriginalOrder() {

        var original = createLogs(17);

        var partitions =
                LogPartitioner.partition(original, 4);

        List<LogEntry> merged = new ArrayList<>();

        for (var partition : partitions) {

            merged.addAll(partition);
        }

        assertEquals(original, merged);
    }

    @Test
    void shouldLimitThreadsToRecordCount() {

        var partitions = LogPartitioner.partition(
                createLogs(3), 10
        );

        assertEquals(3, partitions.size());
    }

    @Test
    void shouldHandleEmptyDataset() {

        assertTrue(
                LogPartitioner.partition(
                        List.of(), 4
                ).isEmpty()
        );
    }

    @Test
    void shouldRejectInvalidThreadCount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> LogPartitioner.partition(
                        createLogs(5), 0
                )
        );
    }

    @Test
    void shouldProtectPartitionContents() {

        var logs = createLogs(4);

        var partitions =
                LogPartitioner.partition(logs, 2);

        logs.clear();

        assertEquals(2, partitions.get(0).size());

        assertThrows(
                UnsupportedOperationException.class,
                () -> partitions.get(0).clear()
        );
    }
}
