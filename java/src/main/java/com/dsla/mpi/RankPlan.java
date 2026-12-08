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
        Objects.requireNonNull(logs);
        if(chunk<1 || chunk>4096 || threshold<1) throw new IllegalArgumentException("Invalid chunk or threshold");
        var ranges=WorkloadAllocator.allocate(logs.size(),weights,WorkloadAllocator.Strategy.WEIGHTED);
        List<List<DistributedTask>> groups=new ArrayList<>();
        for(var range:ranges) {
            var local=TaskPartitioner.partition(logs.subList(range.from(),range.to()),chunk,
                ProcessingMode.SEQUENTIAL,1,chunk,threshold);
            List<DistributedTask> tasks=new ArrayList<>();
            for(var t:local) tasks.add(new DistributedTask(t.taskId(),range.from()+t.startIndex(),
                t.mode(),t.parallelism(),t.taskThreshold(),t.failureThreshold(),t.records()));
            groups.add(List.copyOf(tasks));
        }
        TaskPartitioner.verifyCoverage(groups.stream().flatMap(List::stream).toList(),logs.size());
        return List.copyOf(groups);
    }
}
