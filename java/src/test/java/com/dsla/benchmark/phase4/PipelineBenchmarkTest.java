package com.dsla.benchmark.phase4;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.sequential.SequentialAnalyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class PipelineBenchmarkTest {

    @TempDir
    Path directory;

    private List<LogEntry> logs() {

        List<LogEntry> records =
                new ArrayList<>();

        for (int i = 0; i < 20; i++) {

            records.add(
                new LogEntry(
                    "2026-12-05 10:00:00",
                    "203.0.113.50",
                    "admin",
                    "FAILED"
                )
            );
        }

        return records;
    }

    private PipelineAnalyzer testAdapter() {

        return (input, workers, capacity) ->
            new SequentialAnalyzer(5).analyze(input);
    }

    @Test
    void recordsAllThreeAnalysisModes()
            throws Exception {

        PipelineBenchmark benchmark =
                new PipelineBenchmark(testAdapter());

        var result = benchmark.benchmark(
            "test.csv",
            logs(),
            4,
            16,
            0,
            2
        );

        assertEquals(20, result.records());

        assertEquals(2, result.measurements().size());

        assertTrue(result.sequentialMedian() > 0);

        assertTrue(result.parallelMedian() > 0);

        assertTrue(result.pipelineMedian() > 0);
    }

    @Test
    void rejectsIncorrectPipelineResults() {

        PipelineBenchmark benchmark =
                new PipelineBenchmark(
                    (logs, workers, capacity) ->
                        new AnalysisResult()
                );

        assertThrows(
            IllegalStateException.class,

            () -> benchmark.benchmark(
                "test.csv",
                logs(),
                4,
                16,
                0,
                1
            )
        );
    }

    @Test
    void rejectsInvalidQueueCapacity() {

        PipelineBenchmark benchmark =
                new PipelineBenchmark(testAdapter());

        assertThrows(
            IllegalArgumentException.class,

            () -> benchmark.benchmark(
                "test.csv",
                logs(),
                4,
                0,
                0,
                1
            )
        );
    }

    @Test
    void exportsActualMeasurementRows()
            throws Exception {

        PipelineBenchmark benchmark =
                new PipelineBenchmark(testAdapter());

        var result = benchmark.benchmark(
            "test.csv",
            logs(),
            4,
            16,
            0,
            2
        );

        new PipelineReportExporter().export(
            List.of(result),
            directory
        );

        assertEquals(
            2,
            Files.readAllLines(
                directory.resolve("pipeline-summary.csv")
            ).size()
        );

        assertEquals(
            3,
            Files.readAllLines(
                directory.resolve("pipeline-raw.csv")
            ).size()
        );

        assertTrue(
            Files.exists(
                directory.resolve("pipeline-report.md")
            )
        );
    }
}