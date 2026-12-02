package com.dsla.benchmark;

import com.dsla.dataset.DatasetGenerator;
import com.dsla.model.LogEntry;
import com.dsla.parallel.MultithreadedAnalyzer.WorkerMode;
import com.dsla.reader.LogReader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BenchmarkRunnerTest {

    @TempDir
    Path tempDirectory;

    private List<LogEntry> createLogs(int count)
            throws IOException {

        Path file = tempDirectory.resolve(
            "auth_" + count + ".csv"
        );

        new DatasetGenerator().generate(
            file,
            count,
            42
        );

        return new LogReader().readLogs(
            file.toString()
        );
    }

    @Test
    void benchmarksRunnableWorkers()
            throws Exception {

        List<LogEntry> logs = createLogs(100);

        BenchmarkRunner runner =
                new BenchmarkRunner(1, 2, 5);

        BenchmarkResult result = runner.benchmark(
            "test.csv",
            logs,
            4,
            WorkerMode.RUNNABLE
        );

        assertEquals(100, result.getRecords());

        assertEquals(4, result.getActualThreads());

        assertEquals(2, result.getMeasuredRuns());

        assertTrue(result.isResultsMatch());

        assertTrue(result.getSpeedup() > 0);

        assertTrue(result.getSequentialMedian() > 0);

        assertTrue(result.getParallelMedian() > 0);
    }

    @Test
    void benchmarksThreadSubclassWorkers()
            throws Exception {

        List<LogEntry> logs = createLogs(100);

        BenchmarkRunner runner =
                new BenchmarkRunner(0, 2, 5);

        BenchmarkResult result = runner.benchmark(
            "test.csv",
            logs,
            4,
            WorkerMode.THREAD
        );

        assertEquals(
            "THREAD",
            result.getWorkerMode()
        );

        assertTrue(result.isResultsMatch());
    }

    @Test
    void benchmarksMultipleConfigurations()
            throws Exception {

        List<LogEntry> logs = createLogs(100);

        BenchmarkRunner runner =
                new BenchmarkRunner(0, 1, 5);

        List<BenchmarkResult> results =
                runner.benchmarkAll(
                    "test.csv",
                    logs,
                    new int[]{1, 2},
                    new WorkerMode[]{
                        WorkerMode.RUNNABLE,
                        WorkerMode.THREAD
                    }
                );

        assertEquals(4, results.size());

        assertTrue(
            results.stream()
                .allMatch(
                    BenchmarkResult::isResultsMatch
                )
        );
    }

    @Test
    void handlesMoreRequestedWorkersThanRecords()
            throws Exception {

        List<LogEntry> logs = createLogs(3);

        BenchmarkResult result =
                new BenchmarkRunner(0, 1, 5)
                    .benchmark(
                        "small.csv",
                        logs,
                        8,
                        WorkerMode.RUNNABLE
                    );

        assertEquals(8, result.getRequestedThreads());

        assertEquals(3, result.getActualThreads());

        assertTrue(result.isResultsMatch());
    }

    @Test
    void rejectsEmptyDatasetAndInvalidSettings() {

        assertThrows(
            IllegalArgumentException.class,
            () -> new BenchmarkRunner(-1, 5, 5)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> new BenchmarkRunner(0, 1, 5)
                .benchmark(
                    "empty.csv",
                    List.of(),
                    4,
                    WorkerMode.RUNNABLE
                )
        );
    }
}