package com.dsla.desktop.backend;

import java.nio.file.*;
import java.io.*;
import java.util.*;

/** Validated request passed to an isolated Java process using a private run directory. */
public record RunRequest(Engine engine, Path dataset, int threads, int ranks, int workers,
        int threshold, int chunk, int queue, int timeoutSeconds, Path workerFile,
        Path cudaExecutable, int cudaBlock, String python) {
    public RunRequest {
        Objects.requireNonNull(engine); Objects.requireNonNull(dataset);
        dataset=dataset.toAbsolutePath().normalize();
        if(!Files.isRegularFile(dataset)) throw new IllegalArgumentException("Choose an existing input CSV file.");
        if(threads<1||threads>16||ranks<1||ranks>16||workers<1||workers>4||threshold<1||threshold>1000000||chunk<1||chunk>4096||queue<1||queue>65536||timeoutSeconds<10||timeoutSeconds>1800) throw new IllegalArgumentException("Invalid execution settings.");
        if(cudaBlock<32||cudaBlock>1024||(cudaBlock&(cudaBlock-1))!=0) throw new IllegalArgumentException("CUDA block must be a power of two, 32–1024.");
        if(workerFile!=null) workerFile=workerFile.toAbsolutePath().normalize();
        if(cudaExecutable!=null) cudaExecutable=cudaExecutable.toAbsolutePath().normalize();
        if(engine==Engine.DISTRIBUTED&&workerFile!=null&&!Files.isRegularFile(workerFile)) throw new IllegalArgumentException("Worker TSV does not exist.");
        if(engine==Engine.CUDA&&(cudaExecutable==null||!Files.isRegularFile(cudaExecutable))) throw new IllegalArgumentException("Build CUDA on an NVIDIA computer and choose the native executable. No CPU fallback.");
        if(python==null||python.isBlank()||python.indexOf('\n')>=0||python.indexOf('\r')>=0) throw new IllegalArgumentException("Choose a Python executable.");
    }
    public RunRequest withEngine(Engine e){return new RunRequest(e,dataset,threads,ranks,workers,threshold,chunk,queue,timeoutSeconds,workerFile,cudaExecutable,cudaBlock,python);}
    public RunRequest withPython(String command){return new RunRequest(engine,dataset,threads,ranks,workers,threshold,chunk,queue,timeoutSeconds,workerFile,cudaExecutable,cudaBlock,command);}
    public void save(Path file)throws IOException {
        Properties p=new Properties();p.setProperty("engine",engine.name());p.setProperty("dataset",dataset.toString());
        p.setProperty("threads",String.valueOf(threads));p.setProperty("ranks",String.valueOf(ranks));p.setProperty("workers",String.valueOf(workers));p.setProperty("threshold",String.valueOf(threshold));p.setProperty("chunk",String.valueOf(chunk));p.setProperty("queue",String.valueOf(queue));p.setProperty("timeoutSeconds",String.valueOf(timeoutSeconds));p.setProperty("cudaBlock",String.valueOf(cudaBlock));p.setProperty("python",python);
        if(workerFile!=null)p.setProperty("workerFile",workerFile.toString());if(cudaExecutable!=null)p.setProperty("cudaExecutable",cudaExecutable.toString());
        try(var out=Files.newBufferedWriter(file,StandardOpenOption.CREATE_NEW)){p.store(out,"DSLA desktop request");}
    }
    public static RunRequest load(Path file)throws IOException {
        Properties p=new Properties();try(var in=Files.newBufferedReader(file)){p.load(in);}
        return new RunRequest(Engine.valueOf(p.getProperty("engine")),Path.of(p.getProperty("dataset")),n(p,"threads"),n(p,"ranks"),n(p,"workers"),n(p,"threshold"),n(p,"chunk"),n(p,"queue"),n(p,"timeoutSeconds"),path(p,"workerFile"),path(p,"cudaExecutable"),n(p,"cudaBlock"),p.getProperty("python"));
    }
    private static int n(Properties p,String key){return Integer.parseInt(p.getProperty(key));}
    private static Path path(Properties p,String key){return p.containsKey(key)?Path.of(p.getProperty(key)):null;}
}
