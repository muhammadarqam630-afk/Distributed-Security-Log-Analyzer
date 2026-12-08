package com.dsla.mpi;
import com.dsla.distributed.model.*;
import com.dsla.distributed.worker.WorkerAnalyzer;

/** No MPI dependency: rank computation is the production worker implementation. */
public final class RankProcessor {
    public TaskResponse process(DistributedTask task,int rank) throws InterruptedException {
        if(rank<0) throw new IllegalArgumentException("Negative rank");
        long start=System.nanoTime();
        var statistics=new WorkerAnalyzer(1).analyze(task);
        return TaskResponse.success(task,"rank-"+rank,statistics,System.nanoTime()-start);
    }
}
