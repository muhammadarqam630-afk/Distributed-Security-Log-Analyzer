package com.dsla.benchmark.phase5;

import com.dsla.model.AnalysisResult;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class FourModeBenchmarkTest {

    private List<LogEntry> logs() {

        List<LogEntry> records = new ArrayList<>();

        for (int i = 0; i < 20; i++) {

            records.add(
                new LogEntry(
                    "2026-12-06 10:00:00",
                    "203.0.113.50",
                    "admin",
                    "FAILED"
                )
            );
        }

        return records;
    }

    private ForkJoinEngine testEngine() {

        return (input, p, threshold, failure) ->
            new ForkJoinEngine.Execution(
                new SequentialAnalyzer(failure)
                    .analyze(input),
                0,
                1
            );
    }

    private FourModeBenchmark.Settings settings() {

        return new FourModeBenchmark.Settings(
            4, 16, 16, 5, 0, 2
        );
    }

    @Test
    void measuresAllFourModes()
            throws Exception {

        var result = new FourModeBenchmark(
            testEngine()
        ).benchmark(
            "test.csv", logs(), settings()
        );

        assertEquals(8, result.measurements().size());

        for (var mode :
                FourModeBenchmark.Mode.values()) {

            assertEquals(
                2, result.forMode(mode).size()
            );

            assertTrue(result.median(mode) > 0);
        }
    }

    @Test
    void countsProducerInWorkerMetrics()
            throws Exception {

        var result = new FourModeBenchmark(
            testEngine()
        ).benchmark(
            "test.csv", logs(), settings()
        );

        assertEquals(
            5,
            result.workers(
                FourModeBenchmark.Mode.PRODUCER_CONSUMER
            )
        );
    }

    @Test
    void rejectsInconsistentSecurityResults() {

        ForkJoinEngine incorrect =
            (input, p, threshold, failure) ->
                new ForkJoinEngine.Execution(
                    new AnalysisResult(), 0, 1
                );

        assertThrows(
            IllegalStateException.class,

            () -> new FourModeBenchmark(incorrect)
                .benchmark(
                    "test.csv", logs(), settings()
                )
        );
    }

    @Test
    void excludesWarmupsFromMeasurements()
            throws Exception {

        var result = new FourModeBenchmark(
            testEngine()
        ).benchmark(
            "test.csv",
            logs(),
            new FourModeBenchmark.Settings(
                2, 16, 16, 5, 2, 3
            )
        );

        assertEquals(
            12, result.measurements().size()
        );
    }

    @Test
    void rejectsInvalidSettings() {

        assertThrows(
            IllegalArgumentException.class,

            () -> new FourModeBenchmark.Settings(
                4, 0, 16, 5, 0, 2
            )
        );
    }

    @Test
    void rejectsEmptyDataset() {

        assertThrows(
            IllegalArgumentException.class,

            () -> new FourModeBenchmark(testEngine())
                .benchmark(
                    "empty.csv", List.of(), settings()
                )
        );
    }
}