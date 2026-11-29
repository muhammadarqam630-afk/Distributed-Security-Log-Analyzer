package com.dsla;

import com.dsla.detection.ThreatDetector;
import com.dsla.model.AnalysisResult;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ThreatDetectorTest {

    private final LocalDateTime start =
            LocalDateTime.of(2026, 11, 28, 10, 0);

    private final String ip = "203.0.113.50";

    private final String username = "admin";

    private long countRule(
            AnalysisResult result,
            String rule) {

        return result.getAlerts()
                .stream()
                .filter(
                    alert -> alert.getRule().equals(rule)
                )
                .count();
    }

    @Test
    void successfulLoginsDoNotTriggerAlerts() {

        ThreatDetector detector = new ThreatDetector();

        for (int i = 0; i < 10; i++) {

            detector.processLog(
                start.plusSeconds(i),
                ip,
                username,
                "SUCCESS"
            );
        }

        AnalysisResult result = detector.finish();

        assertEquals(10, result.getTotalLogs());

        assertEquals(10, result.getSuccessfulLogins());

        assertEquals(0, result.getFailedLogins());

        assertEquals(0, result.getTotalAlerts());
    }

    @Test
    void fourFailuresDoNotTriggerAlerts() {

        ThreatDetector detector = new ThreatDetector();

        for (int i = 0; i < 4; i++) {

            detector.processLog(
                start.plusSeconds(i * 10),
                ip,
                username,
                "FAILED"
            );
        }

        AnalysisResult result = detector.finish();

        assertEquals(4, result.getFailedLogins());

        assertEquals(0, result.getTotalAlerts());
    }

    @Test
    void fiveFailuresTriggerThreeRules() {

        ThreatDetector detector = new ThreatDetector();

        for (int i = 0; i < 5; i++) {

            detector.processLog(
                start.plusSeconds(i * 10),
                ip,
                username,
                "FAILED"
            );
        }

        AnalysisResult result = detector.finish();

        assertEquals(5, result.getFailedLogins());

        assertEquals(3, result.getTotalAlerts());

        assertEquals(
            1,
            countRule(result, "SUSPICIOUS_IP")
        );

        assertEquals(
            1,
            countRule(result, "TARGETED_ACCOUNT")
        );

        assertEquals(
            1,
            countRule(result, "BRUTE_FORCE_BURST")
        );
    }

    @Test
    void distributedAttemptsTriggerAccountRule() {

        ThreatDetector detector = new ThreatDetector();

        for (int i = 1; i <= 5; i++) {

            detector.processLog(
                start.plusSeconds(i),
                "198.51.100." + i,
                "root",
                "FAILED"
            );
        }

        AnalysisResult result = detector.finish();

        assertEquals(1, result.getTotalAlerts());

        assertEquals(
            "TARGETED_ACCOUNT",
            result.getAlerts().get(0).getRule()
        );
    }

    @Test
    void multipleAccountsTriggerIPRule() {

        ThreatDetector detector = new ThreatDetector();

        for (int i = 1; i <= 5; i++) {

            detector.processLog(
                start.plusSeconds(i),
                ip,
                "user" + i,
                "FAILED"
            );
        }

        AnalysisResult result = detector.finish();

        assertEquals(1, result.getTotalAlerts());

        assertEquals(
            "SUSPICIOUS_IP",
            result.getAlerts().get(0).getRule()
        );
    }

    @Test
    void slowFailuresDoNotTriggerBurstRule() {

        ThreatDetector detector = new ThreatDetector();

        for (int i = 0; i < 5; i++) {

            detector.processLog(
                start.plusSeconds(i * 30),
                ip,
                username,
                "FAILED"
            );
        }

        AnalysisResult result = detector.finish();

        assertEquals(2, result.getTotalAlerts());

        assertEquals(
            0,
            countRule(result, "BRUTE_FORCE_BURST")
        );
    }

    @Test
    void exactlySixtySecondsTriggersBurstRule() {

        ThreatDetector detector = new ThreatDetector();

        for (int i = 0; i < 5; i++) {

            detector.processLog(
                start.plusSeconds(i * 15),
                ip,
                username,
                "FAILED"
            );
        }

        AnalysisResult result = detector.finish();

        assertEquals(
            1,
            countRule(result, "BRUTE_FORCE_BURST")
        );
    }

    @Test
    void sixtyOneSecondsDoesNotTriggerBurstRule() {

        ThreatDetector detector = new ThreatDetector();

        int[] seconds = {0, 15, 30, 45, 61};

        for (int second : seconds) {

            detector.processLog(
                start.plusSeconds(second),
                ip,
                username,
                "FAILED"
            );
        }

        AnalysisResult result = detector.finish();

        assertEquals(
            0,
            countRule(result, "BRUTE_FORCE_BURST")
        );
    }

    @Test
    void unorderedTimestampsAreHandledCorrectly() {

        ThreatDetector detector = new ThreatDetector();

        int[] seconds = {40, 10, 30, 0, 20};

        for (int second : seconds) {

            detector.processLog(
                start.plusSeconds(second),
                ip,
                username,
                "FAILED"
            );
        }

        AnalysisResult result = detector.finish();

        assertEquals(
            1,
            countRule(result, "BRUTE_FORCE_BURST")
        );
    }

    @Test
    void invalidRecordsAreCounted() {

        ThreatDetector detector = new ThreatDetector();

        detector.processLog(
            null, ip, username, "FAILED"
        );

        detector.processLog(
            start, "", username, "FAILED"
        );

        detector.processLog(
            start, ip, "", "FAILED"
        );

        detector.processLog(
            start, ip, username, "UNKNOWN"
        );

        detector.recordInvalidLog();

        AnalysisResult result = detector.finish();

        assertEquals(5, result.getTotalLogs());

        assertEquals(5, result.getInvalidLogs());

        assertEquals(0, result.getValidLogs());

        assertEquals(0, result.getTotalAlerts());
    }

    @Test
    void finishDoesNotDuplicateAlerts() {

        ThreatDetector detector = new ThreatDetector();

        for (int i = 0; i < 5; i++) {

            detector.processLog(
                start.plusSeconds(i),
                ip,
                username,
                "FAILED"
            );
        }

        AnalysisResult first = detector.finish();

        AnalysisResult second = detector.finish();

        assertEquals(3, first.getTotalAlerts());

        assertEquals(3, second.getTotalAlerts());
    }

    @Test
    void completedDetectorRejectsNewRecords() {

        ThreatDetector detector = new ThreatDetector();

        detector.finish();

        assertThrows(
            IllegalStateException.class,
            () -> detector.processLog(
                start, ip, username, "FAILED"
            )
        );
    }
}