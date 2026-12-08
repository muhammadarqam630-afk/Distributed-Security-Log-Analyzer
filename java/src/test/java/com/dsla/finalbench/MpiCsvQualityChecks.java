package com.dsla.finalbench;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
public final class MpiCsvQualityChecks {
    private static void check(boolean ok){if(!ok)throw new AssertionError("MPI CSV quality check failed");}
    public static void quoting() throws Exception {
        check(MpiProcessAdapter.fields("a,\"b,c\",\"d\"\"e\",").equals(List.of("a","b,c","d\"e","")));
        for(String row:List.of("a,b\"c\"","a,\"b\"c","a,\"b", "a,\"b\" ")) {try{MpiProcessAdapter.fields(row);throw new AssertionError("Accepted bad CSV: "+row);}catch(IOException expected){}}
    }
    public static void files() throws Exception {
        Path p=Files.createTempFile("mpi-csv", ".csv");try {
            Files.writeString(p,"\uFEFFa,b\n1,2\n");check(MpiProcessAdapter.read(p).get(0).get("a").equals("1"));
            for(String bad:List.of("a,a\n1,2\n", "a,\n1,2\n", "a,b\n1\n", "")) {
                Files.writeString(p,bad);try{MpiProcessAdapter.read(p);throw new AssertionError("Accepted bad evidence file");}catch(IOException expected){}
            }
        }finally{Files.deleteIfExists(p);}
    }
    public static void main(String[] a)throws Exception{quoting();files();System.out.println("MPI_CSV_QUALITY_PASS");}
}
