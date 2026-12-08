
package com.dsla.distributed.coordinator;

import com.dsla.distributed.model.*;
import com.dsla.distributed.scheduler.TaskPartitioner;

import com.dsla.model.LogEntry;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class WorkerClientProbe {

    private WorkerClientProbe() {
    }

    public static void main(String[] args)
            throws Exception {

        if (args.length != 4) {

            throw new IllegalArgumentException(
                    "Usage: WorkerClientProbe "
                    + "<dataset> <worker-registry> "
                    + "<mode> <partition-size>"
            );
        }

        String dataset = args[0];

        WorkerRegistry registry =
                WorkerRegistry.parse(args[1]);

        ProcessingMode mode =
                ProcessingMode.valueOf(
                        args[2].toUpperCase(
                                Locale.ROOT
                        )
                );

        int partitionSize =
                Integer.parseInt(args[3]);

        int parallelism =
                mode == ProcessingMode.SEQUENTIAL
                        ? 1
                        : 4;

        int taskThreshold = 16;

        int failureThreshold = 5;

        LogReader reader =
                new LogReader();

        List<LogEntry> logs =
                reader.readLogs(dataset);

        int readerInvalid =
                reader.getInvalidRecords();

        var tasks = TaskPartitioner.partition(
                logs,
                partitionSize,
                mode,
                parallelism,
                taskThreshold,
                failureThreshold
        );

        TaskPartitioner.verifyCoverage(
                tasks,
                logs.size()
        );

        WorkerClient client =
                new WorkerClient();

        Set<UUID> accepted =
                new HashSet<>();

        Set<String> participating =
                new HashSet<>();

        PartialStatistics combined =
                PartialStatistics.empty();

        System.out.println(
                "===== DSLA WORKER CLIENT PROBE ====="
        );

        System.out.println(
                "Dataset: " + dataset
        );

        System.out.println(
                "Processing mode: " + mode
        );

        System.out.println(
                "Partition size: " + partitionSize
        );

        System.out.println(
                "Registered workers: "
                + registry.size()
        );

        System.out.println(
                "Input list records: "
                + logs.size()
        );

        System.out.println(
                "Reader invalid records: "
                + readerInvalid
        );

        System.out.println(
                "Generated tasks: "
                + tasks.size()
        );

        long started = System.nanoTime();

        for (int i = 0; i < tasks.size(); i++) {

            DistributedTask task =
                    tasks.get(i);

            WorkerEndpoint endpoint =
                    registry.cyclicEndpoint(i);

            long exchangeStarted =
                    System.nanoTime();

            TaskResponse response =
                    client.exchange(
                            endpoint,
                            task
                    );

            long exchangeNanos =
                    System.nanoTime()
                    - exchangeStarted;

            if (!response.successful()) {

                throw new IllegalStateException(
                        "Remote task failed: "
                        + response.errorMessage()
                );
            }

            if (!accepted.add(
                    response.taskId()
            )) {

                throw new IllegalStateException(
                        "Duplicate probe response"
                );
            }

            var expectedPartial =
                    PartialStatistics.fromAnalysisResult(

                            new SequentialAnalyzer(
                                    failureThreshold
                            ).analyze(
                                    logs.subList(
                                            task.startIndex(),
                                            task.endExclusive()
                                    ),
                                    0
                            )
                    );

            if (!expectedPartial.equals(
                    response.statistics()
            )) {

                throw new IllegalStateException(
                        "Remote partition statistics differ"
                );
            }

            participating.add(
                    response.workerId()
            );

            combined = combined.merge(
                    response.statistics()
            );

            System.out.printf(
                    Locale.ROOT,

                    "Task=%s Worker=%s Range=[%d,%d) "
                    + "Records=%d Success=%d Failed=%d "
                    + "Invalid=%d WorkerMs=%.4f "
                    + "ExchangeMs=%.4f Match=true%n",

                    task.taskId(),
                    response.workerId(),
                    task.startIndex(),
                    task.endExclusive(),
                    task.recordCount(),

                    response.statistics()
                            .successfulLogins(),

                    response.statistics()
                            .failedLogins(),

                    response.statistics()
                            .invalidLogs(),

                    response.processingMilliseconds(),

                    exchangeNanos / 1_000_000.0
            );
        }

        long probeNanos =
                System.nanoTime() - started;

        var expected =
                new SequentialAnalyzer(
                        failureThreshold
                ).analyze(
                        logs,
                        readerInvalid
                );

        if (accepted.size() != tasks.size()
                || !combined.matches(
                        expected,
                        readerInvalid
                )) {

            throw new IllegalStateException(
                    "Combined probe statistics mismatch"
            );
        }

        System.out.println(
                "\n===== PROBE VALIDATION ====="
        );

        System.out.println(
                "Accepted unique responses: "
                + accepted.size()
        );

        System.out.println(
                "Participating workers: "
                + participating.size()
        );

        System.out.println(
                "Combined records: "
                + combined.totalLogs()
        );

        System.out.println(
                "Successful logins: "
                + combined.successfulLogins()
        );

        System.out.println(
                "Failed logins: "
                + combined.failedLogins()
        );

        System.out.println(
                "Total invalid records: "
                + Math.addExact(
                        combined.invalidLogs(),
                        readerInvalid
                )
        );

        System.out.println(
                "Complete task coverage: true"
        );

        System.out.println(
                "All partition statistics match: true"
        );

        System.out.println(
                "Combined statistics match sequential: true"
        );

        System.out.printf(
                Locale.ROOT,

                "Probe loop time: %.4f ms%n",

                probeNanos / 1_000_000.0
        );

        System.out.println(
                "WORKER CLIENT PROBE PASSED"
        );
    }
}