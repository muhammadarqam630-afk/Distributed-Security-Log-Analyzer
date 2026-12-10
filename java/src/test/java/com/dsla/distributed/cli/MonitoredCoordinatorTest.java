package com.dsla.distributed.cli;

import com.dsla.distributed.worker.WorkerServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(15)
class MonitoredCoordinatorTest {
    @TempDir
    Path directory;

    @Test
    void monitorsLocalWorkersAndRestoresCompletedTasksOnRestart() throws Exception {
        var loopback = InetAddress.getByName("127.0.0.1");
        var input = directory.resolve("auth.csv");
        Files.writeString(input, """
                timestamp,ip,username,status
                2026-01-01 10:00:00,192.0.2.1,alice,FAILED
                2026-01-01 10:00:01,192.0.2.1,alice,FAILED
                """);
        try (var offline = new ServerSocket(0, 1, loopback);
             var server = new WorkerServer("healthy", loopback, 0, 2, 8, 4, 1000, 3000, 500)) {
            server.start();
            String workers = "unresponsive@127.0.0.1:" + offline.getLocalPort()
                    + ",healthy@127.0.0.1:" + server.port();
            String[] args = {"--dataset", input.toString(), "--workers", workers, "--mode", "SEQUENTIAL",
                    "--partition-size", "1", "--failure-threshold", "2", "--verify", "--monitor-workers",
                    "--heartbeat-interval-ms", "25", "--heartbeat-timeout-ms", "1000", "--worker-wait-ms", "3000",
                    "--connect-timeout-ms", "100", "--read-timeout-ms", "150", "--operation-timeout-ms", "500",
                    "--checkpoint-dir", directory.resolve("checkpoints").toString(),
                    "--job-id", UUID.randomUUID().toString()};
            String first = run(args);
            assertTrue(first.contains("Structured security equivalence: true"));
            assertTrue(first.contains("Restored checkpoint responses: 0"));
            assertTrue(first.contains("Successful worker IDs: [healthy]"));

            String second = run(args);
            assertTrue(second.contains("Structured security equivalence: true"));
            assertTrue(second.contains("Restored checkpoint responses: 2"));
            assertTrue(second.contains("Total attempts: 0"));
        }
    }

    private static String run(String[] args) throws Exception {
        var capture = new ByteArrayOutputStream();
        try (var output = new PrintStream(capture, true, StandardCharsets.UTF_8)) {
            CoordinatorMain.run(args, output);
        }
        return capture.toString(StandardCharsets.UTF_8);
    }
}
