package com.dsla;

import com.dsla.benchmark.ResultValidator;
import com.dsla.detection.AlertSeverity;
import com.dsla.detection.ThreatDetector;
import com.dsla.model.AnalysisResult;
import com.dsla.model.SecurityAlert;
import com.dsla.mpi.MpiSecurity;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AlertRiskTest {
    @Test
    void classifiesScoresAtEveryBoundary() {
        assertEquals(AlertSeverity.LOW, AlertSeverity.forRiskScore(29));
        assertEquals(AlertSeverity.MEDIUM, AlertSeverity.forRiskScore(30));
        assertEquals(AlertSeverity.MEDIUM, AlertSeverity.forRiskScore(59));
        assertEquals(AlertSeverity.HIGH, AlertSeverity.forRiskScore(60));
        assertEquals(AlertSeverity.HIGH, AlertSeverity.forRiskScore(84));
        assertEquals(AlertSeverity.CRITICAL, AlertSeverity.forRiskScore(85));
        assertThrows(IllegalArgumentException.class, () -> AlertSeverity.forRiskScore(101));
    }

    @Test
    void capsRepeatedActivityAtOneHundred() {
        var detector = new ThreatDetector(2, Duration.ofMinutes(1));
        var time = LocalDateTime.of(2026, 1, 1, 0, 0);
        for (int i = 0; i < 30; i++) {
            detector.processLog(time.plusSeconds(i), "192.0.2.1", "alice", "FAILED");
        }
        detector.processLog(time.plusSeconds(30), "192.0.2.1", "alice", "SUCCESS");

        var alert = detector.finish().getAlerts().stream()
                .filter(candidate -> "SUCCESS_AFTER_FAILURES".equals(candidate.getRule()))
                .findFirst().orElseThrow();
        assertEquals(100, alert.getRiskScore().orElseThrow());
        assertEquals("CRITICAL", alert.getSeverity());
    }

    @Test
    void scoreAloneAffectsResultValidationAndFingerprinting() {
        var first = resultWithScore(60);
        var second = resultWithScore(61);

        assertFalse(new ResultValidator().matches(first, second));
        assertNotEquals(MpiSecurity.digest(first), MpiSecurity.digest(second));
    }

    private static AnalysisResult resultWithScore(int score) {
        var result = new AnalysisResult();
        result.addAlert(new SecurityAlert("PASSWORD_SPRAY", "192.0.2.1", 5, "HIGH", "Spray alert", score));
        return result;
    }
}
