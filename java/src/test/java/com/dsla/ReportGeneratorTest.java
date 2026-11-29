package com.dsla;

import com.dsla.model.AnalysisResult;
import com.dsla.model.SecurityAlert;
import com.dsla.report.ReportGenerator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ReportGeneratorTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void reportContainsCorrectStatistics() {

        AnalysisResult result = new AnalysisResult();

        result.incrementSuccessfulLogins();

        result.incrementFailedLogins();

        result.incrementInvalidLogs();

        ReportGenerator generator =
                new ReportGenerator();

        String report = generator.generateReport(result);

        assertTrue(report.contains("Total Logs: 3"));

        assertTrue(report.contains("Valid Logs: 2"));

        assertTrue(
            report.contains("Successful Logins: 1")
        );

        assertTrue(
            report.contains("Failed Logins: 1")
        );

        assertTrue(
            report.contains("Invalid Logs: 1")
        );
    }

    @Test
    void reportDisplaysSecurityAlerts() {

        AnalysisResult result = new AnalysisResult();

        result.addAlert(
            new SecurityAlert(
                "SUSPICIOUS_IP",
                "203.0.113.50",
                5,
                "HIGH",
                "Repeated failed logins"
            )
        );

        ReportGenerator generator =
                new ReportGenerator();

        String report = generator.generateReport(result);

        assertTrue(report.contains("SUSPICIOUS_IP"));

        assertTrue(report.contains("203.0.113.50"));

        assertTrue(report.contains("Total Alerts: 1"));
    }

    @Test
    void emptyReportShowsNoSuspiciousActivity() {

        AnalysisResult result = new AnalysisResult();

        ReportGenerator generator =
                new ReportGenerator();

        String report = generator.generateReport(result);

        assertTrue(
            report.contains(
                "No suspicious activity detected."
            )
        );
    }

    @Test
    void reportCanBeSavedToFile() throws IOException {

        AnalysisResult result = new AnalysisResult();

        result.incrementSuccessfulLogins();

        ReportGenerator generator =
                new ReportGenerator();

        Path output = temporaryDirectory.resolve(
            "results/security-report.txt"
        );

        generator.saveReport(result, output);

        assertTrue(Files.exists(output));

        String content = new String(
            Files.readAllBytes(output),
            StandardCharsets.UTF_8
        );

        assertTrue(content.contains("Total Logs: 1"));
    }
}