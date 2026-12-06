package com.dsla.benchmark.phase5;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GranularityAnalyzerTest {

    private final GranularityAnalyzer analyzer =
            new GranularityAnalyzer();

    @Test
    void handlesEmptyInput() {

        var result = analyzer.analyze(0, 10);

        assertEquals(0, result.leafTasks());
        assertEquals(0, result.totalTasks());
    }

    @Test
    void handlesSingleTask() {

        var result = analyzer.analyze(100, 200);

        assertEquals(1, result.leafTasks());
        assertEquals(1, result.totalTasks());
        assertEquals(0, result.maximumDepth());
    }

    @Test
    void calculatesBalancedTree() {

        var result = analyzer.analyze(16, 4);

        assertEquals(4, result.leafTasks());
        assertEquals(7, result.totalTasks());
        assertEquals(2, result.maximumDepth());
    }

    @Test
    void handlesOddRecordCount() {

        var result = analyzer.analyze(9, 4);

        assertEquals(3, result.leafTasks());
        assertEquals(5, result.totalTasks());
        assertEquals(2, result.minimumLeafSize());
        assertEquals(4, result.maximumLeafSize());
    }

    @Test
    void calculatesOneRecordTasks() {

        var result = analyzer.analyze(10, 1);

        assertEquals(10, result.leafTasks());
        assertEquals(19, result.totalTasks());
    }

    @Test
    void calculatesAverageGranularity() {

        var result = analyzer.analyze(1000, 128);

        assertEquals(8, result.leafTasks());
        assertEquals(125,
            result.averageLeafSize(), 0.000001);

        assertEquals(2,
            result.tasksPerWorker(4), 0.000001);
    }

    @Test
    void rejectsInvalidThreshold() {

        assertThrows(
            IllegalArgumentException.class,
            () -> analyzer.analyze(100, 0)
        );
    }
}