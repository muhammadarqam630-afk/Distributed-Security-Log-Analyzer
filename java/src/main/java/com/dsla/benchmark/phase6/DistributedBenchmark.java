package com.dsla.benchmark.phase6;
import com.dsla.model.*;import com.dsla.benchmark.ResultValidator;import com.dsla.benchmark.phase5.*;import com.dsla.sequential.SequentialAnalyzer;import com.dsla.parallel.MultithreadedAnalyzer;import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import java.util.*;import java.nio.file.*;import java.io.*;import static com.dsla.benchmark.phase6.DistributedEngine.*;
public final class DistributedBenchmark {
    public enum Mode { SEQUENTIAL,MULTITHREADED,PRODUCER_CONSUMER,FORK_JOIN,DISTRIBUTED }
    public record Sample(Mode mode,int run,double ms,int workerUnits,int threadUnits,Execution execution){}
    private final DistributedEngine engine;
    public DistributedBenchmark(DistributedEngine engine){this.engine=Objects.requireNonNull(engine);}
    public static List<Task> tasks(int records,List<Worker> workers,double[] capacities,WorkloadAllocator.Strategy strategy){
        if(workers.size()!=capacities.length||workers.isEmpty()||workers.stream().map(Worker::id).distinct().count()!=workers.size())throw new IllegalArgumentException("Invalid worker list");
        var ranges=WorkloadAllocator.allocate(records,capacities,strategy);List<Task> tasks=new ArrayList<>();for(int i=0;i<ranges.size();i++){var range=ranges.get(i);for(int start=range.from();start<range.to();){int end=start+Math.min(com.dsla.distributed.protocol.ProtocolConstants.MAX_RECORDS_PER_TASK,range.to()-start);tasks.add(new Task("T"+tasks.size(),workers.get(i),new WorkloadAllocator.Range(start,end)));start=end;}}return List.copyOf(tasks);
    }
    public List<Sample> run(List<LogEntry> input,List<Worker> workers,double[] capacities,WorkloadAllocator.Strategy strategy,Settings settings,int localThreads,int warmups,int runs)throws Exception{
        if(input.isEmpty()||localThreads<1||localThreads>input.size()||warmups<0||runs<1||workers.size()>input.size()||settings.fault()!=Fault.NONE)throw new IllegalArgumentException("Invalid benchmark settings");
        List<LogEntry> logs=List.copyOf(input); AnalysisResult expected=new SequentialAnalyzer(settings.failureThreshold()).analyze(logs);var validator=new ResultValidator();List<Sample> rows=new ArrayList<>();Mode[] modes=Mode.values();
        for(int run=-warmups;run<runs;run++)for(int pos=0;pos<modes.length;pos++){
            Mode mode=modes[Math.floorMod(run+pos,modes.length)];AnalysisResult actual;Execution execution=null;List<Task> planned=null;int workerUnits=1,threadUnits=1;
            long start=System.nanoTime();
            switch(mode){
                case SEQUENTIAL -> actual=new SequentialAnalyzer(settings.failureThreshold()).analyze(logs);
                case MULTITHREADED -> {threadUnits=localThreads;actual=new MultithreadedAnalyzer(localThreads,MultithreadedAnalyzer.WorkerMode.RUNNABLE).analyze(logs,settings.failureThreshold());}
                case PRODUCER_CONSUMER -> {threadUnits=localThreads+1;actual=new ProducerConsumerAnalyzer(localThreads,128).analyze(logs,settings.failureThreshold());}
                case FORK_JOIN -> {threadUnits=localThreads;actual=new ForkJoinAdapter().analyze(logs,localThreads,settings.threshold(),settings.failureThreshold()).result();}
                case DISTRIBUTED -> {planned=tasks(logs.size(),workers,capacities,strategy);workerUnits=(int)planned.stream().map(Task::worker).distinct().count();threadUnits=1+planned.stream().map(Task::worker).distinct().mapToInt(w->settings.mode()==LocalMode.SEQUENTIAL?1:w.threads()).sum();execution=engine.analyze(logs,0,workers,planned,settings);actual=execution.result();}
                default -> throw new IllegalStateException();
            }
            double ms=Math.max(1,System.nanoTime()-start)/1e6;validator.requireMatch(expected,actual);if(execution!=null){ExecutionAudit.verify(planned,workers,settings,execution);if(execution.attempts().size()!=planned.size())throw new IllegalStateException("Unexpected retries in healthy experiment");}
            if(run>=0)rows.add(new Sample(mode,run+1,ms,workerUnits,threadUnits,execution));
        }return List.copyOf(rows);
    }
    public static void export(Path dir,List<Sample> rows,int records)throws IOException{
        Files.createDirectories(dir);StringBuilder raw=new StringBuilder("mode,run,ms,worker_units,thread_units,request_bytes,response_bytes,max_rpc_ms,max_compute_ms,residual_ms,imbalance,results_match\n");StringBuilder attempts=new StringBuilder("run,task_id,worker_id,attempt,records,request_bytes,response_bytes,rpc_ms,worker_compute_ms,rpc_noncompute_ms,accepted\n");StringBuilder summary=new StringBuilder("mode,records,runs,median_ms,stddev_ms,speedup,worker_efficiency_percent,thread_efficiency_percent,records_per_second,results_match\n");
        for(Sample row:rows){Execution e=row.execution();String extra="NA,NA,NA,NA,NA,NA";if(e!=null){var aa=e.attempts();long request=aa.stream().mapToLong(Attempt::requestBytes).sum(),response=aa.stream().mapToLong(Attempt::responseBytes).sum();double rpc=aa.stream().mapToDouble(Attempt::rpcMs).max().orElseThrow();Map<String,Double> perWorker=new HashMap<>();for(Attempt a:aa)if(a.accepted())perWorker.merge(a.workerId(),a.workerComputeMs(),Double::sum);double[] times=perWorker.values().stream().mapToDouble(Double::doubleValue).toArray();double compute=Arrays.stream(times).max().orElseThrow();extra=String.format(Locale.ROOT,"%d,%d,%.9f,%.9f,%.9f,%s",request,response,rpc,compute,DistributedMetrics.residualMs(row.ms(),compute),Arrays.stream(times).allMatch(x->x>0)?String.format(Locale.ROOT,"%.9f",DistributedMetrics.imbalance(times)):"NA");for(Attempt a:aa)appendAttempt(attempts,row.run(),a);}
            raw.append(String.format(Locale.ROOT,"%s,%d,%.9f,%d,%d,%s,true%n",row.mode(),row.run(),row.ms(),row.workerUnits(),row.threadUnits(),extra));}
        double baseline=median(rows,Mode.SEQUENTIAL);for(Mode mode:Mode.values()){var selected=rows.stream().filter(x->x.mode()==mode).toList();double ms=median(rows,mode),speed=DistributedMetrics.speedup(baseline,ms);Sample first=selected.get(0);summary.append(String.format(Locale.ROOT,"%s,%d,%d,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,true%n",mode,records,selected.size(),ms,ScalingMetrics.standardDeviation(selected.stream().mapToDouble(Sample::ms).toArray()),speed,DistributedMetrics.efficiency(speed,first.workerUnits()),DistributedMetrics.efficiency(speed,first.threadUnits()),DistributedMetrics.recordsPerSecond(records,ms)));}
        Files.writeString(dir.resolve("raw.csv"),raw);Files.writeString(dir.resolve("summary.csv"),summary);Files.writeString(dir.resolve("attempts.csv"),attempts);
    }
    static void appendAttempt(StringBuilder b,int run,Attempt a){b.append(String.format(Locale.ROOT,"%d,%s,%s,%d,%d,%d,%d,%.9f,%.9f,%s,%s%n",run,a.taskId(),a.workerId(),a.attempt(),a.records(),a.requestBytes(),a.responseBytes(),a.rpcMs(),a.workerComputeMs(),a.workerComputeMs()<0?"NA":String.format(Locale.ROOT,"%.9f",a.rpcMs()-a.workerComputeMs()),a.accepted()));}
    private static double median(List<Sample> rows,Mode mode){return ScalingMetrics.median(rows.stream().filter(x->x.mode()==mode).mapToDouble(Sample::ms).toArray());}
}
