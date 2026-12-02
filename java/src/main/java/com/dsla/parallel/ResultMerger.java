
package com.dsla.parallel;

import com.dsla.model.LogEntry;
import com.dsla.model.AnalysisResult;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ResultMerger {

    private ResultMerger() {
    }

    public record MergedStatistics(
            int totalLogs,
            int successfulLogins,
            int failedLogins,
            int otherRecords,
            Map<String, Integer> failuresByIp,
            Map<String, Integer> failuresByUsername,
            List<LogEntry> records) {

        public MergedStatistics {

            failuresByIp = Map.copyOf(failuresByIp);

            failuresByUsername =
                    Map.copyOf(failuresByUsername);

            records = List.copyOf(records);
        }
    }

    public static MergedStatistics mergeStatistics(
            List<PartialAnalysisResult> partials) {

        List<PartialAnalysisResult> ordered =
                new ArrayList<>(List.copyOf(partials));

        ordered.sort(
                Comparator.comparingInt(
                        PartialAnalysisResult::getPartitionId
                )
        );

        int total = 0;
        int successful = 0;
        int failed = 0;
        int other = 0;

        Map<String, Integer> failuresByIp =
                new HashMap<>();

        Map<String, Integer> failuresByUsername =
                new HashMap<>();

        List<LogEntry> records =
                new ArrayList<>();

        int expectedId = 0;

        for (PartialAnalysisResult partial : ordered) {

            if (partial.getPartitionId() != expectedId) {

                throw new IllegalArgumentException(
                        "Missing or duplicate partition ID"
                );
            }

            expectedId++;

            total = Math.addExact(
                    total, partial.getTotalLogs()
            );

            successful = Math.addExact(
                    successful,
                    partial.getSuccessfulLogins()
            );

            failed = Math.addExact(
                    failed,
                    partial.getFailedLogins()
            );

            other = Math.addExact(
                    other,
                    partial.getOtherRecords()
            );

            mergeMap(
                    failuresByIp,
                    partial.getFailuresByIp()
            );

            mergeMap(
                    failuresByUsername,
                    partial.getFailuresByUsername()
            );

            records.addAll(partial.getRecords());
        }

        if ((long) successful + failed + other != total
                || records.size() != total) {

            throw new IllegalStateException(
                    "Merged record counts are inconsistent"
            );
        }

        return new MergedStatistics(
                total,
                successful,
                failed,
                other,
                failuresByIp,
                failuresByUsername,
                records
        );
    }

    private static void mergeMap(
            Map<String, Integer> destination,
            Map<String, Integer> source) {

        source.forEach(
                (key, value) -> destination.merge(
                        key,
                        value,
                        Math::addExact
                )
        );
    }

    public static AnalysisResult merge(
            List<PartialAnalysisResult> partials) {

        MergedStatistics merged =
                mergeStatistics(partials);

        return new SequentialAnalyzer()
                .analyze(merged.records());
    }

    public static AnalysisResult merge(
            List<PartialAnalysisResult> partials,
            int failureThreshold) {

        if (failureThreshold < 1) {

            throw new IllegalArgumentException(
                    "Threshold must be positive"
            );
        }

        MergedStatistics merged =
                mergeStatistics(partials);

        return new SequentialAnalyzer()
                .analyze(
                        merged.records(),
                        failureThreshold
                );
    }
}
