package com.dsla.distributed.coordinator;

import com.dsla.distributed.model.*;
import com.dsla.distributed.protocol.MessageCodec;
import com.dsla.distributed.protocol.ProtocolException;
import com.dsla.distributed.worker.WorkerServer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
@Timeout(20)
class WorkerClientTest {

    private static final InetAddress LOCAL =
            ipv4Loopback();

    private static InetAddress ipv4Loopback() {

        try {

            return InetAddress.getByAddress(
                    new byte[]{127, 0, 0, 1}
            );

        } catch (java.net.UnknownHostException e) {

            throw new IllegalStateException(e);
        }
    }

    private static final String WORKER_ID =
            "client-test-worker";

    private DistributedTask task() {

        return new DistributedTask(
                UUID.randomUUID(),
                10,
                ProcessingMode.FORK_JOIN,
                2, 1, 5,
                List.of(
                        NetworkLogRecord.of(
                                "2026-12-07 10:00:00",
                                "192.168.1.10",
                                "admin",
                                "FAILED"
                        )
                )
        );
    }

    private PartialStatistics statistics() {

        return new PartialStatistics(
                1, 0, 1, 0,
                Map.of("192.168.1.10", 1),
                Map.of("admin", 1)
        );
    }

    private WorkerClient client() {

        return new WorkerClient(
                1000, 2000, 5000
        );
    }

    private WorkerServer worker(int limit) {

        return new WorkerServer(
                WORKER_ID,
                LOCAL,
                0,
                2, 4, limit,
                3000, 10000, 1000
        );
    }

    private InetSocketAddress endpoint(int port) {

        return new InetSocketAddress(
                LOCAL, port
        );
    }

    @FunctionalInterface
    private interface PeerAction {

        void run(Socket socket)
                throws Exception;
    }

    // Controlled localhost peer for testing
    // incorrect responses and slow communication.
    private static final class Peer
            implements AutoCloseable {

        final ServerSocket listener;

        final ExecutorService executor;

        final Future<?> future;

        final AtomicReference<Socket> active =
                new AtomicReference<>();

        Peer(PeerAction action)
                throws IOException {

            listener = new ServerSocket();

            listener.bind(
                    new InetSocketAddress(
                            LOCAL, 0
                    )
            );

            listener.setSoTimeout(5000);

            executor =
                    Executors.newSingleThreadExecutor();

            future = executor.submit(() -> {

                try (Socket socket =
                             listener.accept()) {

                    active.set(socket);

                    socket.setSoTimeout(5000);

                    action.run(socket);

                } finally {

                    active.set(null);
                }

                return null;
            });
        }

        InetSocketAddress address() {

            return new InetSocketAddress(
                    LOCAL,
                    listener.getLocalPort()
            );
        }

        void awaitSuccess()
                throws Exception {

            future.get(
                    5, TimeUnit.SECONDS
            );
        }

        @Override
        public void close()
                throws Exception {

            try {

                listener.close();

                Socket socket = active.get();

                if (socket != null) {

                    socket.close();
                }

            } finally {

                future.cancel(true);

                executor.shutdownNow();

                assertTrue(
                        executor.awaitTermination(
                                5,
                                TimeUnit.SECONDS
                        ),
                        "Test peer failed to terminate"
                );
            }
        }
    }

    @Test
    void defaultTimeoutsAreCorrect() {

        var client = new WorkerClient();

        assertEquals(
                2000,
                client.connectTimeoutMs()
        );

        assertEquals(
                15000,
                client.readTimeoutMs()
        );

        assertEquals(
                30000,
                client.operationTimeoutMs()
        );
    }

    @Test
    void rejectsInvalidTimeoutConfiguration() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkerClient(
                        0, 1000, 3000
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkerClient(
                        1000, 0, 3000
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkerClient(
                        2000, 1000, 1000
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkerClient(
                        1000, 2000, 1000
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> new WorkerClient(
                        1000, 1000, 300001
                )
        );
    }

    @Test
    void exchangesTaskWithRealWorker()
            throws Exception {

        try (WorkerServer server = worker(4)) {

            server.start();

            var task = task();

            var response = client().exchange(
                    endpoint(server.port()),
                    WORKER_ID,
                    task
            );

            assertTrue(response.successful());

            assertTrue(
                    response.matchesTask(task)
            );

            assertEquals(
                    statistics(),
                    response.statistics()
            );
        }
    }

    @Test
    void supportsEveryProcessingMode()
            throws Exception {

        try (WorkerServer server = worker(4)) {

            server.start();

            for (ProcessingMode mode
                    : ProcessingMode.values()) {

                var original = task();

                var task = new DistributedTask(
                        UUID.randomUUID(),
                        0,
                        mode,
                        2, 1, 5,
                        original.records()
                );

                var response = client().exchange(
                        endpoint(server.port()),
                        WORKER_ID,
                        task
                );

                assertTrue(
                        response.successful()
                );

                assertTrue(
                        response.matchesTask(task)
                );

                assertEquals(
                        statistics(),
                        response.statistics()
                );
            }
        }
    }

    @Test
    void returnsStructuredWorkerFailure()
            throws Exception {

        try (WorkerServer server = worker(1)) {

            server.start();

            var task = task();

            var response = client().exchange(
                    endpoint(server.port()),
                    WORKER_ID,
                    task
            );

            assertFalse(response.successful());

            assertTrue(
                    response.matchesTask(task)
            );

            assertNull(response.statistics());

            assertNotNull(
                    response.errorMessage()
            );
        }
    }

    @Test
    void rejectsIncorrectWorkerIdentity()
            throws Exception {

        try (WorkerServer server = worker(4)) {

            server.start();

            assertThrows(
                    ProtocolException.class,

                    () -> client().exchange(
                            endpoint(server.port()),
                            "unexpected-worker",
                            task()
                    )
            );
        }
    }

    @Test
    void rejectsIncorrectTaskUuid()
            throws Exception {

        try (Peer peer = new Peer(socket -> {

            var received = MessageCodec.readTask(
                    socket.getInputStream()
            );

            var wrongTask = new DistributedTask(
                    UUID.randomUUID(),
                    received.startIndex(),
                    received.mode(),
                    received.parallelism(),
                    received.taskThreshold(),
                    received.failureThreshold(),
                    received.records()
            );

            MessageCodec.writeResponse(
                    socket.getOutputStream(),

                    TaskResponse.success(
                            wrongTask,
                            WORKER_ID,
                            statistics(),
                            100
                    )
            );

        })) {

            assertThrows(
                    ProtocolException.class,

                    () -> client().exchange(
                            peer.address(),
                            WORKER_ID,
                            task()
                    )
            );

            peer.awaitSuccess();
        }
    }

    @Test
    void rejectsIncorrectRecordRange()
            throws Exception {

        try (Peer peer = new Peer(socket -> {

            var received = MessageCodec.readTask(
                    socket.getInputStream()
            );

            var wrongTask = new DistributedTask(
                    received.taskId(),
                    received.startIndex() + 1,
                    received.mode(),
                    received.parallelism(),
                    received.taskThreshold(),
                    received.failureThreshold(),
                    received.records()
            );

            MessageCodec.writeResponse(
                    socket.getOutputStream(),

                    TaskResponse.success(
                            wrongTask,
                            WORKER_ID,
                            statistics(),
                            100
                    )
            );

        })) {

            assertThrows(
                    ProtocolException.class,

                    () -> client().exchange(
                            peer.address(),
                            WORKER_ID,
                            task()
                    )
            );

            peer.awaitSuccess();
        }
    }

    @Test
    void rejectsIncorrectProcessingMode()
            throws Exception {

        try (Peer peer = new Peer(socket -> {

            var received = MessageCodec.readTask(
                    socket.getInputStream()
            );

            var wrongTask = new DistributedTask(
                    received.taskId(),
                    received.startIndex(),
                    ProcessingMode.SEQUENTIAL,
                    received.parallelism(),
                    received.taskThreshold(),
                    received.failureThreshold(),
                    received.records()
            );

            MessageCodec.writeResponse(
                    socket.getOutputStream(),

                    TaskResponse.success(
                            wrongTask,
                            WORKER_ID,
                            statistics(),
                            100
                    )
            );

        })) {

            assertThrows(
                    ProtocolException.class,

                    () -> client().exchange(
                            peer.address(),
                            WORKER_ID,
                            task()
                    )
            );

            peer.awaitSuccess();
        }
    }

    @Test
    void rejectsTruncatedResponse()
            throws Exception {

        try (Peer peer = new Peer(socket -> {

            MessageCodec.readTask(
                    socket.getInputStream()
            );

            socket.getOutputStream()
                  .write(0x44);

            socket.getOutputStream()
                  .flush();

        })) {

            assertThrows(
                    ProtocolException.class,

                    () -> client().exchange(
                            peer.address(),
                            WORKER_ID,
                            task()
                    )
            );

            peer.awaitSuccess();
        }
    }

    @Test
    void detectsConnectionRefusal()
            throws Exception {

        int port;

        try (ServerSocket listener =
                     new ServerSocket(0, 1, LOCAL)) {

            port = listener.getLocalPort();
        }

        assertThrows(
                IOException.class,

                () -> client().exchange(
                        endpoint(port),
                        WORKER_ID,
                        task()
                )
        );
    }

    @Test
    void passesConfiguredConnectionTimeout()
            throws Exception {

        AtomicInteger observedTimeout =
                new AtomicInteger();

        Socket simulatedSocket = new Socket() {

            @Override
            public void connect(
                    SocketAddress address,
                    int timeout)
                    throws IOException {

                observedTimeout.set(timeout);

                throw new SocketTimeoutException(
                        "Simulated connection timeout"
                );
            }
        };

        var client = new WorkerClient(
                350,
                1000,
                3000,
                () -> simulatedSocket
        );

        assertThrows(
                SocketTimeoutException.class,

                () -> client.exchange(
                        endpoint(5001),
                        WORKER_ID,
                        task()
                )
        );

        assertEquals(
                350,
                observedTimeout.get()
        );

        assertTrue(simulatedSocket.isClosed());
    }

    @Test
    void enforcesReadInactivityTimeout()
            throws Exception {

        try (Peer peer = new Peer(socket -> {

            MessageCodec.readTask(
                    socket.getInputStream()
            );

            Thread.sleep(5000);

        })) {

            var client = new WorkerClient(
                    1000, 250, 3000
            );

            var exception = assertThrows(
                    SocketTimeoutException.class,

                    () -> client.exchange(
                            peer.address(),
                            WORKER_ID,
                            task()
                    )
            );

            assertNotEquals(
                    "Worker operation deadline exceeded",
                    exception.getMessage()
            );
        }
    }

    @Test
    void enforcesOverallDeadlineDuringSlowResponse()
            throws Exception {

        try (Peer peer = new Peer(socket -> {

            var received = MessageCodec.readTask(
                    socket.getInputStream()
            );

            var bytes =
                    new java.io.ByteArrayOutputStream();

            MessageCodec.writeResponse(
                    bytes,

                    TaskResponse.success(
                            received,
                            WORKER_ID,
                            statistics(),
                            100
                    )
            );

            for (byte value :
                    bytes.toByteArray()) {

                socket.getOutputStream()
                      .write(value);

                socket.getOutputStream()
                      .flush();

                Thread.sleep(80);
            }

        })) {

            var client = new WorkerClient(
                    500, 500, 1800
            );

            var exception = assertThrows(
                    SocketTimeoutException.class,

                    () -> client.exchange(
                            peer.address(),
                            WORKER_ID,
                            task()
                    )
            );

            assertEquals(
                    "Worker operation deadline exceeded",
                    exception.getMessage()
            );
        }
    }

    @Test
    void rejectsUnresolvedEndpoint() {

        var endpoint =
                InetSocketAddress.createUnresolved(
                        "invalid.example",
                        5001
                );

        assertThrows(
                IllegalArgumentException.class,

                () -> client().exchange(
                        endpoint,
                        WORKER_ID,
                        task()
                )
        );
    }

    @Test
    void rejectsBlankExpectedWorkerId() {

        assertThrows(
                IllegalArgumentException.class,

                () -> client().exchange(
                        endpoint(5001),
                        "",
                        task()
                )
        );
    }

    @Test
    void preservesPreexistingInterruption() {

        Thread.currentThread().interrupt();

        try {

            assertThrows(
                    InterruptedException.class,

                    () -> client().exchange(
                            endpoint(5001),
                            WORKER_ID,
                            task()
                    )
            );

            assertTrue(
                    Thread.currentThread()
                          .isInterrupted()
            );

        } finally {

            Thread.interrupted();
        }
    }

    @Test
    void interruptionUnblocksActiveCommunication()
            throws Exception {

        CountDownLatch received =
                new CountDownLatch(1);

        try (Peer peer = new Peer(socket -> {

            MessageCodec.readTask(
                    socket.getInputStream()
            );

            received.countDown();

            Thread.sleep(10000);

        })) {

            AtomicReference<Throwable> failure =
                    new AtomicReference<>();

            var client =
                    new WorkerClient(
                            1000, 10000, 15000
                    );

            Thread caller = new Thread(() -> {

                try {

                    client.exchange(
                            peer.address(),
                            WORKER_ID,
                            task()
                    );

                } catch (Throwable error) {

                    failure.set(error);
                }
            });

            caller.setDaemon(true);

            caller.start();

            try {

                assertTrue(
                        received.await(
                                5,
                                TimeUnit.SECONDS
                        )
                );

                caller.interrupt();

                caller.join(3000);

                assertFalse(
                        caller.isAlive()
                );

                assertInstanceOf(
                        InterruptedException.class,
                        failure.get()
                );

            } finally {

                caller.interrupt();

                caller.join(3000);
            }
        }
    }

    @Test
    void closesClientSocketAfterSuccessfulResponse()
            throws Exception {

        try (Peer peer = new Peer(socket -> {

            var task = MessageCodec.readTask(
                    socket.getInputStream()
            );

            MessageCodec.writeResponse(
                    socket.getOutputStream(),

                    TaskResponse.success(
                            task,
                            WORKER_ID,
                            statistics(),
                            100
                    )
            );

            assertEquals(
                    -1,
                    socket.getInputStream().read()
            );

        })) {

            assertTrue(
                    client().exchange(
                            peer.address(),
                            WORKER_ID,
                            task()
                    ).successful()
            );

            peer.awaitSuccess();
        }
    }

    @Test
    void exchangesUsingRegisteredEndpoint()
            throws Exception {

        try (WorkerServer server = worker(4)) {

            server.start();

            var endpoint =
                    new com.dsla.distributed.model.WorkerEndpoint(
                            WORKER_ID,
                            LOCAL.getHostAddress(),
                            server.port()
                    );

            var originalTask = task();

            var response = client().exchange(
                    endpoint,
                    originalTask
            );

            assertTrue(response.successful());

            assertTrue(
                    response.matchesTask(originalTask)
            );

            assertEquals(
                    statistics(),
                    response.statistics()
            );
        }
    }
}

