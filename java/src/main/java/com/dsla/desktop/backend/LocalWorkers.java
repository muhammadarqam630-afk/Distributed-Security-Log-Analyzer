package com.dsla.desktop.backend;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import com.dsla.benchmark.phase6.DistributedEngine.Worker;

/** Separate production worker JVMs, OS-assigned ports, loopback only. */
final class LocalWorkers implements AutoCloseable {
    private final List<Process> processes=new ArrayList<>();
    private final List<Worker> workers=new ArrayList<>();
    LocalWorkers(Path dir,int count)throws Exception{
        try{
            for(int i=1;i<=count;i++){
                String id="desktop"+i;Path log=dir.resolve(id+".txt");
                Process p=new ProcessBuilder(ProcessSupport.javaCommand("-Xmx256m","com.dsla.distributed.cli.WorkerMain","127.0.0.1","0",id,"2","8","4","15000","30000","5000")).redirectErrorStream(true).redirectOutput(log.toFile()).start();processes.add(p);
                long start=System.nanoTime();boolean ready=false;
                while(System.nanoTime()-start<15_000_000_000L){
                    if(!p.isAlive())throw new IOException("Worker exited: "+ProcessSupport.tail(log,4096));
                    String text=ProcessSupport.tail(log,8192);Matcher m=Pattern.compile("(?m)^Listening port: (\\d+)\\s*$").matcher(text);
                    if(text.contains("WORKER READY")&&m.find()){
                        workers.add(new Worker(id,"127.0.0.1",Integer.parseInt(m.group(1)),1));ready=true;break;
                    }
                    Thread.sleep(100);
                }
                if(!ready)throw new IOException("Worker startup timed out: "+id);
            }
            Files.write(dir.resolve("local-workers.tsv"),workers.stream().map(w->w.id()+"\t"+w.host()+"\t"+w.port()+"\t"+w.threads()).toList());
        }catch(Exception e){close();throw e;}
    }
    List<Worker> list(){return List.copyOf(workers);}
    @Override public void close(){for(Process p:processes)ProcessSupport.stop(p);}
    static List<Worker> read(Path file)throws IOException{
        if(Files.size(file)>65536)throw new IOException("Worker configuration too large");
        List<Worker> out=new ArrayList<>();Set<String> ids=new HashSet<>();Set<String> endpoints=new HashSet<>();
        for(String line:Files.readAllLines(file)){
            line=line.replaceFirst("^\uFEFF","");if(line.isBlank()||line.startsWith("#"))continue;
            String[] f=line.split("\t",-1);if(f.length!=4||!ids.add(f[0])||!endpoints.add(f[1].toLowerCase(Locale.ROOT)+":"+f[2]))throw new IOException("Invalid or duplicate worker TSV row");
            Worker w=new Worker(f[0],f[1],Integer.parseInt(f[2]),Integer.parseInt(f[3]));if(w.threads()>16)throw new IOException("Worker threads exceed GUI limit");out.add(w);
        }
        if(out.isEmpty()||out.size()>16)throw new IOException("Specify 1–16 workers");return List.copyOf(out);
    }
}
