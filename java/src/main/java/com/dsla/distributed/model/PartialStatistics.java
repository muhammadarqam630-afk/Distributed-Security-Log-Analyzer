
package com.dsla.distributed.model;

import com.dsla.model.AnalysisResult;
import com.dsla.forkjoin.ForkJoinPartialResult;
import com.dsla.distributed.protocol.ProtocolConstants;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public record PartialStatistics(
        int totalLogs,
        int successfulLogins,
        int failedLogins,
        int invalidLogs,
        Map<String, Integer> failuresByIp,
        Map<String, Integer> failuresByUsername) {

    public PartialStatistics {

        failuresByIp = Map.copyOf(failuresByIp);

        failuresByUsername =
                Map.copyOf(failuresByUsername);

        if (totalLogs < 0
                || successfulLogins < 0
                || failedLogins < 0
                || invalidLogs < 0) {

            throw new IllegalArgumentException(
                    "Record counts cannot be negative"
            );
        }

        long calculatedTotal =
                (long) successfulLogins
                + failedLogins
                + invalidLogs;

        if (calculatedTotal != totalLogs) {

            throw new IllegalArgumentException(
                    "Record counts do not match total"
            );
        }

        validateFailureMap(
                failuresByIp,
                failedLogins
        );

        validateFailureMap(
                failuresByUsername,
                failedLogins
        );
    }

    private static void validateFailureMap(
            Map<String, Integer> map,
            int expectedFailures) {

        long total = 0;

        for (var entry : map.entrySet()) {

            String key = entry.getKey();

            Integer count = entry.getValue();

            if (key == null
                    || key.trim().isEmpty()) {

                throw new IllegalArgumentException(
                        "Invalid failure-map key"
                );
            }

            if (key.getBytes(
                    StandardCharsets.UTF_8
                ).length
                    > ProtocolConstants.MAX_STRING_BYTES) {

                throw new IllegalArgumentException(
                        "Failure-map key exceeds byte limit"
                );
            }

            if (count == null || count < 1) {

                throw new IllegalArgumentException(
                        "Failure counts must be positive"
                );
            }

            total += count;
        }

        if (total != expectedFailures) {

            throw new IllegalArgumentException(
                    "Failure-map counts do not match failed logins"
            );
        }
    }

    public int validLogs() {

        return Math.addExact(
                successfulLogins,
                failedLogins
        );
    }

    public static PartialStatistics empty() {

        return new PartialStatistics(
                0,
                0,
                0,
                0,
                Map.of(),
                Map.of()
        );
    }

    public static PartialStatistics fromAnalysisResult(
            AnalysisResult result) {

        Objects.requireNonNull(result);

        return new PartialStatistics(
                result.getTotalLogs(),
                result.getSuccessfulLogins(),
                result.getFailedLogins(),
                result.getInvalidLogs(),
                result.getFailuresByIp(),
                result.getFailuresByUsername()
        );
    }

    public static PartialStatistics fromForkJoinResult(
            ForkJoinPartialResult result) {

        Objects.requireNonNull(result);

        return new PartialStatistics(
                result.totalLogs(),
                result.successfulLogins(),
                result.failedLogins(),
                result.invalidLogs(),
                result.failuresByIp(),
                result.failuresByUsername()
        );
    }

    public PartialStatistics merge(
            PartialStatistics other) {

        Objects.requireNonNull(other);

        return new PartialStatistics(

                Math.addExact(
                        totalLogs,
                        other.totalLogs
                ),

                Math.addExact(
                        successfulLogins,
                        other.successfulLogins
                ),

                Math.addExact(
                        failedLogins,
                        other.failedLogins
                ),

                Math.addExact(
                        invalidLogs,
                        other.invalidLogs
                ),

                mergeMaps(
                        failuresByIp,
                        other.failuresByIp
                ),

                mergeMaps(
                        failuresByUsername,
                        other.failuresByUsername
                )
        );
    }

    private static Map<String, Integer> mergeMaps(
            Map<String, Integer> first,
            Map<String, Integer> second) {

        Map<String, Integer> merged =
                new HashMap<>(first);

        second.forEach(
                (key, count) ->
                        merged.merge(
                                key,
                                count,
                                Math::addExact
                        )
        );

        return merged;
    }

    public boolean matches(
            AnalysisResult result,
            int readerInvalidRecords) {

        Objects.requireNonNull(result);

        if (readerInvalidRecords < 0) {

            throw new IllegalArgumentException(
                    "Reader-invalid count cannot be negative"
            );
        }

        return Math.addExact(
                    totalLogs,
                    readerInvalidRecords
                ) == result.getTotalLogs()

                && successfulLogins
                   == result.getSuccessfulLogins()

                && failedLogins
                   == result.getFailedLogins()

                && Math.addExact(
                        invalidLogs,
                        readerInvalidRecords
                   ) == result.getInvalidLogs()

                && failuresByIp.equals(
                        result.getFailuresByIp()
                   )

                && failuresByUsername.equals(
                        result.getFailuresByUsername()
                   );
    }
}
