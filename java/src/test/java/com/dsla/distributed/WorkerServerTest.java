
package com.dsla.distributed;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.distributed.model.WorkerEndpoint;

import com.dsla.distributed.protocol.MessageCodec;
import com.dsla.distributed.protocol.ProtocolException;

import com.dsla.distributed.worker.WorkerServer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.DataOutputStream;
import java.io.IOException;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(25)
class WorkerServerTest {

    private static final InetAddress LOCALHOST =
            InetAddress.getLoopbackAddress();

    private WorkerServer server(
            int handlers,
            int queue,
            int readTimeout,
            int deadline,
            int grace) {

        return new WorkerServer(
                "test-server",
                LOCALHOST,
                0,
                handlers,
                queue,
                4,
                readTimeout,
                deadline,
                grace
        );
    }

    private WorkerServer defaultServer() {

        return server(
                2, 8,
                5000,
                10000,
                1000
        );
    }

    private DistributedTask task(
            ProcessingMode mode,
            int startIndex) {

        return new DistributedTask(
                UUID.randomUUID(),
                startIndex,
                mode,
                2,
                1,
                5,
                List.of(

                        NetworkLogRecord.of(
                                "2026-12-07 10:00:00",
                                "192.168.1.10",
                                "admin",
                                "FAILED"
                        ),

                        NetworkLogRecord.of(
                                "2026-12-07 10:00:01",
                                "192.168.1.20",
                                "user",
                                "SUCCESS"
                        )
                )
        );
    }

    private Socket connect(int port)
            throws IOException {

        Socket socket = new Socket();

        try {

            socket.connect(
                    new InetSocketAddress(
                            LOCALHOST,
                            port
                    ),
                    2000
            );

            socket.setSoTimeout(5000);

            return socket;

        } catch (IOException e) {

            socket.close();

            throw e;
        }
    }

    private TaskResponse exchange(
            int port,
            DistributedTask task)
            throws Exception {

        try (Socket socket = connect(port)) {

            MessageCodec.writeTask(
                    socket.getOutputStream(),
                    task
            );

            return MessageCodec.readResponse(
                    socket.getInputStream()
            );
        }
    }

    private void await(
            BooleanSupplier condition)
            throws InterruptedException {

        long deadline =
                System.nanoTime()
                + TimeUnit.SECONDS.toNanos(5);

        while (!condition.getAsBoolean()) {

            if (System.nanoTime() >= deadline) {

                fail(
                        "Expected server state not reached"
                );
            }

            Thread.sleep(10);
        }
    }

    @Test
    void startsOnAnAvailablePort()
            throws Exception {

        try (WorkerServer server =
                     defaultServer()) {

            server.start();

            assertTrue(server.isRunning());

            assertTrue(server.port() > 0);

            assertEquals(
                    "test-server",
                    server.workerId()
            );
        }
    }

    @Test
    void heartbeatVerifiesWorkerIdentityWithoutCountingAsAnAnalysisTask() throws Exception {
        try (var server = new WorkerServer("probe-worker", InetAddress.getByName("127.0.0.1"),
                0, 2, 8, 4, 2000, 4000, 1000)) {
            server.start();
            var client = new WorkerClient(1000, 1000, 3000);
            var worker = new WorkerEndpoint("probe-worker", "127.0.0.1", server.port());
            client.probe(worker);

            assertThrows(ProtocolException.class, () ->
                    client.probe(new WorkerEndpoint("different-worker", "127.0.0.1", server.port())));
            assertEquals(0, server.snapshot().successfulTasks());

            var task = task(ProcessingMode.SEQUENTIAL, 0);
            assertTrue(client.exchange(worker, task).successful());
            await(() -> server.snapshot().successfulTasks() == 1);
        }
    }

    @Test
    void processesSequentialTask()
            throws Exception {

        try (WorkerServer server =
                     defaultServer()) {

            server.start();

            var task = task(
                    ProcessingMode.SEQUENTIAL,
                    0
            );

            var response = exchange(
                    server.port(),
                    task
            );

            assertTrue(response.successful());

            assertTrue(
                    response.matchesTask(task)
            );

            assertEquals(
                    2,
                    response.statistics().totalLogs()
            );

            await(
                    () -> server.snapshot()
                                .successfulTasks() == 1
            );
        }
    }

    @Test
    void processesAllThreeWorkerModes()
            throws Exception {

        try (WorkerServer server =
                     defaultServer()) {

            server.start();

            for (ProcessingMode mode
                    : ProcessingMode.values()) {

                var task = task(mode, 0);

                var response = exchange(
                        server.port(),
                        task
                );

                assertTrue(
                        response.successful()
                );

                assertTrue(
                        response.matchesTask(task)
                );

                assertEquals(
                        1,
                        response.statistics()
                                .failedLogins()
                );

                assertEquals(
                        1,
                        response.statistics()
                                .successfulLogins()
                );
            }

            await(
                    () -> server.snapshot()
                                .successfulTasks() == 3
            );
        }
    }

    @Test
    void handlesMultipleIndependentConnections()
            throws Exception {

        try (WorkerServer server =
                     defaultServer()) {

            server.start();

            for (int i = 0; i < 5; i++) {

                var task = task(
                        ProcessingMode.SEQUENTIAL,
                        i * 2
                );

                var response = exchange(
                        server.port(),
                        task
                );

                assertTrue(
                        response.matchesTask(task)
                );

                assertTrue(
                        response.successful()
                );
            }

            await(
                    () -> server.snapshot()
                                .successfulTasks() == 5
            );

            assertEquals(
                    5,
                    server.snapshot()
                          .acceptedConnections()
            );
        }
    }

    @Test
    void processesConcurrentClients()
            throws Exception {

        try (WorkerServer server =
                     server(
                             4, 8,
                             5000,
                             10000,
                             1000
                     )) {

            server.start();

            var clients =
                    Executors.newFixedThreadPool(4);

            try {

                List<Future<TaskResponse>>
                        responses =
                        new ArrayList<>();

                List<DistributedTask> tasks =
                        new ArrayList<>();

                for (int i = 0; i < 8; i++) {

                    var task = task(
                            ProcessingMode.FORK_JOIN,
                            i * 2
                    );

                    tasks.add(task);

                    responses.add(
                            clients.submit(
                                    () -> exchange(
                                            server.port(),
                                            task
                                    )
                            )
                    );
                }

                for (int i = 0;
                     i < responses.size();
                     i++) {

                    var response =
                            responses.get(i).get(
                                    5,
                                    TimeUnit.SECONDS
                            );

                    assertTrue(
                            response.successful()
                    );

                    assertTrue(
                            response.matchesTask(
                                    tasks.get(i)
                            )
                    );
                }

                await(
                        () -> server.snapshot()
                                    .successfulTasks() == 8
                );

                assertTrue(
                        server.snapshot()
                              .peakHandlers() <= 4
                );

            } finally {

                clients.shutdownNow();

                assertTrue(
                        clients.awaitTermination(
                                5,
                                TimeUnit.SECONDS
                        )
                );
            }
        }
    }

    @Test
    void slowClientDoesNotBlockAnotherHandler()
            throws Exception {

        try (WorkerServer server =
                     defaultServer()) {

            server.start();

            try (Socket stalled =
                         connect(server.port())) {

                await(
                        () -> server.snapshot()
                                    .activeHandlers() == 1
                );

                var response = exchange(
                        server.port(),
                        task(
                                ProcessingMode.SEQUENTIAL,
                                0
                        )
                );

                assertTrue(
                        response.successful()
                );

                assertEquals(
                        2,
                        server.snapshot()
                              .peakHandlers()
                );
            }
        }
    }

    @Test
    void boundsQueuedConnections()
            throws Exception {

        try (WorkerServer server =
                     server(
                             1, 1,
                             10000,
                             20000,
                             250
                     )) {

            server.start();

            try (Socket first =
                         connect(server.port())) {

                await(
                        () -> server.snapshot()
                                    .activeHandlers() == 1
                );

                try (Socket second =
                             connect(server.port())) {

                    await(
                            () -> server.snapshot()
                                        .queuedConnections() == 1
                    );

                    try (Socket excess =
                                 connect(server.port())) {

                        await(
                                () -> server.snapshot()
                                            .rejectedConnections() == 1
                        );

                        assertEquals(
                                1,
                                server.snapshot()
                                      .peakHandlers()
                        );

                        assertTrue(
                                server.snapshot()
                                      .queuedConnections() <= 1
                        );
                    }
                }
            }
        }
    }

    @Test
    void rejectsMalformedConnectionAndRemainsAvailable()
            throws Exception {

        try (WorkerServer server =
                     defaultServer()) {

            server.start();

            try (Socket bad =
                         connect(server.port())) {

                var output =
                        new DataOutputStream(
                                bad.getOutputStream()
                        );

                output.writeInt(0);

                output.flush();

                await(
                        () -> server.snapshot()
                                    .rejectedProtocolMessages() == 1
                );
            }

            var response = exchange(
                    server.port(),

                    task(
                            ProcessingMode.SEQUENTIAL,
                            0
                    )
            );

            assertTrue(
                    response.successful()
            );
        }
    }

    @Test
    void appliesReadTimeout()
            throws Exception {

        try (WorkerServer server =
                     server(
                             1, 2,
                             250,
                             3000,
                             500
                     )) {

            server.start();

            try (Socket stalled =
                         connect(server.port())) {

                await(
                        () -> server.snapshot()
                                    .readTimeouts() == 1
                );

                await(
                        () -> server.snapshot()
                                    .openConnections() == 0
                );
            }
        }
    }

    @Test
    void closesConnectionAtOverallDeadline()
            throws Exception {

        try (WorkerServer server =
                     server(
                             1, 2,
                             1500,
                             1800,
                             500
                     )) {

            server.start();

            try (Socket slow =
                         connect(server.port())) {

                // Send an incomplete header slowly.
                // The gaps are shorter than SO_TIMEOUT.
                var output =
                        slow.getOutputStream();

                output.write(0x44);
                output.flush();

                Thread.sleep(650);

                output.write(0x53);
                output.flush();

                Thread.sleep(650);

                output.write(0x4C);
                output.flush();

                await(
                        () -> server.snapshot()
                                    .deadlineClosures() == 1
                );

                await(
                        () -> server.snapshot()
                                    .openConnections() == 0
                );
            }
        }
    }

    @Test
    void rejectsBindingAnOccupiedPort()
            throws Exception {

        try (WorkerServer first =
                     defaultServer()) {

            first.start();

            try (WorkerServer second =
                         new WorkerServer(
                                 "second",
                                 LOCALHOST,
                                 first.port(),
                                 1, 2, 2,
                                 1000,
                                 3000,
                                 500
                         )) {

                assertThrows(
                        IOException.class,
                        second::start
                );

                assertFalse(
                        second.isRunning()
                );
            }

            assertTrue(
                    first.isRunning()
            );
        }
    }

    @Test
    void shutdownReleasesAllResources()
            throws Exception {

        WorkerServer server =
                defaultServer();

        try (server) {

            server.start();

            assertFalse(
                    server.isTerminated()
            );

            exchange(
                    server.port(),
                    task(
                            ProcessingMode.SEQUENTIAL,
                            0
                    )
            );
        }

        assertFalse(server.isRunning());

        assertTrue(server.isTerminated());

        assertEquals(
                0,
                server.snapshot()
                      .openConnections()
        );

        assertEquals(
                0,
                server.snapshot()
                      .activeHandlers()
        );
    }

    @Test
    void shutdownClosesActiveAndQueuedSockets()
            throws Exception {

        WorkerServer server =
                server(
                        1, 1,
                        10000,
                        20000,
                        250
                );

        try (server) {

            server.start();

            try (Socket active =
                         connect(server.port());

                 Socket queued =
                         connect(server.port())) {

                await(
                        () -> server.snapshot()
                                    .activeHandlers() == 1

                        && server.snapshot()
                                 .queuedConnections() == 1
                );

                server.close();

                assertTrue(
                        server.isTerminated()
                );

                assertEquals(
                        0,
                        server.snapshot()
                              .openConnections()
                );

                assertEquals(
                        0,
                        server.snapshot()
                              .queuedConnections()
                );
            }
        }
    }

    @Test
    void closingTwiceIsSafe()
            throws Exception {

        WorkerServer server =
                defaultServer();

        try (server) {

            server.start();

            server.close();

            assertDoesNotThrow(
                    server::close
            );

            assertTrue(
                    server.isTerminated()
            );
        }
    }

    @Test
    void cannotRestartClosedServer()
            throws Exception {

        WorkerServer server =
                defaultServer();

        try (server) {

            server.start();

            server.close();

            assertThrows(
                    IllegalStateException.class,
                    server::start
            );
        }
    }

    @Test
    void rejectsInvalidServerConfiguration() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new WorkerServer(
                        "worker",
                        LOCALHOST,
                        -1,
                        1, 2, 2,
                        1000, 2000, 500
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> server(
                        0, 2,
                        1000, 2000, 500
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> server(
                        1, 0,
                        1000, 2000, 500
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> server(
                        1, 2,
                        2000, 1000, 500
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> new WorkerServer(
                        "worker",
                        LOCALHOST,
                        0,
                        16, 2, 32,
                        1000, 2000, 500
                )
        );
    }

    @Test
    void closedServerRejectsNewConnections()
            throws Exception {

        WorkerServer server =
                defaultServer();

        int port;

        try (server) {

            server.start();

            port = server.port();
        }

        assertThrows(
                IOException.class,

                () -> {

                    try (Socket socket =
                                 connect(port)) {

                        // No listener should remain.
                    }
                }
        );
    }

    @Test
    void awaitStoppedReturnsAfterShutdown()
            throws Exception {

        WorkerServer server =
                defaultServer();

        try (server) {

            server.start();

            server.close();

            assertDoesNotThrow(
                    server::awaitStopped
            );

            assertTrue(
                    server.isTerminated()
            );
        }
    }
}
