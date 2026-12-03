package com.dsla.benchmark;

import com.dsla.model.AnalysisResult;
import com.dsla.model.SecurityAlert;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResultValidatorTest {

    private final ResultValidator validator =
            new ResultValidator();

    private SecurityAlert alert(String target) {

        return new SecurityAlert(
            "BRUTE_FORCE_BURST",
            target,
            5,
            "HIGH",
            "Repeated login failures"
        );
    }

    @Test
    void identicalResultsMatch() {

        AnalysisResult first = new AnalysisResult();

        AnalysisResult second = new AnalysisResult();

        first.recordFailure("203.0.113.50", "admin");

        second.recordFailure("203.0.113.50", "admin");

        assertTrue(validator.matches(first, second));
    }

    @Test
    void differentStatisticsDoNotMatch() {

        AnalysisResult first = new AnalysisResult();

        AnalysisResult second = new AnalysisResult();

        first.incrementSuccessfulLogins();

        assertFalse(validator.matches(first, second));
    }

    @Test
    void differentFailureMapsDoNotMatch() {

        AnalysisResult first = new AnalysisResult();

        AnalysisResult second = new AnalysisResult();

        first.recordFailure("203.0.113.50", "admin");

        second.recordFailure("203.0.113.51", "admin");

        assertFalse(validator.matches(first, second));
    }

    @Test
    void differentAlertContentsDoNotMatch() {

        AnalysisResult first = new AnalysisResult();

        AnalysisResult second = new AnalysisResult();

        first.addAlert(alert("target1"));

        second.addAlert(alert("target2"));

        assertFalse(validator.matches(first, second));
    }

    @Test
    void alertOrderDoesNotAffectValidation() {

        AnalysisResult first = new AnalysisResult();

        AnalysisResult second = new AnalysisResult();

        first.addAlert(alert("target1"));

        first.addAlert(alert("target2"));

        second.addAlert(alert("target2"));

        second.addAlert(alert("target1"));

        assertTrue(validator.matches(first, second));
    }

    @Test
    void ignoresExecutionModeAndTime() {

        AnalysisResult first = new AnalysisResult();

        AnalysisResult second = new AnalysisResult();

        first.setExecutionMode("Sequential");

        second.setExecutionMode("Multithreaded");

        first.setExecutionTimeNanos(100);

        second.setExecutionTimeNanos(50);

        assertTrue(validator.matches(first, second));
    }

    @Test
    void requireMatchRejectsInconsistentResults() {

        AnalysisResult first = new AnalysisResult();

        AnalysisResult second = new AnalysisResult();

        first.incrementFailedLogins();

        assertThrows(
            IllegalStateException.class,
            () -> validator.requireMatch(first, second)
        );
    }
}