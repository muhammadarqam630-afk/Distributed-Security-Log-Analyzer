package com.dsla.benchmark;

import com.dsla.dataset.DatasetGenerator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BenchmarkCliTest {

    @TempDir
    Path tempDirectory;

    @Test
    void recognizesNewCommandsAndPreservesLegacyMode() {

        assertTrue(
            BenchmarkCli.handles(
                new String[]{"generate"}
            )
        );

        assertTrue(
            BenchmarkCli.handles(
                new String[]{"parallel"}
            )
        );

        assertTrue(
            BenchmarkCli.handles(
                new String[]{"benchmark"}
            )
        );

        assertTrue(
            BenchmarkCli.handles(
                new String[]{"--help"}
            )
        );

        assertFalse(
            BenchmarkCli.handles(
                new String[]{
                    "datasets/sample/auth_sample.csv"
                }
            )
        );

        assertFalse(
            BenchmarkCli.handles(
                new String[]{}
            )
        );
    }

    @Test
    void cliIntegratesBenchmarkCommand()
            throws Exception {

        Path dataset =
                tempDirectory.resolve("test.csv");

        Path output =
                tempDirectory.resolve("reports");

        new DatasetGenerator().generate(
            dataset,
            100,
            42
        );

        BenchmarkCli cli = new BenchmarkCli();

        cli.execute(new String[]{
            "benchmark",
            output.toString(),
            "0",
            "1",
            "1,2",
            "RUNNABLE,THREAD",
            dataset.toString()
        });

        Path summary =
                output.resolve(
                    "benchmark-summary.csv"
                );

        Path raw =
                output.resolve(
                    "benchmark-raw.csv"
                );

        Path markdown =
                output.resolve(
                    "benchmark-report.md"
                );

        assertTrue(Files.exists(summary));

        assertTrue(Files.exists(raw));

        assertTrue(Files.exists(markdown));

        List<String> summaryLines =
                Files.readAllLines(summary);

        assertEquals(5, summaryLines.size());

        assertTrue(
            summaryLines.stream()
                .skip(1)
                .allMatch(
                    line -> line.endsWith(",true")
                )
        );

        List<String> rawLines =
                Files.readAllLines(raw);

        assertEquals(5, rawLines.size());

        String report =
                Files.readString(markdown);

        assertTrue(
            report.contains("Performance Results")
        );

        assertTrue(
            report.contains("PASS")
        );
    }
}