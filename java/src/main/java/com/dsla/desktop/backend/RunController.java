package com.dsla.desktop.backend;

import com.dsla.finalbench.ComparisonMain;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Isolated execution with bounded output, cancellation and verified result publication. */
public final class RunController {
    public static final class Cancellation {
        private final AtomicBoolean requested=new AtomicBoolean();
        public void cancel(){requested.set(true);}
        public boolean requested(){return requested.get();}
        public void check()throws InterruptedException{if(requested()||Thread.currentThread().isInterrupted())throw new InterruptedException("Cancelled");}
    }
    public record Result(Engine engine,Path directory,ReportSnapshot snapshot,String datasetHash,String securityHash,double wallMillis){}
    private final Path root;
    private final DesktopTlsProfile tls;
    public RunController(Path root) { this(root, null); }
    public RunController(Path root, DesktopTlsProfile tls) {
        this.root = root.toAbsolutePath().normalize();
        this.tls = tls;
        if (!Files.isRegularFile(this.root.resolve("java/pom.xml"))) {
            throw new IllegalArgumentException("Launch from the DSLA repository root.");
        }
    }
    public Result execute(RunRequest request,Cancellation cancel,Consumer<String> console)throws Exception{
        return execute(request, cancel, console, snapshot -> {});
    }
    public Result execute(RunRequest request, Cancellation cancel, Consumer<String> console,
                          Consumer<WorkerSnapshot> monitor) throws Exception {
        cancel.check();
        if(request.engine()==Engine.MPI)request=request.withPython(resolveMpiPython(request.python()));
        return executePrepared(request,cancel,console,monitor);
    }
    String resolveMpiPython(String command)throws IOException,InterruptedException{
        if(!Capabilities.mpiReady(root))throw new IOException("MPJ prerequisites missing; build MPI first.");
        return ProcessSupport.resolvePython(command);
    }
    Result executePrepared(RunRequest request,Cancellation cancel,Consumer<String> console)throws Exception{
        return executePrepared(request,cancel,console,snapshot -> {});
    }
    private Result executePrepared(RunRequest request,Cancellation cancel,Consumer<String> console,
                                   Consumer<WorkerSnapshot> monitor)throws Exception{
        Objects.requireNonNull(cancel);Objects.requireNonNull(console);cancel.check();
        Objects.requireNonNull(monitor);
        Path runs=root.resolve("java/target/dsla-desktop-runs");Files.createDirectories(runs);
        Path dir=Files.createTempDirectory(runs,"run-");Path input=dir.resolve("request.properties"),log=dir.resolve("console.txt");
        request.save(input);String hash=ComparisonMain.sha(request.dataset());cancel.check();long start=System.nanoTime();
        String heap=Files.size(request.dataset())>=128L*1024*1024?"-Xmx3g":"-Xmx1g";
        var builder = new ProcessBuilder(ProcessSupport.javaCommand(heap, AnalysisJob.class.getName(), input.toString()))
                .directory(root.toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        if (tls != null && request.engine() == Engine.DISTRIBUTED && request.workerFile() != null) {
            builder.environment().putAll(tls.environment());
        }
        Process p = builder.start();
        Set<ProcessHandle> known=new LinkedHashSet<>();boolean published=false;
        WorkerSnapshot latest = null;
        Path monitorFile = dir.resolve(WorkerSnapshotFile.NAME);
        try{
            while(!p.waitFor(150,TimeUnit.MILLISECONDS)){
                p.descendants().forEach(known::add);
                cancel.check();if(System.nanoTime()-start>request.timeoutSeconds()*1_000_000_000L)throw new IOException("Analysis timed out. See "+log);
                console.accept(ProcessSupport.tail(log,24000));
                latest = readMonitor(monitorFile, latest, monitor);
            }
            cancel.check();String output=ProcessSupport.tail(log,24000);console.accept(output);
            readMonitor(monitorFile, latest, monitor);
            if(p.exitValue()!=0||!Files.isRegularFile(dir.resolve("verified.properties"))){
                if(output.contains("java.lang.OutOfMemoryError: Java heap space"))
                    throw new IOException("Analysis ran out of Java heap ("+heap+"). See "+log);
                throw new IOException(request.engine()+" failed (exit "+p.exitValue()+"). See "+log);
            }
            Properties meta=new Properties();try(var reader=Files.newBufferedReader(dir.resolve("verified.properties"))){meta.load(reader);}
            Path report=dir.resolve("security.txt");String digest=meta.getProperty("security_sha256","");
            if(!request.engine().name().equals(meta.getProperty("engine"))||!hash.equals(meta.getProperty("dataset_sha256"))||!hash.equals(ComparisonMain.sha(request.dataset()))||!String.valueOf(request.threshold()).equals(meta.getProperty("threshold"))||!digest.matches("[a-f0-9]{64}")||!ComparisonMain.sha(report).equals(meta.getProperty("report_sha256")))throw new IOException("Result metadata mismatch");
            if(Files.size(report)>32L*1024*1024)throw new IOException("Security report too large for desktop; retained at "+report);
            var snapshot=ReportSnapshot.parse(Files.readString(report).replace("\r\n","\n"));cancel.check();
            Result result=new Result(request.engine(),dir,snapshot,hash,digest,(System.nanoTime()-start)/1e6);published=true;return result;
        }finally{if(!published||p.isAlive()||known.stream().anyMatch(ProcessHandle::isAlive))ProcessSupport.stop(p,known);}
    }

    private static WorkerSnapshot readMonitor(Path path, WorkerSnapshot previous, Consumer<WorkerSnapshot> receiver) {
        if (!Files.isRegularFile(path)) return previous;
        WorkerSnapshot observed;
        try {
            observed = WorkerSnapshotFile.read(path);
        } catch (IOException unavailable) {
            return previous;
        }
        if (!observed.equals(previous)) receiver.accept(observed);
        return observed;
    }
}
