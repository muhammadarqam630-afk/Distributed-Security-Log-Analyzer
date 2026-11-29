package com.dsla.report;

import com.dsla.model.AnalysisResult;
import com.dsla.model.SecurityAlert;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class ReportGenerator {

    public String generateReport(AnalysisResult result) {

        StringBuilder report = new StringBuilder();

        report.append(
            "========================================\n"
        );

        report.append(
            " DISTRIBUTED SECURITY LOG ANALYZER\n"
        );

        report.append(
            "========================================\n"
        );

        report.append("Execution Mode: ")
              .append(result.getExecutionMode())
              .append("\n");

        report.append("Total Logs: ")
              .append(result.getTotalLogs())
              .append("\n");

        report.append("Valid Logs: ")
              .append(result.getValidLogs())
              .append("\n");

        report.append("Successful Logins: ")
              .append(result.getSuccessfulLogins())
              .append("\n");

        report.append("Failed Logins: ")
              .append(result.getFailedLogins())
              .append("\n");

        report.append("Invalid Logs: ")
              .append(result.getInvalidLogs())
              .append("\n");

        report.append("Total Alerts: ")
              .append(result.getTotalAlerts())
              .append("\n");

        report.append(
            "----------------------------------------\n"
        );

        report.append("SECURITY ALERTS\n");

        report.append(
            "----------------------------------------\n"
        );

        if (result.getAlerts().isEmpty()) {

            report.append(
                "No suspicious activity detected.\n"
            );

        } else {

            int number = 1;

            for (SecurityAlert alert
                    : result.getAlerts()) {

                report.append(number++)
                      .append(". ")
                      .append(alert.toString())
                      .append("\n");
            }
        }

        report.append(
            "----------------------------------------\n"
        );

        report.append("Execution Time: ")
              .append(
                  String.format(
                      Locale.ROOT,
                      "%.3f ms",
                      result.getExecutionTimeMillis()
                  )
              )
              .append("\n");

        report.append(
            "========================================\n"
        );

        return report.toString();
    }

    public void printReport(AnalysisResult result) {

        System.out.println(generateReport(result));
    }

    public void saveReport(
            AnalysisResult result,
            Path outputPath) throws IOException {

        Path parent = outputPath.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        Files.write(
            outputPath,
            generateReport(result)
                .getBytes(StandardCharsets.UTF_8)
        );
    }
}