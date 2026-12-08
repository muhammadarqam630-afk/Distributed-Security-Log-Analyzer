package com.dsla.cuda;

import com.dsla.reader.LogReader;
import com.dsla.report.ReportGenerator;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.benchmark.ResultValidator;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

/** Standalone CLI; Main may delegate the cuda command after team coordination. */
public final class CudaCli {
    public static void main(String[] args) {try{run(args);}catch(InterruptedException e){Thread.currentThread().interrupt();System.err.println("CUDA interrupted");System.exit(1);}catch(Exception e){System.err.println("CUDA failed: "+e.getMessage());System.exit(1);}}
    public static void run(String[] args) throws Exception {
        if(args.length==1&&args[0].equals("--help")){System.out.println("cuda DATASET EXE [BLOCK GRID THRESHOLD TIMEOUT_MS REPORT] (always verifies full security result)");return;}
        if(args.length<2||args.length>7) throw new IllegalArgumentException("Use --help");
        var dataset=Path.of(args[0]);var exe=Path.of(args[1]);int block=args.length>2?Integer.parseInt(args[2]):256;int grid=args.length>3?Integer.parseInt(args[3]):0;int threshold=args.length>4?Integer.parseInt(args[4]):5;long timeout=args.length>5?Long.parseLong(args[5]):120000;
        Path report=args.length>6?Path.of(args[6]):null;
        if(report!=null&&(report.toAbsolutePath().normalize().equals(dataset.toAbsolutePath().normalize())||report.toAbsolutePath().normalize().equals(exe.toAbsolutePath().normalize())||Files.exists(report))) throw new IllegalArgumentException("Report path must be new and distinct");
        var reader=new LogReader();var logs=reader.readLogs(dataset.toString());int invalid=reader.getInvalidRecords();
        var result=new CudaAnalyzer(new CudaConfiguration(exe,block,grid,threshold,Duration.ofMillis(timeout))).execute(logs,invalid);
        new ResultValidator().requireMatch(new SequentialAnalyzer(threshold).analyze(logs,invalid),result.securityResult());
        String text=new ReportGenerator().generateReport(result.securityResult());var n=result.nativeResult();
        System.out.print(text);System.out.printf(Locale.ROOT,"GPU grid: %d%nGPU block: %d%nH2D ms: %.6f%nKernel ms: %.6f%nD2H ms: %.6f%nInitialization ms: %.6f%nNative ms: %.6f%nAnalyzer ms: %.6f%n",n.gridSize(),n.blockSize(),n.h2dMs(),n.kernelMs(),n.d2hMs(),n.initializationMs(),n.nativeMs(),result.totalNanos()/1e6);
        if(report!=null){Path parent=report.toAbsolutePath().getParent();Files.createDirectories(parent);Files.writeString(report,text,StandardOpenOption.CREATE_NEW);}
        System.out.println("Structured security equivalence: true\nCUDA ANALYSIS COMPLETE");
    }
}
