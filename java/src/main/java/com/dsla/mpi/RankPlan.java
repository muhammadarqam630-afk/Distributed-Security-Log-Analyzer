package com.dsla.mpi;
import com.dsla.benchmark.phase6.WorkloadAllocator;
import com.dsla.distributed.model.*;
import com.dsla.distributed.scheduler.TaskPartitioner;
import com.dsla.model.LogEntry;
import java.util.*;

/** Contiguous, bounded tasks assigned to ranks; empty ranks remain participants. */
public final class RankPlan {
    private RankPlan() {}
    public static List<List<DistributedTask>> build(List<LogEntry> logs, double[] weights,
            int chunk, int threshold) {
        return build(logs, weights, chunk, threshold, MpiFrames.MAX_FRAME);
    }

    public static List<List<DistributedTask>> build(List<LogEntry> logs, double[] weights,
                                                     int chunk, int threshold, int maxTaskBytes) {
        Objects.requireNonNull(logs);
        if (maxTaskBytes <= MpiFrames.TASK_HEADER_BYTES || maxTaskBytes > MpiFrames.MAX_FRAME) {
            throw new IllegalArgumentException("Invalid encoded task size limit");
        }
        if(chunk<1 || chunk>4096 || threshold<1) throw new IllegalArgumentException("Invalid chunk or threshold");
        var ranges=WorkloadAllocator.allocate(logs.size(),weights,WorkloadAllocator.Strategy.WEIGHTED);
        List<List<DistributedTask>> groups=new ArrayList<>();
        for(var range:ranges) {
            var local=TaskPartitioner.partition(logs.subList(range.from(),range.to()),chunk,
                ProcessingMode.SEQUENTIAL,1,chunk,threshold);
            List<DistributedTask> tasks=new ArrayList<>();
            for (var task : local) {
                int globalStart = range.from() + task.startIndex();
                if (maxTaskBytes == MpiFrames.MAX_FRAME) {
                    tasks.add(new DistributedTask(task.taskId(), globalStart, task.mode(), task.parallelism(),
                            task.taskThreshold(), task.failureThreshold(), task.records()));
                } else {
                    appendBounded(tasks, task, globalStart, maxTaskBytes);
                }
            }
            groups.add(List.copyOf(tasks));
        }
        TaskPartitioner.verifyCoverage(groups.stream().flatMap(List::stream).toList(),logs.size());
        return List.copyOf(groups);
    }

    private static void appendBounded(List<DistributedTask> tasks, DistributedTask source,
                                       int globalStart, int maxBytes) {
        var records = source.records();
        int from = 0;
        int bytes = MpiFrames.TASK_HEADER_BYTES;
        for (int index = 0; index < records.size(); index++) {
            int recordBytes = MpiFrames.recordWireBytes(records.get(index));
            if (MpiFrames.TASK_HEADER_BYTES + recordBytes > maxBytes) {
                throw new IllegalArgumentException("Record " + (globalStart + index) + " exceeds the MPI task byte limit");
            }
            if (bytes + recordBytes > maxBytes) {
                tasks.add(slice(source, globalStart, from, index));
                from = index;
                bytes = MpiFrames.TASK_HEADER_BYTES;
            }
            bytes += recordBytes;
        }
        tasks.add(slice(source, globalStart, from, records.size()));
    }

    private static DistributedTask slice(DistributedTask source, int globalStart, int from, int to) {
        return new DistributedTask(UUID.randomUUID(), globalStart + from, source.mode(), source.parallelism(),
                source.taskThreshold(), source.failureThreshold(), source.records().subList(from, to));
    }
}
