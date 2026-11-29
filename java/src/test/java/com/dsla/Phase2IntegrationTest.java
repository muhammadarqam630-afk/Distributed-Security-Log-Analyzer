package com.dsla;

import com.dsla.model.AnalysisResult;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.report.ReportGenerator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class Phase2IntegrationTest {

    @TempDir
    Path tempDirectory;

    @Test
    void shouldIntegrateReaderDetectorAndReport()
            throws IOException {

        Path dataset = tempDirectory.resolve("test.csv");

        Files.writeString(dataset, """
            timestamp,ip,username,status
            2026-11-28 10:00:00,203.0.113.50,admin,FAILED
            2026-11-28 10:00:10,203.0.113.50,admin,FAILED
            2026-11-28 10:00:20,203.0.113.50,admin,FAILED
            2026-11-28 10:00:30,203.0.113.50,admin,FAILED
            2026-11-28 10:00:40,203.0.113.50,admin,FAILED
            2026-11-28 10:01:00,192.168.1.10,user,SUCCESS
            INVALID_DATE,192.168.1.20,user,FAILED
            malformed,row
            """);

        LogReader reader = new LogReader();

        SequentialAnalyzer analyzer =
                new SequentialAnalyzer();

        AnalysisResult result = analyzer.analyze(
            reader.readLogs(dataset.toString()),
            reader.getInvalidRecords()
        );

        assertEquals(8, result.getTotalLogs());

        assertEquals(6, result.getValidLogs());

        assertEquals(1, result.getSuccessfulLogins());

        assertEquals(5, result.getFailedLogins());

        assertEquals(2, result.getInvalidLogs());

        assertEquals(3, result.getTotalAlerts());

        ReportGenerator generator =
                new ReportGenerator();

        String report = generator.generateReport(result);

        assertTrue(
            report.contains("BRUTE_FORCE_BURST")
        );

        assertTrue(
            report.contains("Invalid Logs: 2")
        );
    }
}