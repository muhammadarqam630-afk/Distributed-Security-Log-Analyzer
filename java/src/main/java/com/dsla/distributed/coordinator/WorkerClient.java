package com.dsla.distributed.coordinator;
import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.TaskResponse;

import com.dsla.distributed.protocol.MessageCodec;
import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.distributed.protocol.ProtocolException;
import com.dsla.distributed.security.TlsTransport;
import javax.net.ssl.SSLSocket;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;

import java.nio.charset.StandardCharsets;

import java.util.Objects;
import java.util.UUID;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import java.util.function.Supplier;

public final class WorkerClient {

    private final int connectTimeoutMs;
    private final int readTimeoutMs;
    private final int operationTimeoutMs;

    @FunctionalInterface
    private interface SocketFactory {
        Socket create() throws IOException;
    }

    private final SocketFactory socketFactory;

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
                (SocketFactory) Socket::new
        );
    }

    // Socket factory constructor for instrumentation and controlled
    // connection-failure testing.
    public WorkerClient(
            int connectTimeoutMs,
            int readTimeoutMs,
            int operationTimeoutMs,
            Supplier<Socket> socketFactory) {
        this(connectTimeoutMs, readTimeoutMs, operationTimeoutMs,
                (SocketFactory) Objects.requireNonNull(socketFactory)::get);
    }

    public static WorkerClient secure(int connectTimeoutMs, int readTimeoutMs, int operationTimeoutMs,
                                      TlsTransport transport) {
        return new WorkerClient(connectTimeoutMs, readTimeoutMs, operationTimeoutMs,
                (SocketFactory) Objects.requireNonNull(transport)::clientSocket);
    }

    private WorkerClient(int connectTimeoutMs, int readTimeoutMs, int operationTimeoutMs,
                         SocketFactory socketFactory) {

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

        Objects.requireNonNull(task);
        validateWorkerId(expectedWorkerId);
        return exchangeFrame(endpoint, expectedWorkerId, out -> MessageCodec.writeTask(out, task), in -> {
            TaskResponse response = MessageCodec.readResponse(in);
            if (!response.matchesTask(task)) {
                throw new ProtocolException("Worker response does not match assigned task");
            }
            requireWorker(expectedWorkerId, response.workerId());
            return response;
        });
    }

    /** Sends a fresh probe using the same timeouts and interruption handling as tasks. */
    public void probe(WorkerEndpoint worker) throws IOException, InterruptedException {
        Objects.requireNonNull(worker, "Worker endpoint");
        UUID nonce = UUID.randomUUID();
        exchangeFrame(worker.socketAddress(), worker.workerId(), out -> MessageCodec.writeHeartbeatRequest(out, nonce), in -> {
            var response = MessageCodec.readHeartbeatResponse(in);
            if (!nonce.equals(response.nonce())) {
                throw new ProtocolException("Heartbeat response does not match the probe");
            }
            requireWorker(worker.workerId(), response.workerId());
            return response;
        });
    }

    @FunctionalInterface
    private interface WriteFrame {
        void write(OutputStream output) throws IOException;
    }

    @FunctionalInterface
    private interface ReadFrame<T> {
        T read(InputStream input) throws IOException;
    }

    private <T> T exchangeFrame(InetSocketAddress endpoint, String workerId, WriteFrame writer, ReadFrame<T> reader)
            throws IOException, InterruptedException {
        Objects.requireNonNull(endpoint);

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
                             socketFactory.create()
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
                if (socket instanceof SSLSocket secure) {
                    TlsTransport.authenticateWorker(secure, endpoint, workerId);
                }

                verifyOperation(
                        caller,
                        started,
                        budget
                );

                writer.write(socket.getOutputStream());
                verifyOperation(caller, started, budget);
                T response = reader.read(socket.getInputStream());
                verifyOperation(caller, started, budget);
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

    private static void requireWorker(String expected, String actual) throws ProtocolException {
        if (!expected.equals(actual)) {
            throw new ProtocolException("Unexpected worker identifier");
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
