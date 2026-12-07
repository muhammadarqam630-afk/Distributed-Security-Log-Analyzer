package com.dsla.distributed.scheduler;

import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.distributed.protocol.ProtocolException;
import com.dsla.model.LogEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class DistributedSchedulerTest {
    private WorkerRegistry registry() {
        return WorkerRegistry.parse("a@127.0.0.1:5001,b@127.0.0.1:5002,c@127.0.0.1:5003");
    }
    private List<DistributedTask> tasks(int n) {
        return TaskPartitioner.partition(Collections.nCopies(n,
                new LogEntry("2026-12-07 10:00:00", "ip", "admin", "FAILED")),
                1, ProcessingMode.SEQUENTIAL, 1, 16, 5);
    }
    private TaskResponse success(DistributedTask task, String worker) {
        return TaskResponse.success(task, worker,
                new PartialStatistics(1, 0, 1, 0, Map.of("ip", 1), Map.of("admin", 1)), 100);
    }
    private DistributedScheduler scheduler(DistributedScheduler.TaskTransport transport,
                                           int window, int attempts) {
        return new DistributedScheduler(registry(), transport, window, new RetryPolicy(attempts, 0));
    }
    @Test void healthyScheduleAcceptsAllTasksInOriginalOrder() throws Exception {
        var tasks = tasks(9);
        var result = scheduler((w,t) -> success(t,w.workerId()), 3, 3).schedule(tasks, 9);
        assertEquals(tasks.stream().map(DistributedTask::taskId).toList(),
                result.responses().stream().map(TaskResponse::taskId).toList());
        assertEquals(9, result.attempts().size());
        assertEquals(0L, result.retryAttempts());
        assertEquals(0L, result.duplicateResponses());
        assertEquals(3, result.successfulWorkers().size());
    }
    @Test void provesConcurrentExecutionWithLatch() throws Exception {
        CountDownLatch entered = new CountDownLatch(2);
        var result = scheduler((w,t) -> {
            entered.countDown();
            if (!entered.await(4, TimeUnit.SECONDS)) throw new IOException("No concurrent exchange");
            return success(t,w.workerId());
        }, 2, 1).schedule(tasks(2), 2);
        assertEquals(2, result.peakConcurrentExchanges());
    }
    @Test void globalConcurrencyRemainsBounded() throws Exception {
        var result = scheduler((w,t) -> {
            Thread.sleep(15); return success(t,w.workerId());
        }, 2, 1).schedule(tasks(20), 20);
        assertTrue(result.peakConcurrentExchanges() <= 2);
        assertEquals(20, result.responses().size());
    }
    @Test void sameWorkerNeverHasTwoSimultaneousExchanges() throws Exception {
        var active = new java.util.concurrent.ConcurrentHashMap<String, AtomicInteger>();
        var violation = new AtomicInteger();
        var result = scheduler((w,t) -> {
            var count = active.computeIfAbsent(w.workerId(), k -> new AtomicInteger());
            if (count.incrementAndGet() > 1) violation.incrementAndGet();
            try {
                Thread.sleep(10);
                if (w.workerId().equals("a")) throw new IOException("offline");
                return success(t,w.workerId());
            } finally { count.decrementAndGet(); }
        }, 8, 3).schedule(tasks(18), 18);
        assertEquals(0, violation.get());
        assertTrue(result.peakConcurrentExchanges() <= 3);
        assertEquals(18, result.responses().size());
    }
    @Test void unavailableWorkerReassignsSameTaskObjectAndUuid() throws Exception {
        var input = tasks(1);
        var result = scheduler((w,t) -> {
            assertSame(input.get(0), t);
            if (w.workerId().equals("a")) throw new IOException("offline");
            return success(t,w.workerId());
        }, 1, 3).schedule(input, 1);
        assertEquals(List.of("a", "b"), result.attempts().stream().map(TaskAttempt::workerId).toList());
        assertEquals(1L, result.retryAttempts());
        assertEquals(1L, result.reassignments());
        assertEquals(1L, result.failedAttempts());
        assertEquals(input.get(0).taskId(), result.responses().get(0).taskId());
    }
    @Test void timeoutIsClassifiedAndRetried() throws Exception {
        var result = scheduler((w,t) -> {
            if (w.workerId().equals("a")) throw new SocketTimeoutException("simulated");
            return success(t,w.workerId());
        }, 1, 2).schedule(tasks(1), 1);
        assertEquals(TaskAttempt.Outcome.TIMEOUT, result.attempts().get(0).outcome());
    }
    @Test void protocolErrorIsClassifiedAndRetried() throws Exception {
        var result = scheduler((w,t) -> {
            if (w.workerId().equals("a")) throw new ProtocolException("simulated");
            return success(t,w.workerId());
        }, 1, 2).schedule(tasks(1), 1);
        assertEquals(TaskAttempt.Outcome.PROTOCOL_ERROR, result.attempts().get(0).outcome());
    }
    @Test void explicitRemoteFailureIsRetried() throws Exception {
        var result = scheduler((w,t) -> w.workerId().equals("a")
                ? TaskResponse.failure(t, w.workerId(), "test rejection", 100)
                : success(t,w.workerId()), 1, 2).schedule(tasks(1), 1);
        assertEquals(TaskAttempt.Outcome.REMOTE_FAILURE, result.attempts().get(0).outcome());
    }
    @Test void wrongIdentityIsRejectedBeforeRetry() throws Exception {
        var result = scheduler((w,t) -> success(t, w.workerId().equals("a") ? "wrong" : w.workerId()),
                1, 2).schedule(tasks(1), 1);
        assertEquals(TaskAttempt.Outcome.PROTOCOL_ERROR, result.attempts().get(0).outcome());
        assertEquals("b", result.responses().get(0).workerId());
    }
    @Test void exhaustionIsExplicitAndBounded() {
        AtomicInteger calls = new AtomicInteger();
        var input = tasks(1);
        var scheduler = scheduler((w,t) -> { calls.incrementAndGet(); throw new IOException("offline"); }, 1, 3);
        var error = assertThrows(TaskExecutionException.class, () -> scheduler.schedule(input, 1));
        assertEquals(3, calls.get());
        assertEquals(3, error.attempts().size());
        assertEquals(input.get(0).taskId(), error.taskId());
        assertEquals(List.of("a","b","c"), error.attempts().stream().map(TaskAttempt::workerId).toList());
    }
    @Test void singleWorkerCanRetryWithoutReassignment() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        var scheduler = new DistributedScheduler(WorkerRegistry.parse("a@127.0.0.1:5001"),
                (w,t) -> { if (calls.incrementAndGet() == 1) throw new IOException("transient");
                    return success(t,w.workerId()); }, 3, new RetryPolicy(2, 0));
        var result = scheduler.schedule(tasks(1), 1);
        assertEquals(1L, result.retryAttempts()); assertEquals(0L, result.reassignments());
    }
    @Test void doesNotRetryProgrammingErrors() {
        AtomicInteger calls = new AtomicInteger();
        var scheduler = scheduler((w,t) -> { calls.incrementAndGet(); throw new IllegalArgumentException("bad local input"); }, 1, 3);
        assertThrows(IllegalArgumentException.class, () -> scheduler.schedule(tasks(1), 1));
        assertEquals(1, calls.get());
    }
    @Test void validatesCoverageBeforeAnyExchange() {
        var scheduler = scheduler((w,t) -> { fail("Must not communicate"); return null; }, 1, 3);
        assertThrows(IllegalArgumentException.class, () -> scheduler.schedule(tasks(1), 2));
    }
    @Test void emptyScheduleUsesNoWorkers() throws Exception {
        var result = scheduler((w,t) -> { fail("Must not communicate"); return null; }, 1, 3).schedule(List.of(), 0);
        assertTrue(result.responses().isEmpty()); assertEquals(0, result.peakConcurrentExchanges());
    }
    @Test void canReuseSchedulerWithoutStaleResults() throws Exception {
        var scheduler = scheduler((w,t) -> success(t,w.workerId()), 2, 1);
        var input = tasks(3);
        assertEquals(3, scheduler.schedule(input, 3).responses().size());
        assertEquals(3, scheduler.schedule(input, 3).responses().size());
    }
    @Test void callerInterruptionCancelsActiveTasks() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch stopped = new CountDownLatch(1);
        var scheduler = scheduler((w,t) -> {
            started.countDown();
            try { Thread.sleep(10000); return success(t,w.workerId()); }
            finally { stopped.countDown(); }
        }, 1, 3);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicReference<Boolean> interrupted = new AtomicReference<>(false);
        Thread caller = new Thread(() -> {
            try { scheduler.schedule(tasks(1), 1); }
            catch (Throwable e) { failure.set(e); interrupted.set(Thread.currentThread().isInterrupted()); }
        });
        caller.setDaemon(true);
        caller.start();
        try {
            assertTrue(started.await(4, TimeUnit.SECONDS));
            caller.interrupt();
            caller.join(6000);
            assertFalse(caller.isAlive());
            assertInstanceOf(InterruptedException.class, failure.get());
            assertTrue(interrupted.get());
            assertTrue(stopped.await(1, TimeUnit.SECONDS));
        } finally { caller.interrupt(); caller.join(2000); }
    }
    @Test void rejectsInvalidConcurrency() {
        assertThrows(IllegalArgumentException.class, () -> scheduler((w,t) -> success(t,w.workerId()), 0, 1));
        assertThrows(IllegalArgumentException.class, () -> scheduler((w,t) -> success(t,w.workerId()), 65, 1));
    }
}
