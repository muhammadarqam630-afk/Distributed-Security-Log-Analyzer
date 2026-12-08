package com.dsla.mpi;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.distributed.model.TaskResponse;
import java.nio.file.*;
import java.util.*;
/** Dependency-free integration check; does not pretend to launch MPI ranks. */
public final class MpiCoreCheck {
    public static void main(String[] args) throws Exception {
        Path root=Path.of(args.length==0?"datasets/testing":args[0]);int checks=0;
        try(var paths=Files.list(root)) {
            for(Path path:paths.filter(p->p.toString().endsWith(".csv")).sorted().toList()) {
                var reader=new LogReader();var logs=reader.readLogs(path.toString());
                var expected=new SequentialAnalyzer(5).analyze(logs,reader.getInvalidRecords());
                for(int size:new int[]{1,2,4,8})for(int chunk:new int[]{1,3,1024}) {
                    double[] weights=new double[size];for(int i=0;i<size;i++)weights[i]=i+1;
                    var plan=RankPlan.build(logs,weights,chunk,5);var results=new ArrayList<List<TaskResponse>>();
                    for(int r=0;r<size;r++){var responses=new ArrayList<TaskResponse>();for(var t:plan.get(r))responses.add(MpiFrames.readResponse(MpiFrames.response(new RankProcessor().process(MpiFrames.readTask(MpiFrames.task(t)),r))));results.add(responses);}
                    var actual=MpiSecurity.aggregate(plan,results,logs.size(),reader.getInvalidRecords(),5);MpiSecurity.requireMatch(expected,actual);
                    if(!MpiSecurity.digest(expected).equals(MpiSecurity.digest(actual)))throw new IllegalStateException("Fingerprint mismatch");checks++;
                }
                System.out.println("PASS "+path.getFileName());
            }
        }
        if(checks==0)throw new IllegalStateException("No test datasets");System.out.println("DSLA_MPI_CORE_CHECK_PASS checks="+checks);
    }
}
