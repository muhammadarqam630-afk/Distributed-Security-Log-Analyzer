package com.dsla;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.detection.ThreatDetector;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginHoursTest {
    @Test
    void overnightScheduleIncludesTheStartAndExcludesTheEnd() {
        var hours = new LoginHours(LocalTime.of(22, 0), LocalTime.of(6, 0));

        assertTrue(hours.contains(LocalTime.of(22, 0)));
        assertTrue(hours.contains(LocalTime.MIDNIGHT));
        assertFalse(hours.contains(LocalTime.of(6, 0)));
        assertFalse(hours.contains(LocalTime.NOON));
    }

    @Test
    void reportsSuccessfulLoginsOutsideAConfiguredDaytimeSchedule() {
        var hours = new LoginHours(LocalTime.of(9, 0), LocalTime.of(17, 0));
        var detector = ThreatDetector.withLoginHours(5, DetectionWindows.uniform(Duration.ofMinutes(1)), hours);
        var date = LocalDateTime.of(2026, 1, 1, 0, 0);
        detector.processLog(date.plusHours(9), "192.0.2.1", "alice", "SUCCESS");
        detector.processLog(date.plusHours(17), "192.0.2.1", "alice", "SUCCESS");
        detector.processLog(date.plusHours(8), "192.0.2.2", "bob", "FAILED");

        var alerts = detector.finish().getAlerts();
        assertEquals(1, alerts.size());
        assertEquals("UNUSUAL_LOGIN_TIME", alerts.get(0).getRule());
        assertEquals("alice", alerts.get(0).getTarget());
        assertEquals(0, alerts.get(0).getFailedAttempts());
    }
}
