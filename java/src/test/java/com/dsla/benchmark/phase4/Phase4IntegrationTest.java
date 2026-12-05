package com.dsla.benchmark.phase4;
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.benchmark.ResultValidator;
import com.dsla.dataset.DatasetGenerator;
import com.dsla.reader.LogReader;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.util.List;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class Phase4IntegrationTest {

    @TempDir
    Path directory;

    private List<LogEntry> createLogs()
            throws Exception {

        Path dataset = directory.resolve("auth.csv");

        new DatasetGenerator().generate(
            dataset, 1000, 42
        );

        return new LogReader().readLogs(
            dataset.toString()
        );
    }

    @Test
    void queueCapacityOnePreservesResults()
            throws Exception {

        List<LogEntry> logs = createLogs();

        AnalysisResult sequential =
                new SequentialAnalyzer(5).analyze(logs);

        AnalysisResult pipeline =
                new ProducerConsumerAdapter().analyze(
                    logs, 4, 1
                );

        assertTrue(
            new ResultValidator().matches(
                sequential, pipeline
            )
        );
    }

    @Test
    void largeQueuePreservesResults()
            throws Exception {

        List<LogEntry> logs = createLogs();

        AnalysisResult sequential =
                new SequentialAnalyzer(5).analyze(logs);

        AnalysisResult pipeline =
                new ProducerConsumerAdapter().analyze(
                    logs, 8, 8192
                );

        assertTrue(
            new ResultValidator().matches(
                sequential, pipeline
            )
        );
    }

    @Test
    void realPipelineBenchmarkValidatesResults()
            throws Exception {

        var result = new PipelineBenchmark(
            new ProducerConsumerAdapter()
        ).benchmark(
            "generated.csv",
            createLogs(),
            4,
            16,
            0,
            2
        );

        assertEquals(1000, result.records());

        assertTrue(result.speedup() > 0);

        assertTrue(result.throughput() > 0);
    }

    @Test
    void commandExportsRealPipelineReport()
            throws Exception {

        Path dataset = directory.resolve("auth.csv");

        Path report = directory.resolve("report.txt");

        new DatasetGenerator().generate(
            dataset, 100, 42
        );

        new Phase4Cli().execute(
            new String[]{
                "producer-consumer",
                dataset.toString(),
                "4",
                "16",
                report.toString()
            }
        );

        assertTrue(
            java.nio.file.Files.exists(report)
        );
    }
    @Test
void detectionThresholdMustNotIncreaseInvalidRecords()
        throws Exception {

    List<LogEntry> logs = createLogs();

    ProducerConsumerAnalyzer analyzer =
            new ProducerConsumerAnalyzer(4, 16);

    AnalysisResult result =
            analyzer.analyze(logs, 5);

    assertEquals(1000, result.getTotalLogs());

    assertEquals(1000, result.getValidLogs());

    assertEquals(800, result.getSuccessfulLogins());

    assertEquals(200, result.getFailedLogins());

    assertEquals(0, result.getInvalidLogs());
}
@Test
void customThresholdMatchesSequentialAnalyzer()
        throws Exception {

    List<LogEntry> logs = createLogs();

    ProducerConsumerAnalyzer analyzer =
            new ProducerConsumerAnalyzer(4, 16);

    for (int threshold : new int[]{2, 5, 10}) {

        AnalysisResult sequential =
                new SequentialAnalyzer(threshold)
                    .analyze(logs);

        AnalysisResult pipeline =
                analyzer.analyze(logs, threshold);

        assertEquals(0, pipeline.getInvalidLogs());

        assertTrue(
            new ResultValidator().matches(
                sequential,
                pipeline
            ),
            "Results differ for threshold " + threshold
        );
    }
}
}