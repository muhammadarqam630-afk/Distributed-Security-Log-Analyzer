package com.dsla.desktop.backend;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import com.dsla.forkjoin.ForkJoinAnalyzer;
import com.dsla.model.LogEntry;
import com.dsla.mpi.MpiSecurity;
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DesktopBackendTest {
    @Test void receivesLiveLocalWorkerEvidenceFromChildProcess() throws Exception {
        Path root = Path.of("").toAbsolutePath().getParent();
        Path dataset = root.resolve("datasets/sample/auth_sample.csv");
        var request = new RunRequest(Engine.DISTRIBUTED, dataset, 2, 2, 2, 5,
                16, 16, 60, null, null, 256, "python");
        var samples = new ArrayList<WorkerSnapshot>();
        var result = new RunController(root).execute(request, new RunController.Cancellation(),
                line -> {}, samples::add);
        var finalSample = samples.get(samples.size() - 1);
        assertTrue(finalSample.finished());
        assertEquals(2, finalSample.workers().size());
        assertTrue(finalSample.successfulProbes() > 0);
        assertEquals(7, finalSample.progress().completed());
        assertEquals(8, Files.readAllLines(result.directory().resolve("worker-attempts.csv")).size());
        assertEquals(com.dsla.finalbench.ComparisonMain.reference(dataset, 5), result.securityHash());
    }
    @Test void publishesVerifiedReportsThroughTheDesktopJob() throws Exception {
        Path root = Path.of("").toAbsolutePath().getParent();
        Path dataset = root.resolve("datasets/sample/auth_sample.csv");
        String reference = com.dsla.finalbench.ComparisonMain.reference(dataset, 5);
        for (Engine engine : List.of(Engine.SEQUENTIAL, Engine.MULTITHREADED, Engine.PRODUCER_CONSUMER,
                Engine.FORK_JOIN, Engine.ADVANCED_DETECTION, Engine.DISTRIBUTED)) {
            Path output = Files.createDirectory(dir.resolve(engine.name()));
            Path request = output.resolve("request.properties");
            new RunRequest(engine, dataset, 2, 2, 2, 5, 16, 16, 60, null, null, 256, "python").save(request);
            AnalysisJob.main(new String[]{request.toString()});
            Properties metadata = new Properties();
            try (var reader = Files.newBufferedReader(output.resolve("verified.properties"))) {
                metadata.load(reader);
            }
            assertEquals(engine.name(), metadata.getProperty("engine"));
            if (engine != Engine.ADVANCED_DETECTION) assertEquals(reference, metadata.getProperty("security_sha256"));
            assertEquals(112, ReportSnapshot.parse(Files.readString(output.resolve("security.txt"))
                    .replace("\r\n", "\n")).total());
        }
    }

    @Test void liveBenchmarkRecordsMatchingResultsAndBothTimingScopes() throws Exception {
        Path root = Path.of("").toAbsolutePath().getParent();
        Path dataset = root.resolve("datasets/sample/auth_sample.csv");
        var request = new RunRequest(Engine.SEQUENTIAL, dataset, 2, 2, 2, 5, 16, 16, 60, null, null, 256, "python");
        var result = DesktopBenchmark.run(new RunController(root), request, List.of(Engine.FORK_JOIN),
                0, 1, new RunController.Cancellation(), status -> {}, console -> {});
        assertEquals(112, result.records());
        assertEquals(2, result.samples().size());
        assertEquals(2, result.summaries().size());
        assertTrue(result.samples().stream().allMatch(sample ->
                sample.analysisMillis() > 0 && sample.wallMillis() > sample.analysisMillis()));
        assertEquals("desktop_parsed_to_global", result.analysisTimingScope());
    }

    @Test void missingPythonCommandIsReportedBeforeMpiLaunch() {
        Path missing = dir.resolve("missing-python");
        var failure = assertThrows(IOException.class, () -> ProcessSupport.resolvePython(missing.toString()));
        assertTrue(failure.getMessage().contains("working Python"));
    }

    @Test void windowsReportPreservesAdvancedAlertFields() throws Exception {
        var result = new com.dsla.model.AnalysisResult();
        result.addAlert(new com.dsla.model.SecurityAlert("PASSWORD_SPRAY", "192.0.2.1",
                3, "HIGH", "Distinct users", 65));
        String report = new com.dsla.report.ReportGenerator().generateReport(result).replace("\n", "\r\n");
        var parsed = ReportSnapshot.parse(report);
        assertEquals(65, parsed.alerts().get(0).riskScore().orElseThrow());
        assertEquals("192.0.2.1", parsed.alerts().get(0).target().orElseThrow());
    }
    @TempDir Path dir;
    private RunRequest request() throws IOException {
        Path input=dir.resolve("sample data.csv");Files.writeString(input,"timestamp,ip,username,status\n");
        return new RunRequest(Engine.SEQUENTIAL,input,4,4,2,5,1024,128,60,null,null,256,"python");
    }
    @Test void requestRoundTrip() throws Exception {var r=request();Path path=dir.resolve("request.properties");r.save(path);assertEquals(r,RunRequest.load(path));}
    @Test void rejectsMissingInput() {assertThrows(IllegalArgumentException.class,()->new RunRequest(Engine.SEQUENTIAL,dir.resolve("missing.csv"),4,4,2,5,1024,128,60,null,null,256,"python"));}
    @Test void rejectsOutOfRangeThreads() throws Exception {var r=request();assertThrows(IllegalArgumentException.class,()->new RunRequest(r.engine(),r.dataset(),17,4,2,5,1024,128,60,null,null,256,"python"));}
    @Test void rejectsNonPowerOfTwoBlock() throws Exception {var r=request();assertThrows(IllegalArgumentException.class,()->new RunRequest(r.engine(),r.dataset(),4,4,2,5,1024,128,60,null,null,96,"python"));}
    @Test void missingCudaIsNotCpuFallback() throws Exception {var r=request();assertThrows(IllegalArgumentException.class,()->r.withEngine(Engine.CUDA));}
    @Test void cancellationIsPersistent() throws Exception {var t=new RunController.Cancellation();assertFalse(t.requested());t.check();t.cancel();assertTrue(t.requested());assertThrows(InterruptedException.class,t::check);}
    @Test void advancedDetectionRunsThroughDesktopController() throws Exception {
        Path root = Path.of("").toAbsolutePath().getParent();
        Path input = Path.of(getClass().getResource("/phase-13/advanced-scenarios.csv").toURI());
        var request = new RunRequest(Engine.ADVANCED_DETECTION, input, 4, 4, 2, 2,
                1024, 128, 60, null, null, 256, "python");
        var result = new RunController(root).execute(request, new RunController.Cancellation(), line -> {});
        assertEquals(12, result.snapshot().total());
        assertEquals(4L, result.snapshot().alerts().stream().filter(alert -> alert.riskScore().isPresent()).count());
    }
    @Test void medianPreservesInputAndRejectsBadTime(){double[] data={8,2,4,6};assertEquals(5,DesktopBenchmark.median(data));assertArrayEquals(new double[]{8,2,4,6},data);assertThrows(IllegalArgumentException.class,()->DesktopBenchmark.median(new double[]{Double.NaN}));}
    @Test void parallelSecurityCombinesFailuresAcrossWorkersAndPreservesInvalidCounts() throws Exception {
        var logs = List.of(
                new LogEntry("2026-12-10 00:00:11", "ip", "user", "FAILED"),
                new LogEntry("2026-02-30 00:00:00", "ip", "user", "FAILED"),
                new LogEntry("2026-12-10 00:00:12", "ip", "user", "SUCCESS"),
                new LogEntry("bad-date", "ip", "user", "SUCCESS"),
                new LogEntry("2026-12-10 00:00:10", "ip", "user", "FAILED"));
        var expected = new SequentialAnalyzer(2).analyze(logs, 1);
        assertEquals(3, expected.getInvalidLogs());
        assertEquals(3, expected.getAlerts().size());
        for (var mode : MultithreadedAnalyzer.WorkerMode.values()) {
            MpiSecurity.requireMatch(expected, new MultithreadedAnalyzer(2, mode).analyzeSecurity(logs, 1, 2));
        }
        for (var mode : ProducerConsumerAnalyzer.BufferMode.values()) {
            MpiSecurity.requireMatch(expected, new ProducerConsumerAnalyzer(2, 2, mode).analyzeSecurity(logs, 1, 2));
        }
        MpiSecurity.requireMatch(expected, new ForkJoinAnalyzer(2, 1, 2).analyze(logs, 1));
    }
    @Test void batchedAnalysisMatchesUnbatchedAlertsWithUnsortedCrossBatchFailures() throws Exception {
        Path input = dir.resolve("large-style.csv");
        Files.writeString(input, """
                timestamp,ip,username,status
                2026-12-10 00:01:00,ip,user,FAILED
                bad-date,ip,user,FAILED
                2026-12-10 00:00:00,ip,user,FAILED
                2026-12-10 00:10:00,other,account,FAILED
                2026-12-10 00:00:59,ip,user,FAILED
                malformed row
                2026-12-10 00:01:00,ip,user,FAILED
                2026-12-10 00:10:01,other,account,FAILED
                2026-12-10 00:10:02,other,account,FAILED
                2026-12-10 00:00:02,ip,other,SUCCESS
                """);
        var reader = new com.dsla.reader.LogReader();
        var logs = reader.readLogs(input.toString());
        var expected = new SequentialAnalyzer(3).analyze(logs, reader.getInvalidRecords());
        assertEquals(4, expected.getAlerts().stream().filter(a -> a.getRule().equals("BRUTE_FORCE_BURST"))
                .mapToInt(a -> a.getFailedAttempts()).max().orElseThrow());
        for (Engine engine : List.of(Engine.SEQUENTIAL, Engine.MULTITHREADED, Engine.PRODUCER_CONSUMER, Engine.FORK_JOIN)) {
            var request = new RunRequest(engine, input, 2, 2, 1, 3, 1, 2, 60, null, null, 256, "py");
            MpiSecurity.requireMatch(expected, LargeDatasetAnalysis.run(request, dir, 2));
        }
        try (var files = Files.list(dir)) {
            assertEquals(List.of(input), files.toList());
        }
    }
    @Test void duplicateWorkerEndpointsRejected()throws Exception{Path p=dir.resolve("workers.tsv");Files.writeString(p,"a\t127.0.0.1\t9000\t1\nb\t127.0.0.1\t9000\t1\n");assertThrows(IOException.class,()->LocalWorkers.read(p));}
    @Test void workerConfigAcceptsBomAndComments()throws Exception{Path p=dir.resolve("workers.tsv");Files.writeString(p,"\uFEFF# config\na\t127.0.0.1\t9000\t1\n");assertEquals(1,LocalWorkers.read(p).size());assertEquals("a",LocalWorkers.read(p).get(0).id());}
    @Test void reportParserUsesExistingGenerator()throws Exception{var r=new com.dsla.model.AnalysisResult();r.incrementSuccessfulLogins();r.incrementInvalidLogs();String text=new com.dsla.report.ReportGenerator().generateReport(r);var result=ReportSnapshot.parse(text);assertEquals(2,result.total());assertEquals(1,result.valid());assertEquals(1,result.invalid());assertEquals(0,result.alertCount());}
    @Test void reportParserRejectsCorruptTotals()throws Exception{var r=new com.dsla.model.AnalysisResult();r.incrementSuccessfulLogins();String text=new com.dsla.report.ReportGenerator().generateReport(r);assertThrows(IOException.class,()->ReportSnapshot.parse(text.replace("Total Logs: 1","Total Logs: 99")));}
    @Test void reportParserRejectsMissingAlerts()throws Exception{var r=new com.dsla.model.AnalysisResult();String text=new com.dsla.report.ReportGenerator().generateReport(r);assertThrows(IOException.class,()->ReportSnapshot.parse(text.replace("Total Alerts: 0","Total Alerts: 2")));}
}
