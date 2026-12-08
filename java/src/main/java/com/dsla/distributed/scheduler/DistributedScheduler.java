package com.dsla.distributed.scheduler;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.protocol.ProtocolException;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** One bounded scheduling operation at a time per instance. All state is run-local. */
public final class DistributedScheduler {
    @FunctionalInterface
    public interface TaskTransport {
        TaskResponse exchange(WorkerEndpoint worker, DistributedTask task)
                throws IOException, InterruptedException;
    }

    private final WorkerRegistry registry;
    private final TaskTransport transport;
    private final int maxConcurrentTasks;
    private final RetryPolicy retryPolicy;
    private final Map<UUID, String> preferredWorkers;
    private final Set<UUID> replayForAudit;
    private final java.util.concurrent.atomic.AtomicBoolean running =
            new java.util.concurrent.atomic.AtomicBoolean();

    public DistributedScheduler(WorkerRegistry registry, WorkerClient client,
                                int maxConcurrentTasks, RetryPolicy retryPolicy) {
        this(registry, Objects.requireNonNull(client)::exchange, maxConcurrentTasks, retryPolicy);
    }

    /** Injection point for deterministic transport tests. */
    public DistributedScheduler(WorkerRegistry registry, TaskTransport transport,
                                int maxConcurrentTasks, RetryPolicy retryPolicy) {
        this(registry, transport, maxConcurrentTasks, retryPolicy, Map.of(), Set.of());
    }

    /** Optional placement hints and explicit acceptance-boundary duplicate replay for validation. */
    public DistributedScheduler(WorkerRegistry registry, TaskTransport transport,
                                int maxConcurrentTasks, RetryPolicy retryPolicy,
                                Map<UUID,String> preferredWorkers, Set<UUID> replayForAudit) {
        this.registry = Objects.requireNonNull(registry);
        this.preferredWorkers = Map.copyOf(preferredWorkers);
        this.replayForAudit = Set.copyOf(replayForAudit);
        for (String id : this.preferredWorkers.values()) registry.requireWorker(id);
        this.transport = Objects.requireNonNull(transport);
        this.retryPolicy = Objects.requireNonNull(retryPolicy);
        if (maxConcurrentTasks < 1 || maxConcurrentTasks > 64) {
            throw new IllegalArgumentException("maxConcurrentTasks must be 1..64");
        }
        this.maxConcurrentTasks = maxConcurrentTasks;
    }

    public ScheduleResult schedule(List<DistributedTask> input, int expectedRecords)
            throws IOException, InterruptedException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Scheduling interrupted before start");
        }
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("A schedule is already running on this instance");
        }
        try {
            return runSchedule(input, expectedRecords);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
        } finally {
            running.set(false);
        }
    }

    private ScheduleResult runSchedule(List<DistributedTask> input, int expectedRecords)
            throws IOException, InterruptedException {
        long started = System.nanoTime();
        List<DistributedTask> tasks = List.copyOf(input);
        TaskResultLedger ledger = new TaskResultLedger(tasks, expectedRecords);
        if (tasks.isEmpty()) return new ScheduleResult(List.of(), List.of(), 0, 0, elapsed(started));

        // Dispatch preferred workers in interleaved order, retaining original task indices.
        List<Integer> order = new ArrayList<>();
        if (preferredWorkers.isEmpty()) {
            for (int i=0;i<tasks.size();i++) order.add(i);
        } else {
            List<ArrayDeque<Integer>> queues = new ArrayList<>();
            for (int i=0;i<registry.size();i++) queues.add(new ArrayDeque<>());
            for (int i=0;i<tasks.size();i++) queues.get(initialWorker(tasks.get(i),i)).add(i);
            while (order.size()<tasks.size()) for (var queue:queues) if (!queue.isEmpty()) order.add(queue.remove());
        }
        int window = Math.min(tasks.size(), Math.min(maxConcurrentTasks, registry.size()));
        Semaphore[] permits = new Semaphore[registry.size()];
        for (int i = 0; i < permits.length; i++) permits[i] = new Semaphore(1, true);
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        AtomicInteger threadIds = new AtomicInteger();
        List<TaskAttempt> telemetry = new ArrayList<>();
        Set<Future<Completion>> inFlight = new HashSet<>();
        ThreadPoolExecutor pool = new ThreadPoolExecutor(window, window, 0L,
                TimeUnit.MILLISECONDS, new ArrayBlockingQueue<>(window),
                work -> new Thread(work, "dsla-scheduler-" + threadIds.incrementAndGet()));
        ExecutorCompletionService<Completion> completions = new ExecutorCompletionService<>(pool);

        try (PoolScope scope = new PoolScope(pool)) {
            int next = 0;
            try {
                while (next < window) {
                    inFlight.add(submit(completions, tasks, order.get(next++), permits, active, peak));
                }
                while (!inFlight.isEmpty()) {
                    Future<Completion> done = completions.take();
                    inFlight.remove(done);
                    Completion completed;
                    try {
                        completed = done.get();
                    } catch (ExecutionException e) {
                        Throwable cause = e.getCause();
                        if (cause instanceof InterruptedException interrupted) throw interrupted;
                        if (cause instanceof IOException io) throw io;
                        if (cause instanceof RuntimeException runtime) throw runtime;
                        if (cause instanceof Error error) throw error;
                        throw new IOException("Unexpected scheduler failure", cause);
                    }
                    if (Thread.currentThread().isInterrupted()) {
                        throw new InterruptedException("Scheduling interrupted");
                    }
                    if (!ledger.accept(completed.response(), completed.workerId())) {
                        throw new IllegalStateException("Unexpected duplicate scheduler completion");
                    }
                    // Deliberate replay of a real received result, not a second wire message.
                    if (replayForAudit.contains(completed.response().taskId())
                            && ledger.accept(completed.response(), completed.workerId())) {
                        throw new IllegalStateException("Duplicate accepted");
                    }
                    telemetry.addAll(completed.attempts());
                    if (next < tasks.size()) {
                        inFlight.add(submit(completions, tasks, order.get(next++), permits, active, peak));
                    }
                }
            } finally {
                for (Future<Completion> future : inFlight) future.cancel(true);
            }
        }
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Scheduling interrupted");
        telemetry.sort(Comparator.comparingInt(TaskAttempt::taskIndex)
                .thenComparingInt(TaskAttempt::attemptNumber));
        return new ScheduleResult(ledger.finish(), telemetry, peak.get(),
                ledger.duplicateResponses(), elapsed(started));
    }

    private Future<Completion> submit(ExecutorCompletionService<Completion> completions,
            List<DistributedTask> tasks, int index, Semaphore[] permits,
            AtomicInteger active, AtomicInteger peak) {
        return completions.submit(() -> executeTask(tasks.get(index), index, permits, active, peak));
    }

    private int initialWorker(DistributedTask task, int index) {
        String preferred = preferredWorkers.get(task.taskId());
        if (preferred == null) return index % registry.size();
        return registry.endpoints().indexOf(registry.requireWorker(preferred));
    }

    private Completion executeTask(DistributedTask task, int index, Semaphore[] permits,
                                   AtomicInteger active, AtomicInteger peak)
            throws IOException, InterruptedException {
        List<TaskAttempt> attempts = new ArrayList<>();
        IOException lastCause = null;
        for (int number = 1; number <= retryPolicy.maxAttempts(); number++) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Task cancelled");
            int workerIndex = (int) (((long) initialWorker(task,index) + number - 1) % registry.size());
            WorkerEndpoint worker = registry.get(workerIndex);
            Semaphore permit = permits[workerIndex];
            permit.acquire();
            long start = System.nanoTime();
            int now = active.incrementAndGet();
            peak.accumulateAndGet(now, Math::max);
            TaskAttempt.Outcome outcome;
            TaskResponse response = null;
            try {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Task cancelled");
                response = transport.exchange(worker, task);
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Task cancelled");
                if (response == null || !response.matchesTask(task)
                        || !worker.workerId().equals(response.workerId())) {
                    throw new ProtocolException("Unexpected task response identity");
                }
                if (response.successful() && (response.statistics() == null
                        || response.statistics().totalLogs() != task.recordCount())) {
                    throw new ProtocolException("Unexpected result coverage");
                }
                outcome = response.successful() ? TaskAttempt.Outcome.SUCCESS : TaskAttempt.Outcome.REMOTE_FAILURE;
                lastCause = null;
            } catch (SocketTimeoutException e) {
                outcome = TaskAttempt.Outcome.TIMEOUT;
                lastCause = e;
            } catch (ProtocolException e) {
                outcome = TaskAttempt.Outcome.PROTOCOL_ERROR;
                lastCause = e;
            } catch (IOException e) {
                outcome = TaskAttempt.Outcome.IO_ERROR;
                lastCause = e;
            } finally {
                active.decrementAndGet();
                permit.release();
            }
            attempts.add(new TaskAttempt(task.taskId(), index, number, worker.workerId(), outcome, elapsed(start)));
            if (outcome == TaskAttempt.Outcome.SUCCESS) {
                return new Completion(response, worker.workerId(), List.copyOf(attempts));
            }
            if (number < retryPolicy.maxAttempts() && retryPolicy.retryDelayMs() > 0) {
                Thread.sleep(retryPolicy.retryDelayMs());
            }
        }
        throw new TaskExecutionException(task.taskId(), attempts, lastCause);
    }

    private static long elapsed(long start) { return Math.max(0L, System.nanoTime() - start); }

    private record Completion(TaskResponse response, String workerId, List<TaskAttempt> attempts) { }

    private static final class PoolScope implements AutoCloseable {
        private final ThreadPoolExecutor pool;
        PoolScope(ThreadPoolExecutor pool) { this.pool = pool; }
        @Override public void close() throws IOException, InterruptedException {
            pool.shutdownNow();
            long started = System.nanoTime();
            long budget = TimeUnit.SECONDS.toNanos(5);
            boolean interrupted = false;
            try {
                while (!pool.isTerminated()) {
                    long remaining = budget - (System.nanoTime() - started);
                    if (remaining <= 0) {
                        throw new IOException("Scheduler executor did not terminate within cleanup budget");
                    }
                    try {
                        pool.awaitTermination(remaining, TimeUnit.NANOSECONDS);
                    } catch (InterruptedException e) {
                        interrupted = true;
                    }
                }
                if (interrupted) throw new InterruptedException("Scheduler cleanup interrupted");
            } finally {
                if (interrupted) Thread.currentThread().interrupt();
            }
        }
    }
}
