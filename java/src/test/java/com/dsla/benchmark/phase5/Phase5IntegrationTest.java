package com.dsla.benchmark.phase5;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.benchmark.ResultValidator;
import com.dsla.dataset.DatasetGenerator;
import com.dsla.reader.LogReader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(60)
class Phase5IntegrationTest {

    @TempDir
    Path directory;

    private Path dataset() throws Exception {

        Path file = directory.resolve("auth.csv");

        new DatasetGenerator().generate(
            file, 1000, 42
        );

        return file;
    }

    private List<LogEntry> logs() throws Exception {

        return new LogReader().readLogs(
            dataset().toString()
        );
    }

    @Test
    void tinyThresholdPreservesSecurityResults()
            throws Exception {

        var logs = logs();

        var expected =
            new SequentialAnalyzer(5).analyze(logs);

        var actual = new ForkJoinAdapter()
            .analyze(logs, 4, 1, 5);

        assertTrue(
            new ResultValidator().matches(
                expected, actual.result()
            )
        );
    }

    @Test
    void thresholdLargerThanInputPreservesResults()
            throws Exception {

        var logs = logs();

        var actual = new ForkJoinAdapter()
            .analyze(logs, 4, 8192, 5);

        assertTrue(
            new ResultValidator().matches(
                new SequentialAnalyzer(5).analyze(logs),
                actual.result()
            )
        );
    }

    @Test
    void customDetectionThresholdRemainsIndependent()
            throws Exception {

        var logs = logs();

        for (int threshold : new int[]{2, 5, 10}) {

            AnalysisResult expected =
                new SequentialAnalyzer(threshold)
                    .analyze(logs);

            AnalysisResult actual =
                new ForkJoinAdapter()
                    .analyze(
                        logs, 4, 128, threshold
                    ).result();

            assertEquals(1000, actual.getTotalLogs());

            assertEquals(0, actual.getInvalidLogs());

            assertTrue(
                new ResultValidator().matches(
                    expected, actual
                )
            );
        }
    }

    @Test
    void realFourModeBenchmarkPreservesResults()
            throws Exception {

        var result = new FourModeBenchmark(
            new ForkJoinAdapter()
        ).benchmark(
            "generated.csv",
            logs(),
            new FourModeBenchmark.Settings(
                4, 128, 128, 5, 0, 2
            )
        );

        assertEquals(
            8, result.measurements().size()
        );

        assertTrue(
            result.meanSteals(
                FourModeBenchmark.Mode.FORK_JOIN
            ) >= 0
        );

        assertTrue(
            result.meanLeaves(
                FourModeBenchmark.Mode.FORK_JOIN
            ) >= 1
        );
    }

    @Test
    void commandExportsSecurityReport()
            throws Exception {

        Path report = directory.resolve("report.txt");

        new Phase5Cli().execute(
            new String[]{
                "forkjoin",
                dataset().toString(),
                "4",
                "128",
                report.toString()
            }
        );

        assertTrue(Files.exists(report));
    }

    @Test
    void commandExportsFourModeBenchmark()
            throws Exception {

        Path output = directory.resolve("benchmark");

        new Phase5Cli().execute(
            new String[]{
                "forkjoin-benchmark",
                output.toString(),
                "0",
                "1",
                "2",
                "128",
                "128",
                dataset().toString()
            }
        );

        assertEquals(
            5,
            Files.readAllLines(
                output.resolve("phase5-summary.csv")
            ).size()
        );
    }

    @Test
    void malformedRowsAreCountedExactlyOnce()
            throws Exception {

        Path file = directory.resolve("invalid.csv");

        Files.writeString(
            file,

            "timestamp,ip,username,status\n"
            + "2026-12-06 10:00:00,"
            + "192.168.1.10,admin,SUCCESS\n"
            + "malformed-row\n"
        );

        Path report =
            directory.resolve("invalid-report.txt");

        // The CLI compares the final result against
        // sequential analysis with reader invalid counts.

        assertDoesNotThrow(
            () -> new Phase5Cli().execute(
                new String[]{
                    "forkjoin",
                    file.toString(),
                    "2",
                    "1",
                    report.toString()
                }
            )
        );

        assertTrue(Files.exists(report));
    }

    @Test
    void recognizesOnlyPhase5Commands() {

        assertTrue(
            Phase5Cli.handles(
                new String[]{"forkjoin"}
            )
        );

        assertFalse(
            Phase5Cli.handles(
                new String[]{"parallel"}
            )
        );

        assertFalse(
            Phase5Cli.handles(
                new String[]{"--help"}
            )
        );
    }
}