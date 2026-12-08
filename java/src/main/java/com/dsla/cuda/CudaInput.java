package com.dsla.cuda;

import com.dsla.model.LogEntry;
import com.dsla.forkjoin.ForkJoinPartialResult;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Java preserves existing CSV, timestamp and identifier semantics. GPU classifies the encoded rows. */
final class CudaInput {
    static final int MAX_RECORDS = 2_000_000;
    final List<LogEntry> logs;
    final List<String> ips, users;
    private final int[] records;
    final int expectedSuccessful, expectedInvalid;
    CudaInput(List<LogEntry> input) throws InterruptedException {
        Objects.requireNonNull(input);
        if (input.size() > MAX_RECORDS) throw new IllegalArgumentException("CUDA record limit exceeded");
        logs = Collections.unmodifiableList(new ArrayList<>(input));
        var ipIds = new LinkedHashMap<String,Integer>();
        var userIds = new LinkedHashMap<String,Integer>();
        records = new int[Math.multiplyExact(logs.size(),4)];
        int successful=0, invalid=0;
        for (int i=0;i<logs.size();i++) {
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException("CUDA encoding interrupted");
            var log = logs.get(i);
            var kind = ForkJoinPartialResult.classify(log);
            if(kind==ForkJoinPartialResult.Classification.SUCCESS) successful++;
            if(kind==ForkJoinPartialResult.Classification.INVALID) invalid++;
            int status = log == null || log.getStatus() == null ? 0 : switch(log.getStatus().toUpperCase(Locale.ROOT)) {
                case "SUCCESS" -> 1; case "FAILED" -> 2; default -> 0;
            };
            int offset=4*i;
            records[offset] = kind == ForkJoinPartialResult.Classification.INVALID ? 0 : 1;
            records[offset+1] = status;
            records[offset+2] = records[offset+3] = -1;
            if(kind == ForkJoinPartialResult.Classification.FAILED) {
                records[offset+2] = ipIds.computeIfAbsent(log.getIpAddress(), k -> ipIds.size());
                records[offset+3] = userIds.computeIfAbsent(log.getUsername(), k -> userIds.size());
            }
        }
        ips = List.copyOf(ipIds.keySet()); users = List.copyOf(userIds.keySet());
        expectedSuccessful=successful; expectedInvalid=invalid;
    }
    void write(Path path) throws IOException, InterruptedException {
        try(var w=Files.newBufferedWriter(path,StandardCharsets.US_ASCII)) {
            w.write("DSLA_CUDA_V1 " + logs.size() + " " + ips.size() + " " + users.size()); w.newLine();
            for(int i=0;i<records.length;i+=4) {
                if(Thread.currentThread().isInterrupted()) throw new InterruptedException("CUDA input write interrupted");
                w.write(records[i]+" "+records[i+1]+" "+records[i+2]+" "+records[i+3]);w.newLine();
            }
        }
    }
}
