package com.dsla.benchmark.phase5;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class ForkJoinReportExporterTest {

    @TempDir
    Path directory;

    private FourModeBenchmark.Experiment sample() {

        List<FourModeBenchmark.Measurement> rows =
                new ArrayList<>();

        for (var mode :
                FourModeBenchmark.Mode.values()) {

            rows.add(
                new FourModeBenchmark.Measurement(
                    mode,
                    1,
                    mode ==
                        FourModeBenchmark.Mode.SEQUENTIAL
                        ? 1
                        : mode ==
                            FourModeBenchmark.Mode.PRODUCER_CONSUMER
                            ? 5 : 4,
                    25,
                    mode ==
                        FourModeBenchmark.Mode.FORK_JOIN
                        ? 3 : -1,
                    mode ==
                        FourModeBenchmark.Mode.FORK_JOIN
                        ? 8 : -1
                )
            );
        }

        return new FourModeBenchmark.Experiment(
            "sample.csv",
            1000,
            new FourModeBenchmark.Settings(
                4, 128, 128, 5, 0, 1
            ),
            rows
        );
    }

    @Test
    void exportsAllFourFiles()
            throws Exception {

        new ForkJoinReportExporter().export(
            List.of(sample()),
            directory
        );

        for (String name : List.of(
                "phase5-summary.csv",
                "phase5-raw.csv",
                "best-thresholds.csv",
                "phase5-report.md")) {

            assertTrue(
                Files.exists(directory.resolve(name))
            );
        }
    }

    @Test
    void exportsOneRowPerProcessingMode()
            throws Exception {

        new ForkJoinReportExporter().export(
            List.of(sample()),
            directory
        );

        assertEquals(
            5,
            Files.readAllLines(
                directory.resolve("phase5-summary.csv")
            ).size()
        );

        assertEquals(
            5,
            Files.readAllLines(
                directory.resolve("phase5-raw.csv")
            ).size()
        );
    }

    @Test
    void exportsAdvancedMetricsAndUndefinedValues()
            throws Exception {

        new ForkJoinReportExporter().export(
            List.of(sample()),
            directory
        );

        String text = Files.readString(
            directory.resolve("phase5-summary.csv")
        );

        assertTrue(text.contains("karp_flatt"));
        assertTrue(text.contains("overhead_ms"));
        assertTrue(text.contains("amdahl_20"));
        assertTrue(text.contains("NA"));
    }
}