package com.dsla.distributed.scheduler;

import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.distributed.worker.WorkerAnalyzer;
import com.dsla.model.LogEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskCheckpointStoreTest {
    @TempDir
    Path directory;

    @Test
    void roundTripsOnlyForTheSameTaskInput() throws Exception {
        var job = UUID.randomUUID();
        var task = task(job, "alice");
        var changed = task(job, "bob");
        assertEquals(task.taskId(), changed.taskId());
        var store = new TaskCheckpointStore(directory);
        assertTrue(store.load(task).isEmpty());
        var response = TaskResponse.success(task, "worker", new WorkerAnalyzer().analyze(task), 1);
        store.save(task, response);

        assertEquals(response, new TaskCheckpointStore(directory).load(task).orElseThrow());
        assertThrows(IOException.class, () -> store.load(changed));
    }

    @Test
    void rejectsDamagedCheckpointBytes() throws Exception {
        var task = task(UUID.randomUUID(), "alice");
        var store = new TaskCheckpointStore(directory);
        var response = TaskResponse.success(task, "worker", new WorkerAnalyzer().analyze(task), 1);
        store.save(task, response);
        var path = directory.resolve(task.taskId() + ".bin");
        byte[] bytes = Files.readAllBytes(path);
        bytes[bytes.length - 1] ^= 1;
        Files.write(path, bytes);

        assertThrows(IOException.class, () -> store.load(task));
    }

    @Test
    void excludesConcurrentCoordinatorsAndAllowsACompletedRunToBeReopened() throws Exception {
        var first = new TaskCheckpointStore(directory);
        var second = new TaskCheckpointStore(directory);
        try (var lock = first.lockRun()) {
            assertThrows(IOException.class, second::lockRun);
        }
        try (var lock = second.lockRun()) {
            assertThrows(IOException.class, first::lockRun);
        }
    }

    private static com.dsla.distributed.model.DistributedTask task(UUID job, String account) {
        var input = List.of(new LogEntry("2026-01-01 10:00:00", "192.0.2.1", account, "FAILED"));
        return TaskPartitioner.partitionForJob(input, 1, ProcessingMode.SEQUENTIAL, 1, 1, 5, job).get(0);
    }
}
