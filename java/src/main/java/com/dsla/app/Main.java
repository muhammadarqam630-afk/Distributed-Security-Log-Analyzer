
package com.dsla.app;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.metrics.ExecutionTimer;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Locale;

public class Main {

    public static void main(String[] args) {

        String filePath = args.length > 0
                ? args[0]
                : "datasets/sample/auth_sample.csv";

        System.out.println(
                "========================================"
        );

        System.out.println(
                " DISTRIBUTED SECURITY LOG ANALYZER"
        );

        System.out.println(
                " Phase 2 - Sequential Analysis"
        );

        System.out.println(
                "========================================"
        );

        try {

            LogReader reader = new LogReader();

            SequentialAnalyzer analyzer =
                    new SequentialAnalyzer();

            ExecutionTimer readingTimer =
                    new ExecutionTimer();

            ExecutionTimer analysisTimer =
                    new ExecutionTimer();

            System.out.println(
                    "\nDataset: " + filePath
            );

            System.out.println(
                    "Reading security logs..."
            );

            readingTimer.start();

            List<LogEntry> logs =
                    reader.readLogs(filePath);

            readingTimer.stop();

            System.out.println(
                    "Analyzing logs sequentially..."
            );

            analysisTimer.start();

            AnalysisResult result =
                    analyzer.analyze(logs);

            analysisTimer.stop();

            System.out.println(
                    "\n========== SECURITY REPORT =========="
            );

            System.out.println(
                    "Total valid logs: "
                            + result.getTotalLogs()
            );

            System.out.println(
                    "Successful logins: "
                            + result.getSuccessfulLogins()
            );

            System.out.println(
                    "Failed logins: "
                            + result.getFailedLogins()
            );

            System.out.println(
                    "\n--- Failed Logins by IP ---"
            );

            printMap(result.getFailuresByIp());

            System.out.println(
                    "\n--- Failed Logins by Username ---"
            );

            printMap(result.getFailuresByUsername());

            System.out.println(
                    "\n--- Suspicious IP Addresses ---"
            );

            printAlerts(result.getSuspiciousIps());

            System.out.println(
                    "\n--- Suspicious Usernames ---"
            );

            printAlerts(result.getSuspiciousUsernames());

            System.out.println(
                    "\n========== PERFORMANCE =========="
            );

            System.out.println(
                    "Execution mode: Sequential"
            );

            System.out.printf(
                    Locale.ROOT,
                    "File reading time: %.4f ms%n",
                    readingTimer.getElapsedMilliseconds()
            );

            System.out.printf(
                    Locale.ROOT,
                    "Analysis time: %.4f ms%n",
                    analysisTimer.getElapsedMilliseconds()
            );

            System.out.printf(
                    Locale.ROOT,
                    "Reading + analysis time: %.4f ms%n",
                    readingTimer.getElapsedMilliseconds()
                            + analysisTimer.getElapsedMilliseconds()
            );

            System.out.println(
                    "\nAnalysis completed successfully."
            );

        } catch (IOException e) {

            System.err.println(
                    "Unable to read dataset: "
                            + e.getMessage()
            );

            System.exit(1);
        }
    }

    private static void printMap(
            Map<String, Integer> map) {

        if (map.isEmpty()) {
            System.out.println("None");
            return;
        }

        for (Map.Entry<String, Integer> entry
                : map.entrySet()) {

            System.out.println(
                    entry.getKey()
                            + " -> "
                            + entry.getValue()
                            + " failed attempts"
            );
        }
    }

    private static void printAlerts(
            Map<String, Integer> map) {

        if (map.isEmpty()) {

            System.out.println(
                    "No suspicious activity detected."
            );

            return;
        }

        for (Map.Entry<String, Integer> entry
                : map.entrySet()) {

            System.out.println(
                    "[HIGH] "
                            + entry.getKey()
                            + " -> "
                            + entry.getValue()
                            + " failed attempts"
                            + " | Potential brute-force activity"
            );
        }
    }
}
