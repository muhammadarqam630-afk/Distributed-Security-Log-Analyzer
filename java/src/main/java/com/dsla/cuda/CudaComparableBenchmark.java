package com.dsla.cuda;

import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.finalbench.ComparisonMain;
import com.dsla.mpi.MpiSecurity;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

/** Real GPU measurements using the same pre-parsed dataset and global validation boundary as ComparisonMain. */
public final class CudaComparableBenchmark {
    private CudaComparableBenchmark() {}
    public static final String HEADER="engine,run,records,dataset_sha256,threshold,environment,timing_scope,warmups,runs,units,unit_kind,elapsed_ns,non_compute_residual_ns,payload_bytes,security_sha256,results_match";
    public static void main(String[] a) throws Exception {
        if(a.length!=8) throw new IllegalArgumentException("dataset output exe block threshold warmups runs environmentId");
        Path dataset=Path.of(a[0]),out=Path.of(a[1]),exe=Path.of(a[2]);int block=Integer.parseInt(a[3]),threshold=Integer.parseInt(a[4]),warmups=Integer.parseInt(a[5]),runs=Integer.parseInt(a[6]);String env=a[7];
        if(Files.exists(out)||!Files.isRegularFile(exe)||!env.matches("[A-Za-z0-9_.-]+")||warmups<0||warmups>100||runs<1||runs>100)throw new IllegalArgumentException("Invalid output/executable/settings");
        var cfg=new CudaConfiguration(exe,block,0,threshold,Duration.ofMinutes(3));String hash=ComparisonMain.sha(dataset),exeHash=ComparisonMain.sha(exe);
        var reader=new LogReader();var logs=List.copyOf(reader.readLogs(dataset.toString()));var expected=new SequentialAnalyzer(threshold).analyze(logs,reader.getInvalidRecords());
        if(logs.isEmpty()||expected.getInvalidLogs()!=0)throw new IllegalArgumentException("Comparable benchmark requires nonempty clean dataset");
        String digest=MpiSecurity.digest(expected);var normalized=new ArrayList<String>();normalized.add(HEADER);
        var nativeRows=new ArrayList<String>();nativeRows.add("run,records,block,grid,h2d_ms,kernel_ms,d2h_ms,initialization_ms,native_ms,encoding_ns,process_ns,global_detection_ns,elapsed_ns");
        var analyzer=new CudaAnalyzer(cfg);
        for(int run=-warmups;run<runs;run++) {
            long start=System.nanoTime();var result=analyzer.execute(logs,0);long elapsed=Math.max(1,System.nanoTime()-start);
            MpiSecurity.requireMatch(expected,result.securityResult());if(!digest.equals(MpiSecurity.digest(result.securityResult())))throw new IllegalStateException("CUDA fingerprint mismatch");
            if(run>=0){var n=result.nativeResult();normalized.add(String.join(",","CUDA",Integer.toString(run+1),Integer.toString(logs.size()),hash,Integer.toString(threshold),env,"parsed_to_global",Integer.toString(warmups),Integer.toString(runs),"1","gpu",Long.toString(elapsed),"","",digest,"true"));
                nativeRows.add(String.format(Locale.ROOT,"%d,%d,%d,%d,%.9f,%.9f,%.9f,%.9f,%.9f,%d,%d,%d,%d",run+1,logs.size(),n.blockSize(),n.gridSize(),n.h2dMs(),n.kernelMs(),n.d2hMs(),n.initializationMs(),n.nativeMs(),result.encodingNanos(),result.processNanos(),result.globalDetectionNanos(),elapsed));}
        }
        if(!hash.equals(ComparisonMain.sha(dataset))||!exeHash.equals(ComparisonMain.sha(exe)))throw new IllegalStateException("Input or executable changed");
        Files.createDirectories(out.getParent()==null?Path.of("."):out.getParent());Files.createDirectory(out);
        Files.write(out.resolve("raw.csv"),normalized);Files.write(out.resolve("native-raw.csv"),nativeRows);
        Files.writeString(out.resolve("executable-sha256.txt"),exeHash+"\n");Files.writeString(out.resolve("validation.txt"),"PASS: actual CUDA; full security equivalence; measured="+runs+"\n");
        System.out.println("DSLA_CUDA_COMPARABLE_PASS measured="+runs);
    }
}
