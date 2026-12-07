
package com.dsla.distributed;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.ProcessingMode;

import com.dsla.distributed.protocol.MessageCodec;
import com.dsla.distributed.protocol.ProtocolConstants;

import com.dsla.distributed.worker.WorkerAnalyzer;
import com.dsla.distributed.worker.WorkerRequestHandler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.DataOutputStream;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

import java.util.List;
import java.util.UUID;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class WorkerRequestHandlerTest {

    private static final InetAddress LOCALHOST =
            InetAddress.getLoopbackAddress();

    private DistributedTask task(
            ProcessingMode mode,
            int parallelism) {

        return new DistributedTask(
                UUID.randomUUID(),
                0,
                mode,
                parallelism,
                1,
                5,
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

    private static final class Fixture
            implements AutoCloseable {

        final ServerSocket listener;

        final ExecutorService executor =
                Executors.newSingleThreadExecutor();

        final Future<WorkerRequestHandler.Outcome>
                outcome;

        final Socket client;

        Fixture(
                WorkerRequestHandler handler)
                throws Exception {

            listener = new ServerSocket();

            listener.bind(
                    new InetSocketAddress(
                            LOCALHOST, 0
                    )
            );

            listener.setSoTimeout(3000);

            outcome = executor.submit(
                    () -> handler.handle(
                            listener.accept()
                    )
            );

            client = new Socket();

            client.connect(
                    new InetSocketAddress(
                            LOCALHOST,
                            listener.getLocalPort()
                    ),
                    2000
            );

            client.setSoTimeout(3000);
        }

        WorkerRequestHandler.Outcome result()
                throws Exception {

            return outcome.get(
                    5,
                    TimeUnit.SECONDS
            );
        }

        @Override
        public void close()
                throws Exception {

            try {

                client.close();

            } finally {

                try {

                    listener.close();

                } finally {

                    executor.shutdownNow();

                    assertTrue(
                            executor.awaitTermination(
                                    5,
                                    TimeUnit.SECONDS
                            )
                    );
                }
            }
        }
    }

    private WorkerRequestHandler handler(
            int maxParallelism,
            int timeout) {

        return new WorkerRequestHandler(
                "test-worker",
                new WorkerAnalyzer(
                        maxParallelism
                ),
                timeout
        );
    }

    @Test
    void handlesSequentialTaskOverTcp()
            throws Exception {

        try (var fixture = new Fixture(
                handler(4, 2000))) {

            var task = task(
                    ProcessingMode.SEQUENTIAL,
                    1
            );

            MessageCodec.writeTask(
                    fixture.client.getOutputStream(),
                    task
            );

            var response =
                    MessageCodec.readResponse(
                            fixture.client
                                   .getInputStream()
                    );

            assertTrue(response.successful());

            assertTrue(
                    response.matchesTask(task)
            );

            assertEquals(
                    "test-worker",
                    response.workerId()
            );

            assertEquals(
                    1,
                    response.statistics()
                            .failedLogins()
            );

            assertEquals(
                    WorkerRequestHandler
                        .Outcome.SUCCESS,
                    fixture.result()
            );
        }
    }

    @Test
    void handlesMultithreadedTaskOverTcp()
            throws Exception {

        try (var fixture = new Fixture(
                handler(4, 2000))) {

            var task = task(
                    ProcessingMode.MULTITHREADED,
                    2
            );

            MessageCodec.writeTask(
                    fixture.client.getOutputStream(),
                    task
            );

            var response =
                    MessageCodec.readResponse(
                            fixture.client
                                   .getInputStream()
                    );

            assertTrue(response.successful());

            assertTrue(
                    response.matchesTask(task)
            );

            assertEquals(
                    1,
                    response.statistics()
                            .totalLogs()
            );

            assertEquals(
                    WorkerRequestHandler
                        .Outcome.SUCCESS,
                    fixture.result()
            );
        }
    }

    @Test
    void handlesForkJoinTaskOverTcp()
            throws Exception {

        try (var fixture = new Fixture(
                handler(4, 2000))) {

            var task = task(
                    ProcessingMode.FORK_JOIN,
                    2
            );

            MessageCodec.writeTask(
                    fixture.client.getOutputStream(),
                    task
            );

            var response =
                    MessageCodec.readResponse(
                            fixture.client
                                   .getInputStream()
                    );

            assertTrue(response.successful());

            assertTrue(
                    response.matchesTask(task)
            );

            assertEquals(
                    1,
                    response.statistics()
                            .failedLogins()
            );

            assertEquals(
                    WorkerRequestHandler
                        .Outcome.SUCCESS,
                    fixture.result()
            );
        }
    }

    @Test
    void returnsExplicitFailureForWorkerLimit()
            throws Exception {

        try (var fixture = new Fixture(
                handler(1, 2000))) {

            var task = task(
                    ProcessingMode.FORK_JOIN,
                    4
            );

            MessageCodec.writeTask(
                    fixture.client.getOutputStream(),
                    task
            );

            var response =
                    MessageCodec.readResponse(
                            fixture.client
                                   .getInputStream()
                    );

            assertFalse(response.successful());

            assertTrue(
                    response.matchesTask(task)
            );

            assertNull(response.statistics());

            assertNotNull(
                    response.errorMessage()
            );

            assertEquals(
                    WorkerRequestHandler
                        .Outcome.TASK_FAILED,
                    fixture.result()
            );
        }
    }

    @Test
    void rejectsInvalidProtocolMagic()
            throws Exception {

        try (var fixture = new Fixture(
                handler(4, 2000))) {

            var output =
                    new DataOutputStream(
                            fixture.client
                                   .getOutputStream()
                    );

            output.writeInt(0);

            output.flush();

            assertEquals(
                    WorkerRequestHandler
                        .Outcome.PROTOCOL_REJECTED,
                    fixture.result()
            );
        }
    }

    @Test
    void rejectsUnsupportedProtocolVersion()
            throws Exception {

        try (var fixture = new Fixture(
                handler(4, 2000))) {

            var output =
                    new DataOutputStream(
                            fixture.client
                                   .getOutputStream()
                    );

            output.writeInt(
                    ProtocolConstants.MAGIC
            );

            output.writeShort(99);

            output.flush();

            assertEquals(
                    WorkerRequestHandler
                        .Outcome.PROTOCOL_REJECTED,
                    fixture.result()
            );
        }
    }

    @Test
    void rejectsTruncatedFrame()
            throws Exception {

        try (var fixture = new Fixture(
                handler(4, 2000))) {

            var output =
                    new DataOutputStream(
                            fixture.client
                                   .getOutputStream()
                    );

            output.writeInt(
                    ProtocolConstants.MAGIC
            );

            output.flush();

            fixture.client.shutdownOutput();

            assertEquals(
                    WorkerRequestHandler
                        .Outcome.PROTOCOL_REJECTED,
                    fixture.result()
            );
        }
    }

    @Test
    void timesOutInactiveClient()
            throws Exception {

        try (var fixture = new Fixture(
                handler(4, 250))) {

            assertEquals(
                    WorkerRequestHandler
                        .Outcome.CONNECTION_TIMEOUT,
                    fixture.result()
            );
        }
    }

    @Test
    void closesConnectionAfterResponse()
            throws Exception {

        try (var fixture = new Fixture(
                handler(4, 2000))) {

            MessageCodec.writeTask(
                    fixture.client.getOutputStream(),

                    task(
                            ProcessingMode.SEQUENTIAL,
                            1
                    )
            );

            MessageCodec.readResponse(
                    fixture.client
                           .getInputStream()
            );

            assertEquals(
                    WorkerRequestHandler
                        .Outcome.SUCCESS,
                    fixture.result()
            );

            assertEquals(
                    -1,
                    fixture.client
                           .getInputStream()
                           .read()
            );
        }
    }

    @Test
    void validatesHandlerConfiguration() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new WorkerRequestHandler(
                        "",
                        new WorkerAnalyzer(),
                        1000
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> new WorkerRequestHandler(
                        "worker",
                        new WorkerAnalyzer(),
                        0
                )
        );

        assertThrows(
                IllegalArgumentException.class,

                () -> new WorkerRequestHandler(
                        "a".repeat(257),
                        new WorkerAnalyzer(),
                        1000
                )
        );
    }
}
