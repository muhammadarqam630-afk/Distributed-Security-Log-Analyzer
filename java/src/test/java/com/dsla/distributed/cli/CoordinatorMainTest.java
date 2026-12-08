package com.dsla.distributed.cli;

import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.scheduler.TaskExecutionException;
import com.dsla.distributed.worker.WorkerServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(40)
class CoordinatorMainTest {
    private String[] options(String... additional) {
        var args = new ArrayList<>(List.of("--dataset", "input.csv", "--workers", "a@127.0.0.1:5001"));
        args.addAll(List.of(additional));
        return args.toArray(String[]::new);
    }
    @Test void helpWorksWithoutConnecting() throws Exception {
        var output = new ByteArrayOutputStream();
        CoordinatorMain.run(new String[]{"--help"}, new PrintStream(output, true, StandardCharsets.UTF_8));
        assertTrue(output.toString(StandardCharsets.UTF_8).contains("--workers"));
    }
    @Test void parsesDefaultsAndRegistry() {
        var parsed = CoordinatorMain.parse(options());
        assertEquals("input.csv", parsed.dataset());
        assertEquals(1, parsed.registry().size());
        assertEquals(ProcessingMode.FORK_JOIN, parsed.configuration().mode());
        assertEquals(1024, parsed.configuration().partitionSize());
        assertFalse(parsed.verify());
    }
    @Test void parsesExplicitSettingsAndFlags() {
        var parsed = CoordinatorMain.parse(options("--mode", "multithreaded", "--partition-size", "17",
                "--parallelism", "2", "--task-threshold", "3", "--failure-threshold", "4",
                "--concurrency", "2", "--max-attempts", "2", "--retry-delay-ms", "0",
                "--connect-timeout-ms", "500", "--read-timeout-ms", "1000", "--operation-timeout-ms", "2000",
                "--verify", "--attempts", "--report", "output.txt"));
        assertEquals(ProcessingMode.MULTITHREADED, parsed.configuration().mode());
        assertEquals(17, parsed.configuration().partitionSize());
        assertEquals(4, parsed.configuration().failureThreshold());
        assertEquals(2, parsed.configuration().retryPolicy().maxAttempts());
        assertEquals(2000, parsed.configuration().operationTimeoutMs());
        assertTrue(parsed.verify());
        assertTrue(parsed.attempts());
        assertEquals(Path.of("output.txt"), parsed.report());
    }
    @Test void sequentialModeDefaultsToOneLocalWorker() {
        assertEquals(1, CoordinatorMain.parse(options("--mode", "SEQUENTIAL")).configuration().workerParallelism());
    }
    @Test void rejectsUnknownRepeatedAndMissingOptions() {
        assertThrows(IllegalArgumentException.class, () -> CoordinatorMain.parse(options("--unknown")));
        assertThrows(IllegalArgumentException.class, () -> CoordinatorMain.parse(options("--verify", "--verify")));
        assertThrows(IllegalArgumentException.class, () -> CoordinatorMain.parse(options("--mode", "--verify")));
        assertThrows(IllegalArgumentException.class, () -> CoordinatorMain.parse(options("--dataset", "other.csv")));
        assertThrows(IllegalArgumentException.class, () -> CoordinatorMain.parse(new String[]{"--dataset", "input.csv"}));
    }
    @Test void rejectsInvalidModeAndNumericConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> CoordinatorMain.parse(options("--mode", "unknown")));
        assertThrows(IllegalArgumentException.class, () -> CoordinatorMain.parse(options("--partition-size", "0")));
        assertThrows(IllegalArgumentException.class, () -> CoordinatorMain.parse(options("--parallelism", "abc")));
    }
    @Test void refusesToOverwriteDataset() throws Exception {
        var file = Files.createTempFile("dsla-input", ".csv");
        try {
            Files.writeString(file, "timestamp,ip,username,status\n", StandardCharsets.UTF_8);
            assertThrows(IllegalArgumentException.class, () -> CoordinatorMain.run(new String[]{
                    "--dataset", file.toString(), "--workers", "a@127.0.0.1:5001", "--report", file.toString()}, System.out));
            assertEquals("timestamp,ip,username,status\n", Files.readString(file));
        } finally { Files.deleteIfExists(file); }
    }
    private WorkerServer server() throws Exception {
        return new WorkerServer("cli-worker", InetAddress.getByAddress(new byte[]{127,0,0,1}), 0,
                2, 8, 4, 3000, 10000, 1000);
    }
    private void writeDataset(Path input) throws Exception {
        Files.writeString(input, "timestamp,ip,username,status\n"
                + "2026-12-07 10:00:00,ip,admin,FAILED\n"
                + "2026-12-07 10:00:01,ip,admin,FAILED\n"
                + "bad,row\n", StandardCharsets.UTF_8);
    }
    @Test void realCliProducesVerifiedSecurityReport() throws Exception {
        var directory = Files.createTempDirectory("dsla-cli");
        var input = directory.resolve("input.csv");
        var report = directory.resolve("report.txt");
        try (var worker = server()) {
            worker.start();
            writeDataset(input);
            var output = new ByteArrayOutputStream();
            CoordinatorMain.run(new String[]{"--dataset", input.toString(), "--workers",
                    "cli-worker@127.0.0.1:" + worker.port(), "--mode", "FORK_JOIN", "--partition-size", "1",
                    "--failure-threshold", "2", "--verify", "--attempts", "--report", report.toString()},
                    new PrintStream(output, true, StandardCharsets.UTF_8));
            var text = output.toString(StandardCharsets.UTF_8);
            assertTrue(text.contains("Structured security equivalence: true"));
            assertTrue(text.contains("DISTRIBUTED ANALYSIS COMPLETE"));
            assertTrue(text.contains("Reader invalid records: 1"));
            var saved = Files.readString(report);
            assertTrue(saved.contains("Total Logs: 3"));
            assertTrue(saved.contains("BRUTE_FORCE_BURST"));
        } finally {
            Files.deleteIfExists(report); Files.deleteIfExists(input); Files.deleteIfExists(directory);
        }
    }
    @Test void exhaustedCliDoesNotPublishSuccessOrCreateReport() throws Exception {
        var directory = Files.createTempDirectory("dsla-cli-failure");
        var input = directory.resolve("input.csv");
        var report = directory.resolve("report.txt");
        try (var worker = server()) {
            worker.start();
            int port = worker.port();
            worker.close();
            writeDataset(input);
            var output = new ByteArrayOutputStream();
            assertThrows(TaskExecutionException.class, () -> CoordinatorMain.run(new String[]{"--dataset", input.toString(),
                    "--workers", "cli-worker@127.0.0.1:" + port, "--max-attempts", "1", "--verify",
                    "--report", report.toString()}, new PrintStream(output, true, StandardCharsets.UTF_8)));
            assertFalse(Files.exists(report));
            assertFalse(output.toString(StandardCharsets.UTF_8).contains("DISTRIBUTED ANALYSIS COMPLETE"));
        } finally {
            Files.deleteIfExists(report); Files.deleteIfExists(input); Files.deleteIfExists(directory);
        }
    }
}
