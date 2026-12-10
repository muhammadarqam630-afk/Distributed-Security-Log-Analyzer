package com.dsla.desktop.backend;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

final class ProcessSupport {
    private ProcessSupport(){}
    static String resolvePython(String command)throws IOException,InterruptedException{
        if(pythonAvailable(command))return command;
        if(command.equalsIgnoreCase("python")
                &&System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")
                &&pythonAvailable("py"))return "py";
        throw new IOException("MPI requires a working Python command. Could not start Python with '"+command+"'. Check the Python command in Log analysis.");
    }
    private static boolean pythonAvailable(String command)throws InterruptedException{
        Process process;
        try{
            process=new ProcessBuilder(command,"-c","import sys; sys.exit(sys.version_info.major != 3)")
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        }catch(IOException unavailable){
            return false;
        }
        try{
            return process.waitFor(5,TimeUnit.SECONDS)&&process.exitValue()==0;
        }finally{
            if(process.isAlive())stop(process);
        }
    }
    static List<String> javaCommand(String heap,String main,String...args){
        Path exe=Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")?"java.exe":"java");
        List<String> cp=new ArrayList<>();for(String p:System.getProperty("java.class.path").split(java.util.regex.Pattern.quote(File.pathSeparator)))cp.add(Path.of(p).toAbsolutePath().normalize().toString());
        var cmd=new ArrayList<>(List.of(exe.toString(),heap,"-Dfile.encoding=UTF-8","-cp",String.join(File.pathSeparator,cp),main));cmd.addAll(Arrays.asList(args));return cmd;
    }
    static void stop(Process p){stop(p,List.of());}
    static void stop(Process p,Collection<ProcessHandle> known){
        // Snapshot descendants before terminating their parent. Best effort for owned local processes only.
        Set<ProcessHandle> all=new LinkedHashSet<>(known);all.addAll(p.descendants().toList());List<ProcessHandle> children=new ArrayList<>(all);
        for(int i=children.size()-1;i>=0;i--)if(children.get(i).isAlive())children.get(i).destroyForcibly();
        if(p.isAlive())p.destroyForcibly();
        try{p.waitFor(3,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
    }
    static String tail(Path file,int limit)throws IOException{
        if(!Files.isRegularFile(file))return "";
        try(var ch=java.nio.channels.FileChannel.open(file,StandardOpenOption.READ)){
            long size=ch.size();int count=(int)Math.min(size,limit);ch.position(size-count);var buf=java.nio.ByteBuffer.allocate(count);while(buf.hasRemaining()&&ch.read(buf)>0){}buf.flip();return (size>count?"[Earlier output omitted]\n":"")+java.nio.charset.StandardCharsets.UTF_8.decode(buf);
        }
    }
}
