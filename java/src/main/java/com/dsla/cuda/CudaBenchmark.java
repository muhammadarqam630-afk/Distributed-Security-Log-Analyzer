package com.dsla.cuda;

import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.benchmark.ResultValidator;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Same preloaded data and external analyzer timing boundaries; native process startup is included. */
public final class CudaBenchmark {
    private static final DateTimeFormatter FORMAT=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");
    private static List<LogEntry> data(int n){var rows=new ArrayList<LogEntry>(n);var base=LocalDateTime.of(2026,12,8,0,0);for(int i=0;i<n;i++)rows.add(new LogEntry(base.plusSeconds(i).format(FORMAT),"192.0.2."+(i%200+1),"user"+(i%100),i%10<3?"FAILED":"SUCCESS"));return rows;}
    private static double median(List<Double> a){var b=new ArrayList<>(a);Collections.sort(b);int n=b.size();return n%2==0?(b.get(n/2-1)+b.get(n/2))/2:b.get(n/2);}
    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException("Usage: CudaBenchmark EXE NEW_OUTPUT_DIR quick|full|block-tuning");
        }
        Path exe = Path.of(args[0]);
        Path out = Path.of(args[1]);
        int[] sizes, blocks, grids;
        switch (args[2]) {
            case "quick" -> {
                sizes = new int[]{1000, 10000, 100000};
                blocks = new int[]{128, 256, 512};
                grids = new int[]{0, 20};
            }
            case "full" -> {
                sizes = new int[]{1000, 10000, 100000, 1000000};
                blocks = new int[]{32, 128, 256, 512, 1024};
                grids = new int[]{0, 20, 80};
            }
            case "block-tuning" -> {
                sizes = new int[]{1000000};
                blocks = new int[]{32, 64, 128, 256, 512, 1024};
                grids = new int[]{0};
            }
            default -> throw new IllegalArgumentException("Unknown profile: " + args[2]);
        }
        Files.createDirectories(out.getParent() == null ? Path.of(".") : out.getParent());
        Files.createDirectory(out);
        int warm = 2, repeats = 5;
        try(var raw=Files.newBufferedWriter(out.resolve("raw.csv"));var summary=Files.newBufferedWriter(out.resolve("median.csv"))){
            raw.write("records,block,requested_grid,actual_grid,iteration,cpu_ms,gpu_end_to_end_ms,h2d_ms,kernel_ms,d2h_ms,init_ms,native_ms,encoding_ms,process_ms,global_detection_ms,equivalent\n");
            summary.write("records,block,requested_grid,cpu_median_ms,gpu_median_ms,speedup,gpu_records_per_second,median_transfer_ms,transfer_fraction_of_end_to_end\n");
            for(int n:sizes){var logs=data(n);var reference=new SequentialAnalyzer().analyze(logs,0);for(int b:blocks)for(int g:grids){
                var analyzer=new CudaAnalyzer(new CudaConfiguration(exe,b,g,5,Duration.ofMinutes(3)));var cpus=new ArrayList<Double>();var gpus=new ArrayList<Double>();var transfers=new ArrayList<Double>();var fractions=new ArrayList<Double>();
                for(int r=-warm;r<repeats;r++){
                    long t=System.nanoTime();var cpu=new SequentialAnalyzer().analyze(logs,0);double c=(System.nanoTime()-t)/1e6;
                    t=System.nanoTime();var gpu=analyzer.execute(logs,0);double d=(System.nanoTime()-t)/1e6;
                    var validator=new ResultValidator();validator.requireMatch(reference,cpu);validator.requireMatch(reference,gpu.securityResult());var v=gpu.nativeResult();
                    if(r>=0){if(c<=0||d<=0)throw new IllegalStateException("Nonpositive measured duration");cpus.add(c);gpus.add(d);transfers.add(v.h2dMs()+v.d2hMs());fractions.add((v.h2dMs()+v.d2hMs())/d);
                        raw.write(String.format(Locale.ROOT,"%d,%d,%d,%d,%d,%.9f,%.9f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,true%n",n,b,g,v.gridSize(),r+1,c,d,v.h2dMs(),v.kernelMs(),v.d2hMs(),v.initializationMs(),v.nativeMs(),gpu.encodingNanos()/1e6,gpu.processNanos()/1e6,gpu.globalDetectionNanos()/1e6));raw.flush();}
                }
                double c=median(cpus),d=median(gpus);summary.write(String.format(Locale.ROOT,"%d,%d,%d,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f%n",n,b,g,c,d,c/d,n*1000.0/d,median(transfers),median(fractions)));summary.flush();System.out.printf(Locale.ROOT,"PASS n=%d block=%d grid=%d CPU=%.3fms GPU=%.3fms%n",n,b,g,c,d);
            }}
        }
        Files.writeString(out.resolve("PASS.txt"),"Every measured and warm-up run matched the sequential security reference.\n");
    }
}
