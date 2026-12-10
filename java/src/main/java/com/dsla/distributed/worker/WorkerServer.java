
package com.dsla.distributed.worker;

import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.distributed.security.TlsTransport;
import com.dsla.distributed.security.SecurityAudit;

import java.io.IOException;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;

import java.util.Objects;
import java.util.Set;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class WorkerServer
        implements AutoCloseable {

    private final String workerId;
    private final InetAddress bindAddress;
    private final int requestedPort;

    private final int handlerCount;
    private final int queueCapacity;

    private final int connectionDeadlineMs;
    private final int shutdownGraceMs;

    private final WorkerRequestHandler handler;
    private final TlsTransport tls;
    private final ConnectionQuota peerQuota;
    private final SecurityAudit audit;

    private final AtomicBoolean running =
            new AtomicBoolean(false);

    private final Set<Socket> openSockets =
            ConcurrentHashMap.newKeySet();

    private final AtomicLong accepted =
            new AtomicLong();

    private final AtomicLong successful =
            new AtomicLong();

    private final AtomicLong failed =
            new AtomicLong();

    private final AtomicLong rejected =
            new AtomicLong();

    private final AtomicLong protocolRejected =
            new AtomicLong();

    private final AtomicLong readTimeouts =
            new AtomicLong();

    private final AtomicLong deadlineClosures =
            new AtomicLong();

    private final AtomicInteger activeHandlers =
            new AtomicInteger();

    private final AtomicInteger peakHandlers =
            new AtomicInteger();

    private volatile ServerSocket serverSocket;

    private volatile Thread acceptThread;

    private volatile ThreadPoolExecutor handlers;

    private volatile ScheduledThreadPoolExecutor deadlines;

    private volatile IOException acceptFailure;

    private boolean started;
    private boolean closed;

    public WorkerServer(
            String workerId,
            InetAddress bindAddress,
            int port,
            int handlerCount,
            int queueCapacity,
            int maxParallelism,
            int readTimeoutMs,
            int connectionDeadlineMs,
            int shutdownGraceMs) {
        this(workerId, bindAddress, port, handlerCount, queueCapacity, maxParallelism, readTimeoutMs,
                connectionDeadlineMs, shutdownGraceMs, null);
    }

    public WorkerServer(String workerId, InetAddress bindAddress, int port, int handlerCount,
                        int queueCapacity, int maxParallelism, int readTimeoutMs, int connectionDeadlineMs,
                        int shutdownGraceMs, TlsTransport tls) {
        this(workerId, bindAddress, port, handlerCount, queueCapacity, maxParallelism, readTimeoutMs,
                connectionDeadlineMs, shutdownGraceMs, tls, handlerCount + queueCapacity + 1);
    }

    public WorkerServer(String workerId, InetAddress bindAddress, int port, int handlerCount,
                        int queueCapacity, int maxParallelism, int readTimeoutMs, int connectionDeadlineMs,
                        int shutdownGraceMs, TlsTransport tls, int perAddressLimit) {
        this.workerId = Objects.requireNonNull(
                workerId
        );
        audit = new SecurityAudit(workerId);

        this.bindAddress = Objects.requireNonNull(
                bindAddress
        );

        if (bindAddress.isAnyLocalAddress()) {

            throw new IllegalArgumentException(
                    "Use an explicit bind address"
            );
        }

        if (port < 0 || port > 65535) {

            throw new IllegalArgumentException(
                    "Invalid worker port"
            );
        }

        if (handlerCount < 1
                || handlerCount > 16) {

            throw new IllegalArgumentException(
                    "Handler count must be between 1 and 16"
            );
        }

        if (queueCapacity < 1
                || queueCapacity > 64) {

            throw new IllegalArgumentException(
                    "Queue capacity must be between 1 and 64"
            );
        }

        if (maxParallelism < 1
                || maxParallelism
                   > ProtocolConstants.MAX_PARALLELISM
                || (long) handlerCount
                   * maxParallelism > 64) {

            throw new IllegalArgumentException(
                    "Worker processing concurrency exceeds limit"
            );
        }

        if (readTimeoutMs < 1
                || connectionDeadlineMs < readTimeoutMs
                || shutdownGraceMs < 1
                || connectionDeadlineMs > 300000
                || shutdownGraceMs > 60000) {

            throw new IllegalArgumentException(
                    "Invalid worker timeout configuration"
            );
        }

        this.requestedPort = port;
        this.tls = tls;
        if (perAddressLimit > handlerCount + queueCapacity + 1) {
            throw new IllegalArgumentException("Per-address limit exceeds worker connection capacity");
        }
        this.peerQuota = new ConnectionQuota(perAddressLimit);

        this.handlerCount = handlerCount;

        this.queueCapacity = queueCapacity;

        this.connectionDeadlineMs =
                connectionDeadlineMs;

        this.shutdownGraceMs =
                shutdownGraceMs;

        this.handler =
                new WorkerRequestHandler(
                        workerId,
                        new WorkerAnalyzer(
                                maxParallelism
                        ),
                        readTimeoutMs
                );
    }

    // ==============================
    // SERVER STARTUP
    // ==============================

    public synchronized void start()
            throws IOException {

        if (started || closed) {

            throw new IllegalStateException(
                    "WorkerServer instances are single-use"
            );
        }

        ServerSocket listener = tls == null ? new ServerSocket() : tls.listener();

        try {

            listener.bind(
                    new InetSocketAddress(
                            bindAddress,
                            requestedPort
                    ),
                    handlerCount + queueCapacity
            );

            serverSocket = listener;

            AtomicInteger threadNumber =
                    new AtomicInteger();

            handlers = new ThreadPoolExecutor(
                    handlerCount,
                    handlerCount,
                    0L,
                    TimeUnit.MILLISECONDS,

                    new ArrayBlockingQueue<>(
                            queueCapacity
                    ),

                    task -> new Thread(
                            task,
                            "dsla-worker-handler-"
                            + threadNumber
                                .incrementAndGet()
                    ),

                    new ThreadPoolExecutor
                            .AbortPolicy()
            );

            deadlines =
                    new ScheduledThreadPoolExecutor(
                            1,
                            task -> new Thread(
                                    task,
                                    "dsla-worker-deadlines"
                            )
                    );

            deadlines.setRemoveOnCancelPolicy(
                    true
            );

            running.set(true);

            started = true;

            acceptThread =
                    new Thread(
                            this::acceptLoop,
                            "dsla-worker-accept"
                    );

            acceptThread.start();
            audit.record(tls == null ? SecurityAudit.Event.PLAINTEXT_LISTENING : SecurityAudit.Event.TLS_LISTENING);

        } catch (IOException | RuntimeException e) {

            running.set(false);

            closeQuietly(listener);

            if (handlers != null) {

                handlers.shutdownNow();
            }

            if (deadlines != null) {

                deadlines.shutdownNow();
            }

            closed = true;

            throw e;
        }
    }

    // ==============================
    // ACCEPT AND DISPATCH
    // ==============================

    private void acceptLoop() {

        try {

            while (running.get()) {

                Socket socket =
                        serverSocket.accept();

                accepted.incrementAndGet();

                if (!peerQuota.acquire(socket.getInetAddress())) {
                    rejected.incrementAndGet();
                    audit.record(SecurityAudit.Event.CONNECTION_LIMIT);
                    closeQuietly(socket);
                    continue;
                }
                openSockets.add(socket);

                if (!running.get()) {

                    closeQuietly(socket);

                    release(socket);

                    break;
                }

                dispatch(socket);
            }

        } catch (SocketException e) {

            if (running.get()) {

                acceptFailure = e;
            }

        } catch (IOException e) {

            if (running.get()) {

                acceptFailure = e;
            }

        } finally {

            running.set(false);

            closeQuietly(serverSocket);
        }
    }

    private void dispatch(Socket socket) {

        ScheduledFuture<?> deadline = null;

        try {

            deadline = deadlines.schedule(
                    () -> {

                        if (!socket.isClosed()) {

                            deadlineClosures
                                    .incrementAndGet();

                            closeQuietly(socket);
                        }
                    },

                    connectionDeadlineMs,

                    TimeUnit.MILLISECONDS
            );

            final ScheduledFuture<?> connectionDeadline =
                    deadline;

            handlers.execute(
                    () -> processConnection(
                            socket,
                            connectionDeadline
                    )
            );

        } catch (RejectedExecutionException e) {

            rejected.incrementAndGet();
            audit.record(SecurityAudit.Event.CONNECTION_LIMIT);

            if (deadline != null) {

                deadline.cancel(false);
            }

            closeQuietly(socket);

            release(socket);
        }
    }

    private void processConnection(
            Socket socket,
            ScheduledFuture<?> deadline) {

        int active =
                activeHandlers.incrementAndGet();

        peakHandlers.accumulateAndGet(
                active,
                Math::max
        );

        try {

            var outcome = handler.handle(socket);

            switch (outcome) {

                case HEARTBEAT -> { }

                case SUCCESS ->
                        successful.incrementAndGet();

                case TASK_FAILED ->
                        failed.incrementAndGet();

                case PROTOCOL_REJECTED -> {
                    audit.record(SecurityAudit.Event.PROTOCOL_REJECTED);

                    protocolRejected
                            .incrementAndGet();

                    failed.incrementAndGet();
                }

                case CONNECTION_TIMEOUT -> {

                    readTimeouts.incrementAndGet();

                    failed.incrementAndGet();
                }

                case TLS_REJECTED -> {
                    audit.record(SecurityAudit.Event.TLS_REJECTED);
                    failed.incrementAndGet();
                }
                case CONNECTION_FAILED,
                     INTERRUPTED ->
                        failed.incrementAndGet();
            }

        } finally {

            deadline.cancel(false);

            closeQuietly(socket);

            release(socket);

            activeHandlers.decrementAndGet();
        }
    }

    // ==============================
    // PUBLIC SERVER INFORMATION
    // ==============================

    public String workerId() {

        return workerId;
    }

    public boolean isRunning() {

        return running.get();
    }

    public int port() {

        ServerSocket listener =
                serverSocket;

        if (listener == null) {

            throw new IllegalStateException(
                    "Worker server has not been started"
            );
        }

        return listener.getLocalPort();
    }

    public void awaitStopped()
            throws InterruptedException,
                   IOException {

        Thread thread = acceptThread;

        if (thread == null) {

            throw new IllegalStateException(
                    "Worker server has not been started"
            );
        }

        thread.join();

        if (acceptFailure != null) {

            throw acceptFailure;
        }
    }

    public Snapshot snapshot() {

        ThreadPoolExecutor pool = handlers;

        return new Snapshot(
                accepted.get(),
                successful.get(),
                failed.get(),
                rejected.get(),
                protocolRejected.get(),
                readTimeouts.get(),
                deadlineClosures.get(),
                activeHandlers.get(),
                peakHandlers.get(),
                pool == null
                    ? 0
                    : pool.getQueue().size(),
                openSockets.size()
        );
    }

    public record Snapshot(
            long acceptedConnections,
            long successfulTasks,
            long failedConnections,
            long rejectedConnections,
            long rejectedProtocolMessages,
            long readTimeouts,
            long deadlineClosures,
            int activeHandlers,
            int peakHandlers,
            int queuedConnections,
            int openConnections) {
    }

    public boolean isTerminated() {

        return !running.get()

                && (acceptThread == null
                    || !acceptThread.isAlive())

                && (handlers == null
                    || handlers.isTerminated())

                && (deadlines == null
                    || deadlines.isTerminated())

                && openSockets.isEmpty();
    }

    // ==============================
    // GRACEFUL SHUTDOWN
    // ==============================

    @Override
    public synchronized void close() {

        if (closed) {

            if (!isTerminated()) {

                throw new IllegalStateException(
                        "Worker shutdown is incomplete"
                );
            }

            return;
        }

        closed = true;

        running.set(false);

        // Closing ServerSocket unblocks accept().
        closeQuietly(serverSocket);

        boolean interrupted = false;

        try {

            if (acceptThread != null) {

                acceptThread.join(
                        shutdownGraceMs
                );
            }

            if (handlers != null) {

                // Allow already submitted requests
                // to finish during the grace period.
                handlers.shutdown();

                handlers.awaitTermination(
                        shutdownGraceMs,
                        TimeUnit.MILLISECONDS
                );
            }

        } catch (InterruptedException e) {

            interrupted = true;

        } finally {

            // Close running and queued sockets.
            // Closing a socket unblocks network I/O.
            for (Socket socket : openSockets) {

                closeQuietly(socket);
            }

            if (handlers != null) {

                handlers.shutdownNow();
            }

            if (deadlines != null) {

                deadlines.shutdownNow();
            }

            try {

                if (acceptThread != null
                        && acceptThread.isAlive()) {

                    acceptThread.join(
                            shutdownGraceMs
                    );
                }

                if (handlers != null) {

                    handlers.awaitTermination(
                            shutdownGraceMs,
                            TimeUnit.MILLISECONDS
                    );
                }

                if (deadlines != null) {

                    deadlines.awaitTermination(
                            shutdownGraceMs,
                            TimeUnit.MILLISECONDS
                    );
                }

            } catch (InterruptedException e) {

                interrupted = true;

            } finally {

                // Also cover any socket registered
                // while shutdown was starting.
                for (Socket socket : openSockets) {

                    closeQuietly(socket);
                }

                for (Socket socket : openSockets) {
                    if (socket.isClosed()) {
                        release(socket);
                    }
                }

                if (interrupted) {

                    Thread.currentThread()
                          .interrupt();
                }
            }
        }

        if (!isTerminated()) {

            throw new IllegalStateException(
                    "Worker resources did not terminate"
            );
        }
    }

    private void release(Socket socket) {
        if (openSockets.remove(socket)) {
            peerQuota.release(socket.getInetAddress());
        }
    }

    private static void closeQuietly(
            Socket socket) {

        if (socket != null) {

            try {

                socket.close();

            } catch (IOException ignored) {

                // Best-effort cleanup.
            }
        }
    }

    private static void closeQuietly(
            ServerSocket socket) {

        if (socket != null) {

            try {

                socket.close();

            } catch (IOException ignored) {

                // Best-effort cleanup.
            }
        }
    }
}
