package com.dsla.distributed.scheduler;

import com.dsla.distributed.model.ProcessingMode;
import com.dsla.model.LogEntry;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import java.util.Collections;
import java.util.HashSet;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TaskPartitionPropertiesTest {
    @Property(tries = 120, seed = "210101")
    void partitionsCoverEachInputIndexExactlyOnce(
            @ForAll @IntRange(min = 0, max = 512) int records,
            @ForAll @IntRange(min = 1, max = 135) int partitionSize) {
        var input = Collections.nCopies(records,
                new LogEntry("2026-12-10 00:00:00", "192.0.2.1", "alice", "FAILED"));
        var partitions = TaskPartitioner.partition(input, partitionSize, ProcessingMode.SEQUENTIAL, 1, 1, 5);
        int offset = 0;
        var ids = new HashSet<UUID>();
        for (var partition : partitions) {
            assertEquals(offset, partition.startIndex());
            assertTrue(partition.recordCount() <= partitionSize);
            assertTrue(ids.add(partition.taskId()));
            offset = partition.endExclusive();
        }
        assertEquals(records, offset);
    }
}
