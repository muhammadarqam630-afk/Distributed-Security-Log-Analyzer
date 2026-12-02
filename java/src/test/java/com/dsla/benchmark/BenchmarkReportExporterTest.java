package com.dsla.benchmark;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BenchmarkReportExporterTest {

    @TempDir
    Path tempDirectory;

    private BenchmarkResult sampleResult() {

        return new BenchmarkResult(
            "sample.csv",
            1000,
            "RUNNABLE",
            4,
            4,
            2,
            new double[]{100, 110, 120},
            new double[]{20, 25, 30},
            true
        );
    }

    @Test
    void createsAllThreeReportFormats()
            throws IOException {

        Path output = tempDirectory.resolve("reports");

        new BenchmarkReportExporter().exportAll(
            List.of(sampleResult()),
            output
        );

        assertTrue(
            Files.exists(
                output.resolve("benchmark-summary.csv")
            )
        );

        assertTrue(
            Files.exists(
                output.resolve("benchmark-raw.csv")
            )
        );

        assertTrue(
            Files.exists(
                output.resolve("benchmark-report.md")
            )
        );
    }

    @Test
    void summaryContainsMetricsAndRawContainsAllRuns()
            throws IOException {

        Path output = tempDirectory.resolve("reports");

        new BenchmarkReportExporter().exportAll(
            List.of(sampleResult()),
            output
        );

        List<String> summary = Files.readAllLines(
            output.resolve("benchmark-summary.csv")
        );

        assertEquals(2, summary.size());

        assertTrue(
            summary.get(0).contains("speedup")
        );

        assertTrue(
            summary.get(0).contains("efficiency_percent")
        );

        assertTrue(
            summary.get(1).endsWith(",true")
        );

        List<String> raw = Files.readAllLines(
            output.resolve("benchmark-raw.csv")
        );

        assertEquals(4, raw.size());

        assertTrue(raw.get(1).contains("100.000000"));

        assertTrue(raw.get(3).contains("120.000000"));
    }

    @Test
    void markdownContainsMethodologyAndValidation()
            throws IOException {

        Path output =
                tempDirectory.resolve("report.md");

        new BenchmarkReportExporter().exportMarkdown(
            List.of(sampleResult()),
            output
        );

        String report = Files.readString(output);

        assertTrue(
            report.contains("Benchmark Methodology")
        );

        assertTrue(
            report.contains("Performance Results")
        );

        assertTrue(report.contains("PASS"));

        assertTrue(
            report.contains("Available logical processors")
        );
    }
}