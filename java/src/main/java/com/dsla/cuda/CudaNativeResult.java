package com.dsla.cuda;

import com.dsla.forkjoin.ForkJoinPartialResult;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Strict versioned native output parser; no native text is interpreted as a command. */
public record CudaNativeResult(ForkJoinPartialResult statistics, int gridSize, int blockSize,
                               double h2dMs, double kernelMs, double d2hMs, double initializationMs, double nativeMs) {
    public CudaNativeResult {
        Objects.requireNonNull(statistics);
        if(gridSize<1||gridSize>65535||blockSize<32||blockSize>1024||(blockSize&(blockSize-1))!=0) throw new IllegalArgumentException("Invalid launch result");
        for(double v:new double[]{h2dMs,kernelMs,d2hMs,initializationMs,nativeMs})
            if(!Double.isFinite(v)||v<0) throw new IllegalArgumentException("Invalid CUDA timing");
    }
    static CudaNativeResult read(Path path,CudaInput input,CudaConfiguration cfg) throws IOException {
        if(Files.size(path)>64L*1024*1024) throw new IOException("CUDA result exceeds size bound");
        try(var r=Files.newBufferedReader(path,StandardCharsets.US_ASCII)) {
            if(!"DSLA_CUDA_RESULT_V1".equals(r.readLine())) throw new IllegalArgumentException("Invalid CUDA result header");
            var counts=tokens(r.readLine(),6);var ms=tokens(r.readLine(),5);
            int n=integer(counts[0]), s=integer(counts[1]), f=integer(counts[2]), v=integer(counts[3]), g=integer(counts[4]), b=integer(counts[5]);
            // Native auto-sizing may choose fewer blocks based on device occupancy.
            int maximumAutoGrid = Math.min(65535, Math.max(1, (input.logs.size() + cfg.blockSize() - 1) / cfg.blockSize()));
            if (n != input.logs.size() || b != cfg.blockSize()
                    || (cfg.gridSize() != 0 ? g != cfg.gridSize() : g > maximumAutoGrid)) {
                throw new IllegalArgumentException("CUDA response does not match request");
            }
            // Reject inconsistent classification at the native protocol boundary, before exposing statistics.
            if (s != input.expectedSuccessful || v != input.expectedInvalid
                    || f != n - input.expectedSuccessful - input.expectedInvalid) {
                throw new IllegalArgumentException("CUDA classification counts differ from encoded input");
            }
            var ip=map(r.readLine(),input.ips); var user=map(r.readLine(),input.users);
            if(!"END".equals(r.readLine())||r.readLine()!=null) throw new IllegalArgumentException("Incomplete or trailing CUDA output");
            return new CudaNativeResult(new ForkJoinPartialResult(n,s,f,v,ip,user),g,b,
                    Double.parseDouble(ms[0]),Double.parseDouble(ms[1]),Double.parseDouble(ms[2]),Double.parseDouble(ms[3]),Double.parseDouble(ms[4]));
        } catch(IllegalArgumentException e) {throw new IOException("Invalid CUDA result: "+e.getMessage(),e);}
    }
    private static String[] tokens(String line,int expected) {
        if(line==null) throw new IllegalArgumentException("Missing result line");
        String[] t=line.isBlank()?new String[0]:line.trim().split("\\s+");
        if(t.length!=expected) throw new IllegalArgumentException("Unexpected result field count"); return t;
    }
    private static int integer(String s) {int i=Integer.parseInt(s);if(i<0) throw new IllegalArgumentException("Negative result count");return i;}
    private static Map<String,Integer> map(String line,List<String> names) {
        if (line == null) {
            throw new IllegalArgumentException("Missing histogram");
        }
        var result = new HashMap<String, Integer>();
        int index = 0;
        for (String name : names) {
            while (index < line.length() && Character.isWhitespace(line.charAt(index))) {
                index++;
            }
            int start = index;
            while (index < line.length() && !Character.isWhitespace(line.charAt(index))) {
                index++;
            }
            if (start == index) {
                throw new IllegalArgumentException("Missing histogram count");
            }
            int count = Integer.parseInt(line, start, index, 10);
            if (count < 0) {
                throw new IllegalArgumentException("Negative result count");
            }
            if (count > 0) {
                result.put(name, count);
            }
        }
        while (index < line.length() && Character.isWhitespace(line.charAt(index))) {
            index++;
        }
        if (index != line.length()) {
            throw new IllegalArgumentException("Unexpected histogram count");
        }
        return result;
    }
}
