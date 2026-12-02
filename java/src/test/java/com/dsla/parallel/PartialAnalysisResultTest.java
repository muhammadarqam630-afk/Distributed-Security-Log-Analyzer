
package com.dsla.parallel;

import com.dsla.model.LogEntry;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class PartialAnalysisResultTest {

    private LogEntry log(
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

        var result = PartialAnalysisResult.analyze(
                0,
                List.of(
                        log("192.168.1.10", "admin", "FAILED"),
                        log("192.168.1.10", "admin", "FAILED"),
                        log("192.168.1.20", "user", "SUCCESS")
                )
        );

        assertEquals(3, result.getTotalLogs());

        assertEquals(2, result.getFailedLogins());

        assertEquals(1, result.getSuccessfulLogins());

        assertEquals(0, result.getOtherRecords());
    }

    @Test
    void shouldCountFailuresByIp() {

        var result = PartialAnalysisResult.analyze(
                0,
                List.of(
                        log("192.168.1.10", "admin", "FAILED"),
                        log("192.168.1.10", "user", "FAILED")
                )
        );

        assertEquals(
                2,
                result.getFailuresByIp()
                        .get("192.168.1.10")
        );
    }

    @Test
    void shouldCountFailuresByUsername() {

        var result = PartialAnalysisResult.analyze(
                0,
                List.of(
                        log("192.168.1.10", "admin", "FAILED"),
                        log("192.168.1.20", "admin", "FAILED")
                )
        );

        assertEquals(
                2,
                result.getFailuresByUsername()
                        .get("admin")
        );
    }

    @Test
    void shouldHandleEmptyPartition() {

        var result = PartialAnalysisResult.analyze(
                0, List.of()
        );

        assertEquals(0, result.getTotalLogs());

        assertTrue(
                result.getFailuresByIp().isEmpty()
        );
    }

    @Test
    void shouldProtectResultMaps() {

        var result = PartialAnalysisResult.analyze(
                0,
                List.of(
                        log("192.168.1.10", "admin", "FAILED")
                )
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.getFailuresByIp()
                        .put("192.168.1.20", 10)
        );
    }

    @Test
    void shouldProtectOriginalRecords() {

        List<LogEntry> logs = new ArrayList<>();

        logs.add(
                log("192.168.1.10", "admin", "FAILED")
        );

        var result =
                PartialAnalysisResult.analyze(0, logs);

        logs.clear();

        assertEquals(1, result.getRecords().size());

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.getRecords().clear()
        );
    }
}
