package com.dsla.cuda;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Owns a single native process, output redirection and temporary files. */
final class CudaProcess {
    static CudaNativeResult execute(CudaInput input,CudaConfiguration cfg) throws IOException,InterruptedException {
        if(!Files.isRegularFile(cfg.executable())) throw new IOException("CUDA executable unavailable: "+cfg.executable());
        Path dir=Files.createTempDirectory("dsla-cuda-");
        Path in=dir.resolve("input.txt"),out=dir.resolve("output.txt"),err=dir.resolve("error.txt");
        Process p=null;
        try {
            input.write(in);
            p=new ProcessBuilder(cfg.executable().toString(),in.toString(),Integer.toString(cfg.blockSize()),Integer.toString(cfg.gridSize()))
                    .redirectOutput(out.toFile()).redirectError(err.toFile()).start();
            if(!p.waitFor(cfg.timeout().toMillis(),TimeUnit.MILLISECONDS)) throw new IOException("CUDA process timed out");
            if(p.exitValue()!=0) {
                String detail;
                try(var stream=Files.newInputStream(err)){detail=new String(stream.readNBytes(4096),StandardCharsets.UTF_8);}
                throw new IOException("CUDA process exit "+p.exitValue()+": "+detail);
            }
            return CudaNativeResult.read(out,input,cfg);
        } finally {
            if(p!=null&&p.isAlive()) {p.destroyForcibly();try{p.waitFor(5,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
            for(Path path:new Path[]{in,out,err,dir}) {try{Files.deleteIfExists(path);}catch(IOException e){path.toFile().deleteOnExit();}}
        }
    }
}
