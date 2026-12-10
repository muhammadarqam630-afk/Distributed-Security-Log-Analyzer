package com.dsla.desktop.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DesktopBoundaryTest {
    @Test void processTailIsBoundedAndAllowsMissingLogs() throws IOException {
        Path log = folder.resolve("console.txt");
        assertEquals("", ProcessSupport.tail(log, 10));
        Files.writeString(log, "abcdefghij12345");
        assertEquals("[Earlier output omitted]\n12345", ProcessSupport.tail(log, 5));
    }

    @Test void rejectsOversizedWorkerTelemetry() throws IOException {
        Path file = folder.resolve(WorkerSnapshotFile.NAME);
        Files.writeString(file, "x".repeat(32769));
        assertThrows(IOException.class, () -> WorkerSnapshotFile.read(file));
    }

    @Test void workerSnapshotReplacesPreviousObservation() throws Exception {
        var progress = new com.dsla.distributed.scheduler.DistributedScheduler.Progress(1, 0, 0, 0, 0, 0);
        var first = new WorkerSnapshot(java.time.Instant.EPOCH, java.util.List.of(), progress, 1, 0, false);
        var second = new WorkerSnapshot(java.time.Instant.EPOCH.plusSeconds(1), java.util.List.of(), progress, 2, 0, true);
        WorkerSnapshotFile.write(folder, first);
        WorkerSnapshotFile.write(folder, second);
        assertEquals(second, WorkerSnapshotFile.read(folder.resolve(WorkerSnapshotFile.NAME)));
    }

    @Test void benchmarkExportCarriesScopeAndDoesNotOverwrite() throws IOException {
        var sample = new DesktopBenchmark.Sample(Engine.SEQUENTIAL, 1, 2.5, 1.25, "input", "output", folder);
        var result = new DesktopBenchmark.Result(java.util.List.of(sample), java.util.List.of(), 3, 2, "input", "output", "desktop_batched_analysis");
        Path destination = folder.resolve("benchmark.csv");
        result.export(destination);
        assertTrue(Files.readString(destination).contains("SEQUENTIAL,1,3,2,desktop_child_end_to_end,2.500000,input,output,desktop_batched_analysis,1.250000"));
        assertThrows(java.nio.file.FileAlreadyExistsException.class, () -> result.export(destination));
    }

    @Test void rejectsNonFiniteElapsedTime() {
        String report = new com.dsla.report.ReportGenerator().generateReport(new com.dsla.model.AnalysisResult());
        String broken = report.replaceAll("Execution Time: .*", "Execution Time: Infinity ms");
        assertThrows(IOException.class, () -> ReportSnapshot.parse(broken));
    }

    @Test void rejectsNonsequentialAlertNumbers() {
        var result = new com.dsla.model.AnalysisResult();
        result.addAlert(new com.dsla.model.SecurityAlert("RULE", "alice", 1, "HIGH", "test"));
        String report = new com.dsla.report.ReportGenerator().generateReport(result);
        assertThrows(IOException.class, () -> ReportSnapshot.parse(report.replace("1. [HIGH]", "2. [HIGH]")));
    }

    @Test void preservesExistingRequestWhenSavingAgain() throws Exception {
        var input = Files.createFile(folder.resolve("with spaces.csv"));
        var request = new RunRequest(Engine.SEQUENTIAL, input, 1, 1, 1, 1, 1, 1, 10, null, null, 32, "python");
        var file = folder.resolve("request.properties");
        request.save(file);
        assertThrows(java.nio.file.FileAlreadyExistsException.class, () -> request.save(file));
        assertEquals(request, RunRequest.load(file));
    }

    @Test void rejectsNewlineInExecutableSetting() throws IOException {
        var input = Files.createFile(folder.resolve("input.csv"));
        assertThrows(IllegalArgumentException.class, () -> new RunRequest(Engine.SEQUENTIAL, input, 1, 1, 1, 1,
                1, 1, 10, null, null, 32, "python\nunexpected"));
    }

    @TempDir Path folder;

    @Test void acceptsSupportedMaximumRuntimeSettings() throws IOException {
        var input = Files.createFile(folder.resolve("input.csv"));
        var request = new RunRequest(Engine.SEQUENTIAL, input, 16, 16, 4, 1_000_000,
                4096, 65536, 1800, null, null, 1024, "python");
        assertEquals(4096, request.chunk());
        assertEquals(65536, request.queue());
        assertEquals(1800, request.timeoutSeconds());
    }
}
