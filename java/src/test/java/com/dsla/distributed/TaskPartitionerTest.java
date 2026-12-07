
package com.dsla.distributed;

import com.dsla.distributed.model.*;
import com.dsla.distributed.scheduler.TaskPartitioner;
import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TaskPartitionerTest {

    private List<LogEntry> logs(int count) {

        List<LogEntry> logs =
                new ArrayList<>();

        for (int i = 0; i < count; i++) {

            logs.add(
                    new LogEntry(
                            "2026-12-07 10:00:00",
                            "192.168.1.10",
                            "user-" + i,
                            i % 2 == 0
                                    ? "FAILED"
                                    : "SUCCESS"
                    )
            );
        }

        return logs;
    }

    private List<DistributedTask> partition(
            int records,
            int size) {

        return TaskPartitioner.partition(
                logs(records),
                size,
                ProcessingMode.FORK_JOIN,
                4,
                16,
                5
        );
    }

    @Test
    void partitionsEvenlyDivisibleDataset() {

        var tasks = partition(100, 25);

        assertEquals(4, tasks.size());

        for (int i = 0; i < 4; i++) {

            assertEquals(
                    25,
                    tasks.get(i).recordCount()
            );

            assertEquals(
                    i * 25,
                    tasks.get(i).startIndex()
            );
        }
    }

    @Test
    void preservesFinalSmallerPartition() {

        var tasks = partition(112, 30);

        assertEquals(4, tasks.size());

        assertEquals(
                22,
                tasks.get(3).recordCount()
        );

        assertEquals(
                90,
                tasks.get(3).startIndex()
        );

        assertEquals(
                112,
                tasks.get(3).endExclusive()
        );
    }

    @Test
    void emptyDatasetProducesNoTasks() {

        assertTrue(
                partition(0, 10).isEmpty()
        );
    }

    @Test
    void supportsSingleRecordDataset() {

        var tasks = partition(1, 100);

        assertEquals(1, tasks.size());

        assertEquals(
                1,
                tasks.get(0).recordCount()
        );
    }

    @Test
    void supportsOneRecordPerTask() {

        var tasks = partition(100, 1);

        assertEquals(100, tasks.size());

        assertTrue(
                tasks.stream()
                     .allMatch(
                             t -> t.recordCount() == 1
                     )
        );
    }

    @Test
    void supportsMaximumPartitionSize() {

        var tasks = partition(4097, 4096);

        assertEquals(2, tasks.size());

        assertEquals(
                4096,
                tasks.get(0).recordCount()
        );

        assertEquals(
                1,
                tasks.get(1).recordCount()
        );
    }

    @Test
    void createsUniqueTaskIdentifiers() {

        var tasks = partition(1000, 7);

        Set<UUID> identifiers =
                new HashSet<>();

        for (var task : tasks) {

            assertTrue(
                    identifiers.add(
                            task.taskId()
                    )
            );
        }

        assertEquals(
                tasks.size(),
                identifiers.size()
        );
    }

    @Test
    void preservesInputOrderAndContent() {

        var original = logs(112);

        var tasks = TaskPartitioner.partition(
                original,
                16,
                ProcessingMode.SEQUENTIAL,
                1, 16, 5
        );

        int index = 0;

        for (var task : tasks) {

            for (var record : task.records()) {

                assertEquals(
                        NetworkLogRecord.fromLogEntry(
                                original.get(index++)
                        ),
                        record
                );
            }
        }

        assertEquals(
                original.size(),
                index
        );
    }

    @Test
    void preservesNullAndMalformedRecords() {

        List<LogEntry> input =
                new ArrayList<>();

        input.add(null);

        input.add(
                new LogEntry(
                        "bad-date",
                        null,
                        "",
                        "UNKNOWN"
                )
        );

        var tasks = TaskPartitioner.partition(
                input,
                1,
                ProcessingMode.SEQUENTIAL,
                1, 16, 5
        );

        assertFalse(
                tasks.get(0)
                     .records().get(0)
                     .present()
        );

        var invalid =
                tasks.get(1)
                     .records().get(0);

        assertTrue(invalid.present());

        assertEquals(
                "bad-date",
                invalid.timestamp()
        );

        assertNull(invalid.ipAddress());

        assertEquals(
                "UNKNOWN",
                invalid.status()
        );
    }

    @Test
    void preservesAllProcessingConfiguration() {

        for (ProcessingMode mode
                : ProcessingMode.values()) {

            var tasks = TaskPartitioner.partition(
                    logs(10),
                    3,
                    mode,
                    4, 32, 7
            );

            for (var task : tasks) {

                assertEquals(
                        mode,
                        task.mode()
                );

                assertEquals(
                        4,
                        task.parallelism()
                );

                assertEquals(
                        32,
                        task.taskThreshold()
                );

                assertEquals(
                        7,
                        task.failureThreshold()
                );
            }
        }
    }

    @Test
    void rejectsInvalidConfigurationEvenWhenEmpty() {

        for (int size :
                new int[]{-1, 0, 4097}) {

            assertThrows(
                    IllegalArgumentException.class,

                    () -> partition(0, size)
            );
        }

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.partition(
                        List.of(),
                        1,
                        ProcessingMode.SEQUENTIAL,
                        0, 16, 5
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.partition(
                        List.of(),
                        1,
                        ProcessingMode.SEQUENTIAL,
                        1, 0, 5
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.partition(
                        List.of(),
                        1,
                        ProcessingMode.SEQUENTIAL,
                        1, 16, 0
                )
        );
    }

    @Test
    void verifiesCompleteCoverage() {

        var tasks = partition(1000, 128);

        assertDoesNotThrow(
                () -> TaskPartitioner.verifyCoverage(
                        tasks,
                        1000
                )
        );

        assertEquals(
                1000,

                tasks.stream()
                     .mapToInt(
                             DistributedTask::recordCount
                     )
                     .sum()
        );
    }

    @Test
    void rejectsMissingPartitions() {

        var tasks = new ArrayList<>(
                partition(100, 25)
        );

        tasks.remove(1);

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.verifyCoverage(
                        tasks,
                        100
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.verifyCoverage(
                        partition(75, 25),
                        100
                )
        );
    }

   
    @Test
    void rejectsDuplicateIdentifiersAndOverlaps() {

        var duplicateTasks = new ArrayList<>(
                partition(100, 25)
        );

        duplicateTasks.set(
                1,
                duplicateTasks.get(0)
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.verifyCoverage(
                        duplicateTasks,
                        100
                )
        );

        var original = partition(100, 25);

        var second = original.get(1);

        var overlapping = new DistributedTask(
                UUID.randomUUID(),
                20,
                second.mode(),
                second.parallelism(),
                second.taskThreshold(),
                second.failureThreshold(),
                second.records()
        );

        var overlappingTasks =
                new ArrayList<>(original);

        overlappingTasks.set(
                1,
                overlapping
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.verifyCoverage(
                        overlappingTasks,
                        100
                )
        );
    }

    @Test
    void rejectsOutOfOrderAndExcessCoverage() {

        var tasks = new ArrayList<>(
                partition(100, 25)
        );

        java.util.Collections.swap(
                tasks, 0, 1
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.verifyCoverage(
                        tasks,
                        100
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.verifyCoverage(
                        partition(100, 25),
                        90
                )
        );
    }

    @Test
    void returnsImmutableTasksAndRecords() {

        var source = logs(10);

        var tasks = TaskPartitioner.partition(
                source,
                5,
                ProcessingMode.SEQUENTIAL,
                1, 16, 5
        );

        source.clear();

        assertEquals(
                2,
                tasks.size()
        );

        assertEquals(
                5,
                tasks.get(0).recordCount()
        );

        assertThrows(
                UnsupportedOperationException.class,

                () -> tasks.clear()
        );

        assertThrows(
                UnsupportedOperationException.class,

                () -> tasks.get(0)
                           .records()
                           .clear()
        );
    }

    @Test
    void supportsOneHundredThousandRecords() {

        var tasks = partition(
                100000,
                1024
        );

        assertEquals(
                98,
                tasks.size()
        );

        assertEquals(
                672,
                tasks.get(97).recordCount()
        );

        TaskPartitioner.verifyCoverage(
                tasks,
                100000
        );
    }

    @Test
    void rejectsOversizedNetworkFields() {

        var input = List.of(
                new LogEntry(
                        "2026-12-07 10:00:00",
                        "192.168.1.10",
                        "a".repeat(257),
                        "FAILED"
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskPartitioner.partition(
                        input,
                        1,
                        ProcessingMode.SEQUENTIAL,
                        1, 16, 5
                )
        );
    }
}
