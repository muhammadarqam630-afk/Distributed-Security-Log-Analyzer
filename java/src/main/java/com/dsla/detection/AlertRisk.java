package com.dsla.detection;

import com.dsla.model.SecurityAlert;

public final class AlertRisk {
    public enum Signal {
        UNUSUAL_LOGIN_TIME(35),
        PASSWORD_SPRAY(60),
        DISTRIBUTED_BRUTE_FORCE(65),
        SUCCESS_AFTER_FAILURES(70);

        private final int baseScore;

        Signal(int baseScore) {
            this.baseScore = baseScore;
        }
    }

    private AlertRisk() {}

    public static SecurityAlert alert(Signal signal, String target, int failures, int observations,
                                      int threshold, String description) {
        int score = score(signal, observations, threshold);
        return new SecurityAlert(signal.name(), target, failures,
                AlertSeverity.forRiskScore(score).name(), description, score);
    }

    /**
     * Scores an alert at its rule threshold and adds 5 points per extra observation.
     * Caps the score at 100.
     */
    static int score(Signal signal, int observations, int threshold) {
        if (threshold < 1 || observations < threshold) {
            throw new IllegalArgumentException("Observations must meet a positive threshold");
        }
        int extra = Math.min(20, observations - threshold);
        return Math.min(100, signal.baseScore + 5 * extra);
    }
}
