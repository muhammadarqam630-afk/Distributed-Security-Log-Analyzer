package com.dsla.distributed.scheduler;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.model.LogEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class TaskResultLedgerTest {
    private List<DistributedTask> tasks() {
        return TaskPartitioner.partition(List.of(
                new LogEntry("2026-12-07 10:00:00", "ip", "admin", "FAILED"),
                new LogEntry("2026-12-07 10:00:01", "ip", "admin", "FAILED")),
                1, ProcessingMode.SEQUENTIAL, 1, 16, 5);
    }
    private TaskResponse success(DistributedTask task, String worker) {
        return TaskResponse.success(task, worker,
                new PartialStatistics(1, 0, 1, 0, Map.of("ip", 1), Map.of("admin", 1)), 100);
    }
    @Test void acceptsValidResult() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        assertTrue(ledger.accept(success(tasks.get(0), "a"), "a"));
        assertEquals(1, ledger.acceptedCount());
    }
    @Test void ignoresIdenticalDuplicateFromSameWorker() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        var response = success(tasks.get(0), "a");
        assertTrue(ledger.accept(response, "a"));
        assertFalse(ledger.accept(response, "a"));
        assertEquals(1, ledger.acceptedCount());
        assertEquals(1L, ledger.duplicateResponses());
    }
    @Test void ignoresConsistentDuplicateFromAlternateWorker() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        ledger.accept(success(tasks.get(0), "a"), "a");
        assertFalse(ledger.accept(success(tasks.get(0), "b"), "b"));
        ledger.accept(success(tasks.get(1), "b"), "b");
        assertEquals("a", ledger.finish().get(0).workerId());
    }
    @Test void rejectsConflictingDuplicate() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        ledger.accept(success(tasks.get(0), "a"), "a");
        var wrong = TaskResponse.success(tasks.get(0), "b",
                new PartialStatistics(1, 1, 0, 0, Map.of(), Map.of()), 100);
        assertThrows(IllegalStateException.class, () -> ledger.accept(wrong, "b"));
        assertEquals(1, ledger.acceptedCount());
    }
    @Test void rejectsUnknownTask() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        var t = tasks.get(0);
        var unknown = new DistributedTask(UUID.randomUUID(), t.startIndex(), t.mode(),
                t.parallelism(), t.taskThreshold(), t.failureThreshold(), t.records());
        assertThrows(IllegalArgumentException.class, () -> ledger.accept(success(unknown, "a"), "a"));
        assertEquals(0, ledger.acceptedCount());
    }
    @Test void rejectsWrongRange() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        var t = tasks.get(0);
        var wrong = new DistributedTask(t.taskId(), 3, t.mode(), t.parallelism(),
                t.taskThreshold(), t.failureThreshold(), t.records());
        assertThrows(IllegalArgumentException.class, () -> ledger.accept(success(wrong, "a"), "a"));
    }
    @Test void rejectsWrongWorker() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        assertThrows(IllegalArgumentException.class,
                () -> ledger.accept(success(tasks.get(0), "b"), "a"));
    }
    @Test void rejectsFailedResponse() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        var failed = TaskResponse.failure(tasks.get(0), "a", "test failure", 100);
        assertThrows(IllegalArgumentException.class, () -> ledger.accept(failed, "a"));
        assertEquals(0, ledger.acceptedCount());
    }
    @Test void finishRequiresCompleteCoverage() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        ledger.accept(success(tasks.get(0), "a"), "a");
        assertThrows(IllegalStateException.class, ledger::finish);
        assertThrows(IllegalArgumentException.class, () -> new TaskResultLedger(tasks, 3));
    }
    @Test void returnsOrderedImmutableResults() {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        ledger.accept(success(tasks.get(1), "b"), "b");
        ledger.accept(success(tasks.get(0), "a"), "a");
        var result = ledger.finish();
        assertEquals(tasks.get(0).taskId(), result.get(0).taskId());
        assertEquals(tasks.get(1).taskId(), result.get(1).taskId());
        assertThrows(UnsupportedOperationException.class, result::clear);
    }
    @Test void onlyOneConcurrentDuplicateIsAccepted() throws Exception {
        var tasks = tasks(); var ledger = new TaskResultLedger(tasks, 2);
        var pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            var response = success(tasks.get(0), "a");
            for (int i = 0; i < 32; i++) results.add(pool.submit(() -> ledger.accept(response, "a")));
            int accepted = 0;
            for (var result : results) if (result.get(3, TimeUnit.SECONDS)) accepted++;
            assertEquals(1, accepted);
            assertEquals(31L, ledger.duplicateResponses());
            assertEquals(1, ledger.acceptedCount());
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(3, TimeUnit.SECONDS));
        }
    }
    @Test void emptyScheduleFinishesWithoutResults() {
        assertTrue(new TaskResultLedger(List.of(), 0).finish().isEmpty());
    }
}
