
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.sequential.SequentialAnalyzer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class ProducerConsumerAnalyzerTest {

    private LogEntry log(
            int second,
            String ip,
            String username,
            String status) {

        return new LogEntry(
                String.format(
                        Locale.ROOT,
                        "2026-11-25 10:00:%02d",
                        second
                ),
                ip,
                username,
                status
        );
    }

    private List<LogEntry> dataset(int size) {

        List<LogEntry> logs =
                new ArrayList<>();

        for (int i = 0; i < size; i++) {

            logs.add(
                    log(
                            i % 60,
                            "192.168.1." + (i % 10 + 1),
                            "user" + (i % 8),
                            i % 5 == 0
                                    ? "SUCCESS"
                                    : "FAILED"
                    )
            );
        }

        return logs;
    }

    private void assertEquivalent(
            List<LogEntry> logs,
            int consumers,
            int capacity,
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        ProducerConsumerAnalyzer analyzer =
                new ProducerConsumerAnalyzer(
                        consumers, capacity, mode
                );

        AnalysisResult expected =
                new SequentialAnalyzer().analyze(logs);

        ProducerConsumerResult statistics =
                analyzer.analyzeStatistics(logs);

        assertEquals(
                logs.size(),
                statistics.producedCount()
        );

        assertEquals(
                logs.size(),
                statistics.totalLogs()
        );

        assertEquals(
                logs,
                statistics.orderedRecords()
        );

        assertEquals(
                consumers,
                statistics.consumers().size()
        );

        assertEquals(
                expected.getSuccessfulLogins(),
                statistics.successfulLogins()
        );

        assertEquals(
                expected.getFailedLogins(),
                statistics.failedLogins()
        );

        assertEquals(
                expected.getFailuresByIp(),
                statistics.failuresByIp()
        );

        assertEquals(
                expected.getFailuresByUsername(),
                statistics.failuresByUsername()
        );

        assertEquals(
                logs.size(),
                statistics.consumers()
                        .stream()
                        .mapToInt(ConsumerResult::totalLogs)
                        .sum()
        );

        assertTrue(
                ProducerConsumerDemo.sameCoreResults(
                        expected,
                        analyzer.analyze(logs)
                )
        );
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldAnalyzeWithOneConsumer(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        assertEquivalent(dataset(40), 1, 4, mode);
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldAnalyzeWithMultipleConsumers(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        assertEquivalent(dataset(100), 4, 16, mode);
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldHandleCapacityOne(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        assertEquivalent(dataset(50), 4, 1, mode);
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldHandleEmptyDataset(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        assertEquivalent(List.of(), 4, 1, mode);
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldSupportMoreConsumersThanRecords(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        assertEquivalent(dataset(2), 8, 2, mode);
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldPreserveCrossConsumerDetection(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 6; i++) {

            logs.add(
                    log(
                            i,
                            "192.168.1.10",
                            "admin",
                            "FAILED"
                    )
            );
        }

        ProducerConsumerAnalyzer analyzer =
                new ProducerConsumerAnalyzer(
                        4, 1, mode
                );

        assertTrue(
                analyzer.analyze(logs)
                        .getSuspiciousIps()
                        .containsKey("192.168.1.10")
        );

        assertEquivalent(logs, 4, 1, mode);
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldPreserveDistributedAttackResults(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 10; i++) {

            logs.add(
                    log(
                            i,
                            "192.168.1." + (i + 1),
                            "admin",
                            "FAILED"
                    )
            );
        }

        assertEquivalent(logs, 4, 2, mode);
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldPreservePasswordSprayingResults(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 10; i++) {

            logs.add(
                    log(
                            i,
                            "192.168.1.10",
                            "user" + i,
                            "FAILED"
                    )
            );
        }

        assertEquivalent(logs, 4, 2, mode);
    }

    @ParameterizedTest
@EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
void shouldSupportCustomThreshold(
        ProducerConsumerAnalyzer.BufferMode mode)
        throws InterruptedException {

    List<LogEntry> logs = List.of(
        log(0, "192.168.1.10", "admin", "FAILED"),
        log(1, "192.168.1.10", "admin", "FAILED")
    );

    AnalysisResult expected =
            new SequentialAnalyzer(2)
                .analyze(logs);

    AnalysisResult actual =
            new ProducerConsumerAnalyzer(
                2, 1, mode
            ).analyze(logs, 2);

    assertTrue(
        ProducerConsumerDemo.sameCoreResults(
            expected, actual
        )
    );

    assertEquals(2, actual.getTotalLogs());

    assertEquals(2, actual.getFailedLogins());

    assertEquals(0, actual.getInvalidLogs());
}

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldHandleRepeatedExecutions(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        List<LogEntry> logs = dataset(120);

        ProducerConsumerAnalyzer analyzer =
                new ProducerConsumerAnalyzer(
                        4, 3, mode
                );

        for (int i = 0; i < 10; i++) {

            var statistics =
                    analyzer.analyzeStatistics(logs);

            assertEquals(
                    logs,
                    statistics.orderedRecords()
            );

            assertEquals(
                    logs.size(),
                    statistics.totalLogs()
            );
        }
    }

    @ParameterizedTest
    @EnumSource(ProducerConsumerAnalyzer.BufferMode.class)
    void shouldHandleLargerDataset(
            ProducerConsumerAnalyzer.BufferMode mode)
            throws InterruptedException {

        assertEquivalent(
                dataset(10000), 8, 64, mode
        );
    }

    @Test
    void shouldRejectZeroConsumers() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ProducerConsumerAnalyzer(0, 10)
        );
    }

    @Test
    void shouldRejectZeroQueueCapacity() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ProducerConsumerAnalyzer(4, 0)
        );
    }

    @Test
    void shouldRejectNullMode() {

        assertThrows(
                NullPointerException.class,
                () -> new ProducerConsumerAnalyzer(
                        4, 10, null
                )
        );
    }

    @Test
    void shouldRejectInvalidThreshold() {

        var analyzer =
                new ProducerConsumerAnalyzer(4, 10);

        assertThrows(
                IllegalArgumentException.class,
                () -> analyzer.analyze(dataset(10), 0)
        );
    }

    private ConsumerResult result(
            int consumerId,
            int index) {

        QueueMessage message =
                QueueMessage.data(
                        index,
                        log(
                                0,
                                "192.168.1.10",
                                "admin",
                                "FAILED"
                        )
                );

        return new ConsumerResult(
                consumerId,
                List.of(message),
                0,
                1,
                0,
                Map.of("192.168.1.10", 1),
                Map.of("admin", 1)
        );
    }

    @Test
    void shouldRejectDuplicateRecordIndices() {

        assertThrows(
                IllegalStateException.class,
                () -> ProducerConsumerResult.merge(
                        2,
                        2,
                        List.of(
                                result(0, 0),
                                result(1, 0)
                        )
                )
        );
    }

    @Test
    void shouldRejectMissingRecords() {

        assertThrows(
                IllegalStateException.class,
                () -> ProducerConsumerResult.merge(
                        2,
                        2,
                        List.of(result(0, 0))
                )
        );
    }

    @Test
    void shouldRejectDuplicateConsumerIds() {

        assertThrows(
                IllegalStateException.class,
                () -> ProducerConsumerResult.merge(
                        2,
                        2,
                        List.of(
                                result(0, 0),
                                result(0, 1)
                        )
                )
        );
    }

    @Test
    void shouldRejectProducerCountMismatch() {

        assertThrows(
                IllegalStateException.class,
                () -> ProducerConsumerResult.merge(
                        2, 1, List.of(result(0, 0))
                )
        );
    }

    @Test
    void shouldRejectOutOfRangeRecordIndex() {

        assertThrows(
                IllegalStateException.class,
                () -> ProducerConsumerResult.merge(
                        1, 1, List.of(result(0, 5))
                )
        );
    }
}
