package com.dsla.benchmark.phase14;

import com.dsla.benchmark.phase5.ForkJoinAdapter;
import com.dsla.benchmark.phase5.FourModeBenchmark;
import com.dsla.reader.LogReader;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParallelEvaluationTest {
    @Test
    void exportsMatchedTrialsAndSummariesForEveryMode() throws Exception {
        Path input = Path.of(getClass().getResource("/phase-13/advanced-scenarios.csv").toURI());
        var logs = new LogReader().readLogs(input.toString());
        var benchmark = new FourModeBenchmark(new ForkJoinAdapter());
        var settings = new FourModeBenchmark.Settings(2, 4, 8, 2, 1, 2);
        var experiments = List.of(benchmark.benchmark("test", logs, settings));
        var output = new ByteArrayOutputStream();
        try (var stream = new PrintStream(output, false, StandardCharsets.UTF_8)) {
            ParallelEvaluation.writeTrials(experiments, "dataset", stream);
            var raw = output.toString(StandardCharsets.UTF_8).lines().toList();
            assertEquals(9, raw.size());
            assertTrue(raw.stream().skip(1).allMatch(row -> row.endsWith(",PASS") && row.contains(",dataset,")));
            output.reset();
            ParallelEvaluation.writeSummary(experiments, "dataset", stream);
            var summary = output.toString(StandardCharsets.UTF_8).lines().toList();
            assertEquals(5, summary.size());
            assertTrue(summary.stream().skip(1).allMatch(row -> row.endsWith(",PASS,dataset,parsed_to_global")));
        }
    }
}
