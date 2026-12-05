package com.dsla.benchmark.phase4;

import com.dsla.synchronization.CounterMode;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class SynchronizationBenchmarkTest {

    @TempDir
    Path directory;

    @Test
    void safeCounterBenchmarkPreservesCorrectness()
            throws Exception {

        var result =
            new SynchronizationBenchmark().benchmark(
                CounterMode.ATOMIC,
                4,
                4000,
                0,
                2
            );

        assertEquals(2, result.correctRuns());

        assertEquals(0, result.totalLostUpdates());

        assertTrue(result.medianMillis() > 0);

        assertTrue(result.speedup() > 0);
    }

    @Test
    void unsafeCounterIsExcludedFromQualifiedSpeedup()
            throws Exception {

        var result =
            new SynchronizationBenchmark().benchmark(
                CounterMode.UNSAFE,
                4,
                4000,
                0,
                2
            );

        assertTrue(Double.isNaN(result.speedup()));

        assertTrue(Double.isNaN(result.efficiency()));
    }

    @Test
    void rejectsUnevenWorkload() {

        assertThrows(
            IllegalArgumentException.class,

            () -> new SynchronizationBenchmark()
                .benchmark(
                    CounterMode.ATOMIC,
                    3,
                    100,
                    0,
                    1
                )
        );
    }

    @Test
    void exportsAllReportFormats()
            throws Exception {

        SynchronizationBenchmark benchmark =
                new SynchronizationBenchmark();

        var result = benchmark.benchmark(
            CounterMode.ATOMIC,
            2,
            1000,
            0,
            2
        );

        benchmark.export(
            List.of(result),
            directory
        );

        assertTrue(
            Files.exists(
                directory.resolve(
                    "synchronization-summary.csv"
                )
            )
        );

        assertEquals(
            3,
            Files.readAllLines(
                directory.resolve(
                    "synchronization-raw.csv"
                )
            ).size()
        );

        assertTrue(
            Files.exists(
                directory.resolve(
                    "synchronization-report.md"
                )
            )
        );
    }
}