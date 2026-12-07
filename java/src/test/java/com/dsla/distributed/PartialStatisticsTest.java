
package com.dsla.distributed;

import com.dsla.distributed.model.PartialStatistics;
import com.dsla.forkjoin.ForkJoinPartialResult;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PartialStatisticsTest {

    private PartialStatistics sample() {

        return new PartialStatistics(
                4, 2, 1, 1,
                Map.of("ip-a", 1),
                Map.of("admin", 1)
        );
    }

    @Test
    void acceptsConsistentStatistics() {

        var result = sample();

        assertEquals(4, result.totalLogs());

        assertEquals(3, result.validLogs());

        assertEquals(1, result.failedLogins());
    }

    @Test
    void createsEmptyStatistics() {

        var result = PartialStatistics.empty();

        assertEquals(0, result.totalLogs());

        assertTrue(
                result.failuresByIp().isEmpty()
        );

        assertTrue(
                result.failuresByUsername().isEmpty()
        );
    }

    @Test
    void rejectsNegativeCounts() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new PartialStatistics(
                        -1, 0, 0, 0,
                        Map.of(), Map.of()
                )
        );
    }

    @Test
    void rejectsInconsistentTotal() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new PartialStatistics(
                        10, 2, 1, 1,
                        Map.of("ip-a", 1),
                        Map.of("admin", 1)
                )
        );
    }

    @Test
    void rejectsIncorrectFailureMapSum() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new PartialStatistics(
                        1, 0, 1, 0,
                        Map.of("ip-a", 2),
                        Map.of("admin", 1)
                )
        );
    }

    @Test
    void rejectsNonPositiveMapValues() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new PartialStatistics(
                        0, 0, 0, 0,
                        Map.of("ip-a", 0),
                        Map.of()
                )
        );
    }

    @Test
    void rejectsInvalidMapKey() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new PartialStatistics(
                        1, 0, 1, 0,
                        Map.of(" ", 1),
                        Map.of("admin", 1)
                )
        );
    }

    @Test
    void protectsFailureMaps() {

        Map<String, Integer> ip =
                new HashMap<>();

        ip.put("ip-a", 1);

        var result = new PartialStatistics(
                1, 0, 1, 0,
                ip,
                Map.of("admin", 1)
        );

        ip.clear();

        assertEquals(
                1,
                result.failuresByIp().size()
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.failuresByIp().clear()
        );
    }

    @Test
    void mergesOverlappingFailureKeys() {

        var merged =
                sample().merge(sample());

        assertEquals(8, merged.totalLogs());

        assertEquals(4, merged.successfulLogins());

        assertEquals(2, merged.failedLogins());

        assertEquals(2, merged.invalidLogs());

        assertEquals(
                2,
                merged.failuresByIp().get("ip-a")
        );
    }

    @Test
    void mergesDistinctFailureKeys() {

        var other = new PartialStatistics(
                1, 0, 1, 0,
                Map.of("ip-b", 1),
                Map.of("root", 1)
        );

        var merged =
                sample().merge(other);

        assertEquals(5, merged.totalLogs());

        assertEquals(
                Map.of("ip-a", 1, "ip-b", 1),
                merged.failuresByIp()
        );
    }

    @Test
    void mergingEmptyStatisticsPreservesResult() {

        assertEquals(
                sample(),
                sample().merge(
                        PartialStatistics.empty()
                )
        );
    }

    @Test
    void rejectsIntegerOverflowDuringMerge() {

        var large = new PartialStatistics(
                Integer.MAX_VALUE,
                Integer.MAX_VALUE,
                0, 0,
                Map.of(),
                Map.of()
        );

        assertThrows(
                ArithmeticException.class,
                () -> large.merge(sample())
        );
    }

    @Test
    void convertsSequentialAnalysis() {

        var logs = List.of(
                new LogEntry(
                        "2026-12-07 09:00:00",
                        "ip-a",
                        "admin",
                        "FAILED"
                )
        );

        var result =
                new SequentialAnalyzer(5)
                        .analyze(logs);

        var statistics =
                PartialStatistics
                    .fromAnalysisResult(result);

        assertEquals(
                1,
                statistics.failedLogins()
        );

        assertTrue(
                statistics.matches(result, 0)
        );
    }

    @Test
    void convertsForkJoinPartialResult() {

        var partial = new ForkJoinPartialResult(
                4, 2, 1, 1,
                Map.of("ip-a", 1),
                Map.of("admin", 1)
        );

        assertEquals(
                sample(),
                PartialStatistics
                    .fromForkJoinResult(partial)
        );
    }

    @Test
    void accountsForReaderInvalidRecordsOnce() {

        var logs = List.of(
                new LogEntry(
                        "2026-12-07 09:00:00",
                        "ip-a",
                        "admin",
                        "FAILED"
                )
        );

        var analyzer =
                new SequentialAnalyzer(5);

        var local = analyzer.analyze(logs);

        var complete =
                analyzer.analyze(logs, 2);

        var statistics =
                PartialStatistics
                    .fromAnalysisResult(local);

        assertTrue(
                statistics.matches(complete, 2)
        );

        assertFalse(
                statistics.matches(complete, 0)
        );
    }
}
