package com.dsla.distributed.coordinator;
import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.TaskResponse;

import com.dsla.distributed.protocol.MessageCodec;
import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.distributed.protocol.ProtocolException;

import java.io.IOException;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;

import java.nio.charset.StandardCharsets;

import java.util.Objects;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import java.util.function.Supplier;

public final class WorkerClient {

    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final int operationTimeoutMs;

    private final Supplier<Socket> socketFactory;

    public WorkerClient() {

        this(
                ProtocolConstants.DEFAULT_CONNECT_TIMEOUT_MS,
                ProtocolConstants.DEFAULT_READ_TIMEOUT_MS,
                30000
        );
    }

    public WorkerClient(
            int connectTimeoutMs,
            int readTimeoutMs,
            int operationTimeoutMs) {

        this(
                connectTimeoutMs,
                readTimeoutMs,
                operationTimeoutMs,
                Socket::new
        );
    }

    // Socket factory constructor for instrumentation and controlled
    // connection-failure testing.
    public WorkerClient(
            int connectTimeoutMs,
            int readTimeoutMs,
            int operationTimeoutMs,
            Supplier<Socket> socketFactory) {

        if (connectTimeoutMs < 1
                || readTimeoutMs < 1
                || operationTimeoutMs < connectTimeoutMs
                || operationTimeoutMs < readTimeoutMs
                || operationTimeoutMs > 300000) {

            throw new IllegalArgumentException(
                    "Invalid worker client timeout configuration"
            );
        }

        this.connectTimeoutMs = connectTimeoutMs;

        this.readTimeoutMs = readTimeoutMs;

        this.operationTimeoutMs = operationTimeoutMs;

        this.socketFactory =
                Objects.requireNonNull(socketFactory);
    }

    public int connectTimeoutMs() {

        return connectTimeoutMs;
    }

    public int readTimeoutMs() {

        return readTimeoutMs;
    }

    public int operationTimeoutMs() {

        return operationTimeoutMs;
    }
public TaskResponse exchange(
        WorkerEndpoint endpoint,
        DistributedTask task)
        throws IOException,
               InterruptedException {

    Objects.requireNonNull(endpoint);

    return exchange(
            endpoint.socketAddress(),
            endpoint.workerId(),
            task
    );
}
    public TaskResponse exchange(
            InetSocketAddress endpoint,
            String expectedWorkerId,
            DistributedTask task)
            throws IOException,
                   InterruptedException {

        Objects.requireNonNull(endpoint);

        Objects.requireNonNull(task);

        validateWorkerId(expectedWorkerId);

        if (endpoint.isUnresolved()
                || endpoint.getPort() < 1
                || endpoint.getAddress()
                           .isAnyLocalAddress()
                || endpoint.getAddress()
                           .isMulticastAddress()) {

            throw new IllegalArgumentException(
                    "A resolved unicast worker endpoint is required"
            );
        }

        if (Thread.currentThread()
                  .isInterrupted()) {

            throw new InterruptedException(
                    "Worker communication interrupted"
            );
        }

        final Thread caller =
                Thread.currentThread();

        final long started =
                System.nanoTime();

        final long budget =
                TimeUnit.MILLISECONDS.toNanos(
                        operationTimeoutMs
                );

        try (Socket socket =
                     Objects.requireNonNull(
                             socketFactory.get()
                     )) {

            ScheduledThreadPoolExecutor watchdog =
                    new ScheduledThreadPoolExecutor(
                            1,

                            action -> {

                                Thread thread =
                                        new Thread(
                                                action,
                                                "dsla-client-watchdog"
                                        );

                                thread.setDaemon(true);

                                return thread;
                            }
                    );

            watchdog.setRemoveOnCancelPolicy(
                    true
            );

            try {

                // Close a blocked socket when the
                // entire communication budget expires.
                long remaining =
                        Math.max(
                                0L,
                                budget
                                - (System.nanoTime()
                                   - started)
                        );

                watchdog.schedule(
                        () -> closeQuietly(socket),
                        remaining,
                        TimeUnit.NANOSECONDS
                );

                // A blocking classic Java Socket does
                // not necessarily react to interruption.
                // Closing it unblocks its network I/O.
                watchdog.scheduleWithFixedDelay(
                        () -> {

                            if (caller.isInterrupted()) {

                                closeQuietly(socket);
                            }
                        },

                        0,
                        20,
                        TimeUnit.MILLISECONDS
                );

                verifyOperation(
                        caller,
                        started,
                        budget
                );

                socket.connect(
                        endpoint,
                        connectTimeoutMs
                );

                socket.setSoTimeout(
                        readTimeoutMs
                );

                socket.setTcpNoDelay(true);

                verifyOperation(
                        caller,
                        started,
                        budget
                );

                MessageCodec.writeTask(
                        socket.getOutputStream(),
                        task
                );

                verifyOperation(
                        caller,
                        started,
                        budget
                );

                TaskResponse response =
                        MessageCodec.readResponse(
                                socket.getInputStream()
                        );

                verifyOperation(
                        caller,
                        started,
                        budget
                );

                if (!response.matchesTask(task)) {

                    throw new ProtocolException(
                            "Worker response does not match assigned task"
                    );
                }

                if (!expectedWorkerId.equals(
                        response.workerId())) {

                    throw new ProtocolException(
                            "Unexpected worker identifier"
                    );
                }

                return response;

            } catch (IOException e) {

                if (caller.isInterrupted()) {

                    InterruptedException interrupted =
                            new InterruptedException(
                                    "Worker communication interrupted"
                            );

                    interrupted.initCause(e);

                    throw interrupted;
                }

                if (System.nanoTime() - started
                        >= budget) {

                    SocketTimeoutException timeout =
                            new SocketTimeoutException(
                                    "Worker operation deadline exceeded"
                            );

                    timeout.initCause(e);

                    throw timeout;
                }

                throw e;

            } finally {

                watchdog.shutdownNow();
            }
        }
    }

    private static void verifyOperation(
            Thread caller,
            long started,
            long budget)
            throws InterruptedException,
                   SocketTimeoutException {

        if (caller.isInterrupted()) {

            throw new InterruptedException(
                    "Worker communication interrupted"
            );
        }

        if (System.nanoTime() - started
                >= budget) {

            throw new SocketTimeoutException(
                    "Worker operation deadline exceeded"
            );
        }
    }

    private static void validateWorkerId(
            String workerId) {

        if (workerId == null
                || workerId.isBlank()
                || workerId.getBytes(
                        StandardCharsets.UTF_8
                   ).length
                   > ProtocolConstants.MAX_STRING_BYTES) {

            throw new IllegalArgumentException(
                    "Invalid expected worker identifier"
            );
        }
    }

    private static void closeQuietly(
            Socket socket) {

        try {

            socket.close();

        } catch (IOException ignored) {

            // Best-effort watchdog cleanup.
        }
    }
}
