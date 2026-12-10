package com.dsla.streaming;

import com.dsla.parser.AuthenticationLogDecoder.Attempt;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LiveStatisticsTest {
    @Test
    void retainsLifetimeTotalsWhenTheWindowExpires() {
        var statistics = new LiveStatistics(Duration.ofSeconds(5), 10);
        var start = LocalDateTime.of(2026, 12, 10, 0, 0);
        var accepted = new LiveThreatAnalyzer.Result(List.of(), false);
        statistics.accept(new Attempt(start, "ip", "user", "FAILED"), accepted);
        statistics.accept(new Attempt(start.plusSeconds(6), "ip", "user", "SUCCESS"), accepted);
        statistics.accept(new Attempt(start, "ip", "user", "SUCCESS"),
                new LiveThreatAnalyzer.Result(List.of(), true));
        statistics.recordInvalid();
        var snapshot = statistics.snapshot(2);
        assertEquals(new MonitorSnapshot(1, 1, 1, 1, 0, 1, 0, 2, start.plusSeconds(6)),
                snapshot);
    }
}
