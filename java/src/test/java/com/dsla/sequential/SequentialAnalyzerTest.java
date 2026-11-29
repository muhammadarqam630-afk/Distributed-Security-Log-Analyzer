
package com.dsla.sequential;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SequentialAnalyzerTest {

    private final SequentialAnalyzer analyzer =
            new SequentialAnalyzer();

    private LogEntry createLog(
            String ip,
            String username,
            String status) {

        return new LogEntry(
                "2026-11-25 10:00:01",
                ip,
                username,
                status
        );
    }

    @Test
    void shouldCountLoginResults() {

        List<LogEntry> logs = List.of(

                createLog(
                        "192.168.1.10",
                        "admin",
                        "FAILED"
                ),

                createLog(
                        "192.168.1.20",
                        "user1",
                        "SUCCESS"
                ),

                createLog(
                        "192.168.1.10",
                        "admin",
                        "FAILED"
                )
        );

        AnalysisResult result = analyzer.analyze(logs);

        assertEquals(3, result.getTotalLogs());

        assertEquals(1, result.getSuccessfulLogins());

        assertEquals(2, result.getFailedLogins());
    }

    @Test
    void shouldDetectSuspiciousIp() {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 5; i++) {

            logs.add(createLog(
                    "192.168.1.10",
                    "admin",
                    "FAILED"
            ));
        }

        AnalysisResult result = analyzer.analyze(logs);

        assertTrue(
                result.getSuspiciousIps()
                        .containsKey("192.168.1.10")
        );

        assertEquals(
                5,
                result.getSuspiciousIps()
                        .get("192.168.1.10")
        );
    }

    @Test
    void shouldNotFlagFourFailedAttempts() {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 4; i++) {

            logs.add(createLog(
                    "192.168.1.10",
                    "admin",
                    "FAILED"
            ));
        }

        AnalysisResult result = analyzer.analyze(logs);

        assertTrue(
                result.getSuspiciousIps().isEmpty()
        );

        assertTrue(
                result.getSuspiciousUsernames().isEmpty()
        );
    }

    @Test
    void shouldDetectUsernameAcrossDifferentIps() {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 1; i <= 5; i++) {

            logs.add(createLog(
                    "192.168.1." + i,
                    "admin",
                    "FAILED"
            ));
        }

        AnalysisResult result = analyzer.analyze(logs);

        assertTrue(
                result.getSuspiciousIps().isEmpty()
        );

        assertEquals(
                5,
                result.getSuspiciousUsernames()
                        .get("admin")
        );
    }

    @Test
    void shouldHandleEmptyDataset() {

        AnalysisResult result =
                analyzer.analyze(List.of());

        assertEquals(0, result.getTotalLogs());

        assertEquals(0, result.getSuccessfulLogins());

        assertEquals(0, result.getFailedLogins());

        assertTrue(
                result.getSuspiciousIps().isEmpty()
        );
    }

    @Test
    void shouldNotFlagSuccessfulLogins() {

        List<LogEntry> logs = new ArrayList<>();

        for (int i = 0; i < 10; i++) {

            logs.add(createLog(
                    "192.168.1.10",
                    "admin",
                    "SUCCESS"
            ));
        }

        AnalysisResult result = analyzer.analyze(logs);

        assertEquals(10, result.getSuccessfulLogins());

        assertEquals(0, result.getFailedLogins());

        assertTrue(
                result.getSuspiciousIps().isEmpty()
        );
    }

    @Test
    void shouldSupportCustomThreshold() {

        SequentialAnalyzer customAnalyzer =
                new SequentialAnalyzer(2);

        List<LogEntry> logs = List.of(

                createLog(
                        "192.168.1.10",
                        "admin",
                        "FAILED"
                ),

                createLog(
                        "192.168.1.10",
                        "admin",
                        "FAILED"
                )
        );

        AnalysisResult result =
                customAnalyzer.analyze(logs);

        assertTrue(
                result.getSuspiciousIps()
                        .containsKey("192.168.1.10")
        );
    }

    @Test
    void shouldRejectInvalidThreshold() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SequentialAnalyzer(0)
        );
    }
}
