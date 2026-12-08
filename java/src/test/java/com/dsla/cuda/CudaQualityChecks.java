package com.dsla.cuda;

import com.dsla.model.LogEntry;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

/** Synthetic protocol fixtures, never hardware measurements. Also runnable without JUnit. */
public final class CudaQualityChecks {
    private CudaQualityChecks() {}
    private static void check(boolean condition) { if (!condition) throw new AssertionError("CUDA protocol check failed"); }
    private static final String GOOD = "DSLA_CUDA_RESULT_V1\n4 1 2 1 1 256\n1 2 3 4 5\n1 1\n2\nEND\n";
    private static List<LogEntry> rows() { return List.of(
        new LogEntry("2026-01-01 00:00:00","a","u","FAILED"),
        new LogEntry("2026-01-01 00:00:01","b","u","FAILED"),
        new LogEntry("2026-01-01 00:00:02","c","v","SUCCESS"),
        new LogEntry("bad","a","u","FAILED")); }
    public static void positive() throws Exception {
        Path p=Files.createTempFile("cuda-check", ".txt");
        try { Files.writeString(p,GOOD); var r=CudaNativeResult.read(p,new CudaInput(rows()),CudaConfiguration.defaults(p));
            check(r.statistics().successfulLogins()==1 && r.statistics().invalidLogs()==1 && r.statistics().failuresByIp().equals(Map.of("a",1,"b",1)));
        } finally { Files.deleteIfExists(p); }
    }
    public static void negative() throws Exception {
        Path p=Files.createTempFile("cuda-check", ".txt");
        var invalid=List.of(GOOD.replace("4 1 2 1","4 0 2 2"), GOOD.replace("4 1 2 1","4 2 2 0"),
            GOOD.replace("1 256","2 256"), GOOD.replace("1 256","1 128"),
            GOOD.replace("1 2 3 4 5","1 Infinity 3 4 5"), GOOD.replace("1 2 3 4 5","-1 2 3 4 5"),
            GOOD.replace("1 1\n2","2 0\n1"), GOOD.replace("1 1\n2","-1 3\n2"),
            GOOD.replace("1 1\n2","1 1 0\n2"), GOOD.replace("END\n",""), GOOD+"extra\n", GOOD.replace("RESULT_V1","RESULT_V2"));
        try { var input=new CudaInput(rows()); var cfg=CudaConfiguration.defaults(p);
            for (int i=0;i<invalid.size();i++) { Files.writeString(p,invalid.get(i));
                try { CudaNativeResult.read(p,input,cfg); throw new AssertionError("Accepted invalid CUDA fixture "+i); } catch(IOException expected) { /* correct rejection */ }
            }
        } finally { Files.deleteIfExists(p); }
    }
    public static void main(String[] args) throws Exception { positive(); negative(); System.out.println("CUDA_PROTOCOL_QUALITY_PASS cases=13"); }
}
