package com.dsla.desktop.backend;
import java.nio.file.*;
import java.util.*;
import com.dsla.finalbench.ComparisonMain;

/** Standalone real-engine check, no MPJ/CUDA hardware dependency. */
public final class BackendCheck {
    public static void main(String[] args)throws Exception{
        Path root=Path.of(".").toAbsolutePath().normalize();var runner=new RunController(root);int count=0;
        List<Path> inputs=List.of(root.resolve("datasets/sample/auth_sample.csv"),root.resolve("datasets/testing/invalid_records.csv"),root.resolve("datasets/testing/phase6_cross_worker.csv"),root.resolve("datasets/testing/phase6_empty.csv"));
        for(Path dataset:inputs)for(Engine e:List.of(Engine.SEQUENTIAL,Engine.MULTITHREADED,Engine.PRODUCER_CONSUMER,Engine.FORK_JOIN,Engine.DISTRIBUTED)){
            var req=new RunRequest(e,dataset,4,4,2,5,16,16,60,null,null,256,"python");
            var actual=runner.execute(req,new RunController.Cancellation(),s->{});
            if(!actual.securityHash().equals(ComparisonMain.reference(dataset,5)))throw new IllegalStateException("Mismatch: "+dataset+" "+e);
            System.out.println("PASS "+dataset.getFileName()+" "+e+" records="+actual.snapshot().total()+" alerts="+actual.snapshot().alertCount());count++;
        }
        var r=new RunRequest(Engine.SEQUENTIAL,inputs.get(0),2,2,2,5,16,16,60,null,null,256,"python");
        var comparison=DesktopBenchmark.run(runner,r,List.of(Engine.FORK_JOIN),1,2,new RunController.Cancellation(),s->{},s->{});
        if(comparison.samples().size()!=4||comparison.summaries().size()!=2)throw new IllegalStateException("Wrong benchmark coverage");count++;
        var cancel=new RunController.Cancellation();cancel.cancel();try{runner.execute(r,cancel,s->{});throw new AssertionError("Expected cancellation");}catch(InterruptedException expected){count++;}
        var during=new RunController.Cancellation();try{runner.execute(r.withEngine(Engine.DISTRIBUTED),during,s->{if(s.contains("Engine:"))during.cancel();});throw new AssertionError("Expected in-flight cancellation");}catch(InterruptedException expected){count++;}
        try{r.withEngine(Engine.CUDA);throw new AssertionError("Expected missing CUDA executable rejection");}catch(IllegalArgumentException expected){count++;}
        System.out.println("DSLA_DESKTOP_BACKEND_PASS checks="+count);
    }
}
