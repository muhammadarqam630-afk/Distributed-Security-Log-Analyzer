package com.dsla.finalbench;

import com.dsla.model.*;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import com.dsla.benchmark.phase5.ForkJoinAdapter;
import com.dsla.benchmark.phase6.*;
import com.dsla.mpi.MpiSecurity;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import static com.dsla.benchmark.phase6.DistributedEngine.*;

/** Shared timing boundary: parsed records -> complete globally validated security result. */
public final class ComparisonMain {
    public enum Engine { SEQUENTIAL, MULTITHREADED, PRODUCER_CONSUMER, FORK_JOIN, DISTRIBUTED }
    private ComparisonMain() {}
    public static String sha(Path path) throws Exception {
        var md=MessageDigest.getInstance("SHA-256");
        try(var in=Files.newInputStream(path)) {byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1)md.update(buffer,0,n);}
        return HexFormat.of().formatHex(md.digest());
    }
    public static String reference(Path path,int threshold) throws Exception {
        LogReader reader=new LogReader(); var logs=reader.readLogs(path.toString());
        return MpiSecurity.digest(new SequentialAnalyzer(threshold).analyze(logs,reader.getInvalidRecords()));
    }
    public static void main(String[] args) throws Exception {
        if(args.length==3 && args[0].equals("reference")) {
            System.out.println("DSLA_REFERENCE_SHA256="+reference(Path.of(args[1]),Integer.parseInt(args[2])));return;
        }
        if(args.length!=9)throw new IllegalArgumentException("dataset output threads workers.tsv chunk failureThreshold warmups runs environmentId");
        Path dataset=Path.of(args[0]),output=Path.of(args[1]); int threads=Integer.parseInt(args[2]);
        int chunk=Integer.parseInt(args[4]),threshold=Integer.parseInt(args[5]),warmups=Integer.parseInt(args[6]),runs=Integer.parseInt(args[7]);
        String env=args[8];if(!env.matches("[A-Za-z0-9_.-]+")||threads<1||threads>64||chunk<1||chunk>4096||threshold<1||warmups<0||warmups>100||runs<1||runs>100||Files.exists(output))throw new IllegalArgumentException("Invalid options or output exists");
        String hash=sha(dataset); LogReader reader=new LogReader();List<LogEntry> logs=List.copyOf(reader.readLogs(dataset.toString()));
        if(logs.isEmpty()||reader.getInvalidRecords()!=0||threads>logs.size())throw new IllegalArgumentException("Comparison requires nonempty clean input; malformed correctness is tested separately");
        List<Worker> workers=new ArrayList<>();for(String line:Files.readAllLines(Path.of(args[3]))){String[] f=line.replace("\uFEFF","").split("\t",-1);if(f.length!=4)throw new IllegalArgumentException("Invalid worker row");workers.add(new Worker(f[0],f[1],Integer.parseInt(f[2]),Integer.parseInt(f[3])));}
        if(workers.isEmpty()||workers.size()>logs.size()||workers.stream().map(Worker::id).distinct().count()!=workers.size())throw new IllegalArgumentException("Invalid worker list");
        var expected=new SequentialAnalyzer(threshold).analyze(logs);if(expected.getInvalidLogs()!=0)throw new IllegalArgumentException("Comparison requires valid timestamps and record fields");String digest=MpiSecurity.digest(expected);
        var settings=new Settings(LocalMode.SEQUENTIAL,chunk,threshold,3000,10000,3,Fault.NONE);
        var rows=new ArrayList<String>();rows.add("engine,run,records,dataset_sha256,threshold,environment,timing_scope,warmups,runs,units,unit_kind,elapsed_ns,non_compute_residual_ns,payload_bytes,security_sha256,results_match");
        var modes=Engine.values();double[] weights=new double[workers.size()];Arrays.fill(weights,1);
        for(int run=-warmups;run<runs;run++)for(int j=0;j<modes.length;j++){
            Engine mode=modes[Math.floorMod(run+j,modes.length)]; AnalysisResult actual; Execution execution=null;List<Task> tasks=null;
            int units=1;String kind="thread";long start=System.nanoTime();
            switch(mode){
                case SEQUENTIAL -> actual=new SequentialAnalyzer(threshold).analyze(logs);
                case MULTITHREADED -> {units=threads;actual=new MultithreadedAnalyzer(threads,MultithreadedAnalyzer.WorkerMode.RUNNABLE).analyze(logs,threshold);}
                case PRODUCER_CONSUMER -> {units=threads+1;actual=new ProducerConsumerAnalyzer(threads,128).analyze(logs,threshold);}
                case FORK_JOIN -> {units=threads;actual=new ForkJoinAdapter().analyze(logs,threads,chunk,threshold).result();}
                case DISTRIBUTED -> {units=workers.size();kind="worker";tasks=DistributedBenchmark.tasks(logs.size(),workers,weights,WorkloadAllocator.Strategy.EQUAL);execution=new DistributedAdapter().analyze(logs,0,workers,tasks,settings);actual=execution.result();}
                default -> throw new AssertionError(mode);
            }
            long elapsed=Math.max(1,System.nanoTime()-start);MpiSecurity.requireMatch(expected,actual);if(!digest.equals(MpiSecurity.digest(actual)))throw new IllegalStateException("Fingerprint mismatch");
            String residual="",payload="";
            if(execution!=null){ExecutionAudit.verify(tasks,workers,settings,execution);if(execution.attempts().size()!=tasks.size()||execution.attempts().stream().anyMatch(a->!a.accepted()||a.attempt()!=1||a.requestBytes()<0||a.responseBytes()<0))throw new IllegalStateException("Unexpected retries/invalid telemetry");Map<String,Double> compute=new HashMap<>();long bytes=0;for(Attempt a:execution.attempts()){compute.merge(a.workerId(),a.workerComputeMs(),Double::sum);bytes=Math.addExact(bytes,Math.addExact(a.requestBytes(),a.responseBytes()));}residual=Long.toString(Math.max(0,elapsed-Math.round(compute.values().stream().mapToDouble(Double::doubleValue).max().orElse(0)*1e6)));payload=Long.toString(bytes);}
            if(run>=0)rows.add(String.join(",",mode.name(),Integer.toString(run+1),Integer.toString(logs.size()),hash,Integer.toString(threshold),env,"parsed_to_global",Integer.toString(warmups),Integer.toString(runs),Integer.toString(units),kind,Long.toString(elapsed),residual,payload,digest,"true"));
        }
        if(!hash.equals(sha(dataset)))throw new IllegalStateException("Dataset changed");
        Files.createDirectories(output);Files.write(output.resolve("raw.csv"),rows);Files.writeString(output.resolve("validation.txt"),"PASS: full ResultValidator equivalence; measured="+(runs*5)+"\n");
        System.out.println("DSLA_COMPARISON_PASS measured="+(runs*5));
    }
}
