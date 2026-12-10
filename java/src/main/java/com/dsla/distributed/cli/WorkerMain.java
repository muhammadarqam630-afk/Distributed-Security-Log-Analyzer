
package com.dsla.distributed.cli;

import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.distributed.security.TlsSettings;
import com.dsla.distributed.worker.WorkerServer;

import java.net.InetAddress;

import java.util.concurrent.atomic.AtomicBoolean;

public final class WorkerMain {

    private WorkerMain() {
    }

    public static void main(String[] args) {
        try {
            run(args);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            System.err.println("Worker interrupted");
            System.exit(1);
        } catch (IllegalArgumentException invalid) {
            System.err.println("Invalid worker configuration. Use --help for usage.");
            System.exit(2);
        } catch (Exception failure) {
            System.err.println("Worker failed. Check bind address, transport and TLS files.");
            System.exit(1);
        }
    }

    private static void run(String[] args) throws Exception {
        if (args.length > 0
                && ("--help".equals(args[0])
                    || "-h".equals(args[0]))) {

            printHelp();

            return;
        }

        if (args.length > 9) {

            printHelp();

            throw new IllegalArgumentException(
                    "Too many worker arguments"
            );
        }

        String bindAddress =
                args.length > 0
                ? args[0]
                : "127.0.0.1";

        int port =
                args.length > 1
                ? Integer.parseInt(args[1])
                : ProtocolConstants.DEFAULT_PORT;

        String workerId =
                args.length > 2
                ? args[2]
                : "worker-" + port;

        int handlers =
                args.length > 3
                ? Integer.parseInt(args[3])
                : 2;

        int queueCapacity =
                args.length > 4
                ? Integer.parseInt(args[4])
                : 8;

        int maxParallelism =
                args.length > 5
                ? Integer.parseInt(args[5])
                : 4;

        int readTimeout =
                args.length > 6
                ? Integer.parseInt(args[6])
                : ProtocolConstants
                        .DEFAULT_READ_TIMEOUT_MS;

        int connectionDeadline =
                args.length > 7
                ? Integer.parseInt(args[7])
                : 30000;

        int shutdownGrace =
                args.length > 8
                ? Integer.parseInt(args[8])
                : 5000;

        InetAddress address =
                InetAddress.getByName(
                        bindAddress
                );

        var tls = TlsSettings.loadEnvironment();
        String configuredLimit = System.getenv("DSLA_MAX_CONNECTIONS_PER_IP");
        int perAddressLimit = configuredLimit == null ? handlers + queueCapacity + 1
                : Integer.parseInt(configuredLimit);
        WorkerServer server =
                new WorkerServer(
                        workerId,
                        address,
                        port,
                        handlers,
                        queueCapacity,
                        maxParallelism,
                        readTimeout,
                        connectionDeadline,
                        shutdownGrace,
                        tls,
                        perAddressLimit
                );

        AtomicBoolean summaryPrinted =
                new AtomicBoolean(false);

        Thread shutdownHook =
                new Thread(
                        () -> shutdown(
                                server,
                                summaryPrinted
                        ),
                        "dsla-worker-shutdown"
                );

        try {

            server.start();

            Runtime.getRuntime()
                   .addShutdownHook(
                           shutdownHook
                   );

            printStartup(
                    server,
                    address,
                    handlers,
                    queueCapacity,
                    maxParallelism,
                    readTimeout,
                    connectionDeadline,
                    shutdownGrace,
                    tls != null
            );

            server.awaitStopped();

        } finally {

            try {

                shutdown(
                        server,
                        summaryPrinted
                );

            } finally {

                try {

                    Runtime.getRuntime()
                           .removeShutdownHook(
                                   shutdownHook
                           );

                } catch (IllegalStateException ignored) {

                    // JVM shutdown is already running.
                }
            }
        }
    }

    private static void printStartup(
            WorkerServer server,
            InetAddress address,
            int handlers,
            int queueCapacity,
            int maxParallelism,
            int readTimeout,
            int connectionDeadline,
            int shutdownGrace,
            boolean secured) {

        System.out.println(
                "========================================"
        );

        System.out.println(
                " DSLA PHASE 6 - DISTRIBUTED WORKER"
        );

        System.out.println(
                "========================================"
        );

        System.out.println(
                "Worker ID: " + server.workerId()
        );

        System.out.println(
                "Process ID: "
                + ProcessHandle.current().pid()
        );

        System.out.println(
                "Protocol version: "
                + ProtocolConstants.VERSION
        );

        System.out.println(
                "Bind address: "
                + address.getHostAddress()
        );

        System.out.println(
                "Listening port: "
                + server.port()
        );

        System.out.println(
                "Concurrent handlers: "
                + handlers
        );

        System.out.println(
                "Queue capacity: "
                + queueCapacity
        );

        System.out.println(
                "Maximum task parallelism: "
                + maxParallelism
        );

        System.out.println(
                "Read timeout (ms): "
                + readTimeout
        );

        System.out.println(
                "Connection deadline (ms): "
                + connectionDeadline
        );

        System.out.println(
                "Shutdown grace period (ms): "
                + shutdownGrace
        );

        System.out.println(
                "Supported modes: "
                + "SEQUENTIAL, MULTITHREADED, FORK_JOIN"
        );

        System.out.println(
                secured ? "Transport: mutual TLS" : "Transport: plaintext TCP for trusted laboratory networks"
        );

        System.out.println(
                "WORKER READY"
        );

        System.out.println(
                "Press Ctrl+C to stop the worker."
        );
    }

    private static void shutdown(
            WorkerServer server,
            AtomicBoolean summaryPrinted) {

        server.close();

        if (!summaryPrinted.compareAndSet(
                false,
                true
            )) {

            return;
        }

        var statistics =
                server.snapshot();

        System.out.println(
                "\n===== WORKER SHUTDOWN SUMMARY ====="
        );

        System.out.println(
                "Worker ID: "
                + server.workerId()
        );

        System.out.println(
                "Accepted connections: "
                + statistics.acceptedConnections()
        );

        System.out.println(
                "Successful tasks: "
                + statistics.successfulTasks()
        );

        System.out.println(
                "Failed connections/tasks: "
                + statistics.failedConnections()
        );

        System.out.println(
                "Rejected connections: "
                + statistics.rejectedConnections()
        );

        System.out.println(
                "Rejected protocol messages: "
                + statistics.rejectedProtocolMessages()
        );

        System.out.println(
                "Read timeouts: "
                + statistics.readTimeouts()
        );

        System.out.println(
                "Connection deadline closures: "
                + statistics.deadlineClosures()
        );

        System.out.println(
                "Peak concurrent handlers: "
                + statistics.peakHandlers()
        );

        System.out.println(
                "Active handlers: "
                + statistics.activeHandlers()
        );

        System.out.println(
                "Queued connections: "
                + statistics.queuedConnections()
        );

        System.out.println(
                "Open connections: "
                + statistics.openConnections()
        );

        System.out.println(
                "All worker resources terminated: "
                + server.isTerminated()
        );

        System.out.println(
                "WORKER STOPPED"
        );
    }

    private static void printHelp() {

        System.out.println(
                "DSLA Distributed Worker"
        );

        System.out.println(
                "Usage:"
        );

        System.out.println(
                "WorkerMain [bindAddress] [port] "
                + "[workerId] [handlers] "
                + "[queueCapacity] [maxParallelism] "
                + "[readTimeoutMs] "
                + "[connectionDeadlineMs] "
                + "[shutdownGraceMs]"
        );

        System.out.println(
                "\nDefaults:"
        );

        System.out.println(
                "127.0.0.1 5001 worker-5001 "
                + "2 8 4 15000 30000 5000"
        );

        System.out.println(
                "\nExample:"
        );

        System.out.println(
                "WorkerMain 127.0.0.1 5001 "
                + "arqam-worker-a 2 8 4 "
                + "15000 30000 5000"
        );

        System.out.println(
                "\nSet DSLA_REQUIRE_TLS=true and configure TLS stores for authenticated transport."
        );
    }
}
