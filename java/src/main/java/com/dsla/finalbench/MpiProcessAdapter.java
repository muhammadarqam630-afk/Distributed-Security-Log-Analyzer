package com.dsla.finalbench;

import java.io.IOException;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Optional Java facade over the existing Phase 7 launcher; ordinary Maven needs no MPJ. */
public final class MpiProcessAdapter {
    public record Request(Path dataset,Path output,int ranks,int threshold,int warmups,int runs,Duration timeout) {
        public Request {
            Objects.requireNonNull(dataset);Objects.requireNonNull(output);Objects.requireNonNull(timeout);
            if(ranks<1||ranks>64||threshold<1||warmups<0||warmups>100||runs<1||runs>100||timeout.isZero()||timeout.isNegative()||timeout.toSeconds()>3600||timeout.toSeconds()<2)throw new IllegalArgumentException("Invalid MPI request");
        }
    }
    public record Evidence(Path output,Path console,String datasetSha256,String securitySha256,int ranks,int runs){}
    public static List<String> command(Request r,String python) {
        return List.of(python,"scripts/phase7/launch.py","--dataset",r.dataset().toAbsolutePath().toString(),"--output",r.output().toAbsolutePath().toString(),"--ranks",Integer.toString(r.ranks()),"--threshold",Integer.toString(r.threshold()),"--warmups",Integer.toString(r.warmups()),"--runs",Integer.toString(r.runs()),"--device","multicore","--timeout",Long.toString(r.timeout().toSeconds()-1));
    }
    public Evidence execute(Path repo,String python,Request request) throws Exception {
        Path base=repo.toAbsolutePath().normalize();Path input=base.resolve(request.dataset()).normalize(),output=base.resolve(request.output()).normalize();
        Request r=new Request(input,output,request.ranks(),request.threshold(),request.warmups(),request.runs(),request.timeout());
        if(!Files.isRegularFile(input)||Files.exists(output)||!Files.isRegularFile(base.resolve("scripts/phase7/launch.py")))throw new IOException("Missing MPI input/launcher or existing output");
        Files.createDirectories(output.getParent());Path console=output.resolveSibling(output.getFileName()+".adapter.txt");if(Files.exists(console))throw new IOException("Adapter console exists");
        String hash=ComparisonMain.sha(input),expected=ComparisonMain.reference(input,r.threshold());
        Process p=new ProcessBuilder(command(r,python)).directory(base.toFile()).redirectErrorStream(true).redirectOutput(console.toFile()).start();
        try {
            if(!p.waitFor(r.timeout().toMillis(),TimeUnit.MILLISECONDS)){stop(p);throw new IOException("MPI adapter timed out; see "+console);}
        }catch(InterruptedException e){stop(p);Thread.currentThread().interrupt();throw e;}
        if(p.exitValue()!=0||!Files.readString(console).contains("MPI LAUNCH VERIFIED:")||!Files.readString(output.resolve("validation.txt")).startsWith("PASS:"))throw new IOException("MPI launcher failed; see "+console);
        if(!hash.equals(ComparisonMain.sha(input)))throw new IOException("Input changed");
        List<Map<String,String>> meta=read(output.resolve("run-metadata.csv"));if(meta.size()!=1)throw new IOException("Missing run metadata");Map<String,String> m=meta.get(0);
        if(!hash.equals(m.get("dataset_sha256"))||!"multicore".equals(m.get("device"))||!Integer.toString(r.ranks()).equals(m.get("ranks"))||!Integer.toString(r.runs()).equals(m.get("runs"))||!Integer.toString(r.threshold()).equals(m.get("threshold"))||!Integer.toString(r.warmups()).equals(m.get("warmups")))throw new IOException("Metadata mismatch");
        List<Map<String,String>> raw=read(output.resolve("raw.csv"));Set<Integer> seen=new HashSet<>();if(raw.size()!=r.runs())throw new IOException("Incorrect run count");
        for(var row:raw){int run=Integer.parseInt(row.get("run"));if(run<1||run>r.runs()||!seen.add(run)||!expected.equals(row.get("security_sha256"))||!"true".equals(row.get("results_match"))||!Integer.toString(r.ranks()).equals(row.get("ranks"))||Long.parseLong(row.get("mpi_ns"))<=0)throw new IOException("Invalid MPI raw evidence");}
        return new Evidence(output,console,hash,expected,r.ranks(),r.runs());
    }
    private static void stop(Process p){p.descendants().forEach(ProcessHandle::destroyForcibly);p.destroyForcibly();}
    /** Single-line CSV with strict RFC-style quoting; reject misplaced or unfinished quotes. */
    static List<String> fields(String line) throws IOException {
        List<String> out=new ArrayList<>();StringBuilder b=new StringBuilder();
        boolean quoted=false,closed=false;
        for(int i=0;i<line.length();i++) {
            char c=line.charAt(i);
            if(quoted) {
                if(c=='"') {
                    if(i+1<line.length()&&line.charAt(i+1)=='"'){b.append('"');i++;}
                    else {quoted=false;closed=true;}
                } else b.append(c);
            } else if(c==',') {out.add(b.toString());b.setLength(0);closed=false;}
            else if(c=='"') {if(closed||b.length()!=0)throw new IOException("Misplaced CSV quote");quoted=true;}
            else {if(closed)throw new IOException("Text after closing CSV quote");b.append(c);}
        }
        if(quoted)throw new IOException("Unclosed quoted CSV field");out.add(b.toString());return out;
    }
    static List<Map<String,String>> read(Path p)throws IOException {
        if(Files.size(p)>16L*1024*1024)throw new IOException("MPI CSV exceeds size bound");
        var lines=Files.readAllLines(p);if(lines.isEmpty())throw new IOException("Empty CSV");
        var h=fields(lines.get(0).replaceFirst("^\\uFEFF",""));
        if(h.stream().anyMatch(String::isBlank)||new HashSet<>(h).size()!=h.size())throw new IOException("Invalid CSV headers");
        List<Map<String,String>> rows=new ArrayList<>();
        for(int i=1;i<lines.size();i++){var f=fields(lines.get(i));if(f.size()!=h.size())throw new IOException("CSV width mismatch");Map<String,String> row=new HashMap<>();for(int j=0;j<h.size();j++)row.put(h.get(j),f.get(j));rows.add(row);}return rows;
    }
    public static void main(String[] a)throws Exception {if(a.length!=7)throw new IllegalArgumentException("dataset output ranks threshold warmups runs timeoutSeconds");var e=new MpiProcessAdapter().execute(Path.of("."),"python",new Request(Path.of(a[0]),Path.of(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]),Integer.parseInt(a[4]),Integer.parseInt(a[5]),Duration.ofSeconds(Long.parseLong(a[6]))));System.out.println("DSLA_MPI_ADAPTER_PASS ranks="+e.ranks()+" runs="+e.runs()+" security_sha256="+e.securitySha256());}
}
