package com.dsla.benchmark.phase14;

import com.dsla.benchmark.ResultValidator;
import com.dsla.forkjoin.ForkJoinAnalyzer;
import com.dsla.parallel.LogPartitioner;
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;

/** Records static partitions and observed worker traffic outside the timed benchmark. */
public final class WorkloadEvaluation {
    private WorkloadEvaluation() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 5) {
            throw new IllegalArgumentException(
                    "Usage: WorkloadEvaluation <csv> <threads,...> <task-threshold> <queue-capacity> <failure-threshold>");
        }
        var reader = new LogReader();
        var logs = reader.readLogs(args[0]);
        if (logs.isEmpty() || reader.getInvalidRecords() != 0) {
            throw new IllegalArgumentException("Choose a nonempty input with no invalid records.");
        }
        var threadCounts = Arrays.stream(args[1].split(",", -1))
                .map(String::strip).map(Integer::parseInt).distinct().toList();
        if (threadCounts.stream().anyMatch(count -> count < 1 || count > logs.size())) {
            throw new IllegalArgumentException("Thread counts must be between 1 and the number of records.");
        }
        int taskThreshold = Integer.parseInt(args[2]);
        int queueCapacity = Integer.parseInt(args[3]);
        int failureThreshold = Integer.parseInt(args[4]);
        var sequential = new SequentialAnalyzer(failureThreshold);
        var reference = sequential.analyze(logs);
        var validator = new ResultValidator();
        var rows = new ArrayList<String>();
        for (int threads : threadCounts) {
            List<Integer> partitions = LogPartitioner.partition(logs, threads).stream().map(List::size).toList();
            for (int index = 0; index < partitions.size(); index++) {
                rows.add(threads + ",MULTITHREADED,assigned,partition-" + index + "," + partitions.get(index));
            }

            var pipeline = new ProducerConsumerAnalyzer(threads, queueCapacity).analyzeStatistics(logs);
            validator.requireMatch(reference, sequential.analyze(pipeline.orderedRecords()));
            for (var consumer : pipeline.consumers()) {
                rows.add(threads + ",PRODUCER_CONSUMER,observed,consumer-" + consumer.consumerId()
                        + "," + consumer.messages().size());
            }

            var forkJoin = new ForkJoinAnalyzer(threads, taskThreshold, failureThreshold).execute(logs, 0);
            validator.requireMatch(reference, forkJoin.securityResult());
            var workerCounts = new TreeMap<>(forkJoin.taskStatistics().recordsByWorker());
            int workerIndex = 0;
            for (long records : workerCounts.values()) {
                rows.add(threads + ",FORK_JOIN,observed,worker-" + workerIndex++ + "," + records);
            }
        }
        System.out.println("requested_parallelism,mode,measurement,worker,records");
        rows.forEach(System.out::println);
    }
}
