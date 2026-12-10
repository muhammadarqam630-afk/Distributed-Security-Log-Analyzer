package com.dsla.cuda;

import com.dsla.model.LogEntry;
import com.dsla.forkjoin.ForkJoinPartialResult;
import com.dsla.benchmark.ResultValidator;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.Duration;
import java.io.IOException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CudaAdapterTest {
    @TempDir Path dir;
    CudaConfiguration config(){return CudaConfiguration.defaults(dir.resolve("missing.exe"));}
    LogEntry row(String timestamp,String ip,String user,String status){return new LogEntry(timestamp,ip,user,status);}
    List<LogEntry> logs(){var a=new ArrayList<LogEntry>();for(int i=0;i<5;i++)a.add(row("2026-12-08 00:00:0"+i,"192.0.2.1","alice","failed"));a.add(row("2026-12-08 00:00:10","192.0.2.2","bob","SUCCESS"));a.add(row("bad","x","y","FAILED"));a.add(null);return a;}
    CudaNativeResult simulated(CudaInput in,CudaConfiguration c){return new CudaNativeResult(ForkJoinPartialResult.analyzeRange(in.logs,0,in.logs.size()),Math.max(1,(in.logs.size()+c.blockSize()-1)/c.blockSize()),c.blockSize(),0,0,0,0,0);}
    @Test void defaults(){assertEquals(256,config().blockSize());assertEquals(0,config().gridSize());}
    @Test void invalidBlock(){assertThrows(IllegalArgumentException.class,()->new CudaConfiguration(dir,33,0,5,Duration.ofSeconds(1)));}
    @Test void invalidGrid(){assertThrows(IllegalArgumentException.class,()->new CudaConfiguration(dir,256,-1,5,Duration.ofSeconds(1)));}
    @Test void invalidTimeout(){assertThrows(IllegalArgumentException.class,()->new CudaConfiguration(dir,256,0,5,Duration.ZERO));}
    @Test void invalidThreshold(){assertThrows(IllegalArgumentException.class,()->new CudaConfiguration(dir,256,0,0,Duration.ofSeconds(1)));}
    @Test void completeEquivalence() throws Exception {var logs=logs();var a=new CudaAnalyzer(config(),this::simulated).execute(logs,2);new ResultValidator().requireMatch(new SequentialAnalyzer().analyze(logs,2),a.securityResult());assertEquals(3,a.securityResult().getTotalAlerts());assertEquals(10,a.securityResult().getTotalLogs());}
    @Test void empty() throws Exception {var a=new CudaAnalyzer(config(),this::simulated).execute(List.of(),3);assertEquals(3,a.securityResult().getInvalidLogs());}
    @Test void combinesCountsAndDetectsAlertsAcrossBatches() throws Exception {
        var input=logs();
        var result=new CudaAnalyzer(config(),this::simulated,3).execute(input,2);
        assertEquals(3,result.batches());
        assertEquals(input.size(),result.nativeResult().statistics().totalLogs());
        new ResultValidator().requireMatch(new SequentialAnalyzer().analyze(input,2),result.securityResult());
    }
    @Test void missingExecutable(){assertThrows(IOException.class,()->new CudaAnalyzer(config()).execute(logs(),0));}
    @Test void negativeReaderCount(){assertThrows(IllegalArgumentException.class,()->new CudaAnalyzer(config(),this::simulated).execute(logs(),-1));}
    @Test void duplicateRows() throws Exception {var l=Collections.nCopies(7,row("2026-12-08 00:00:00","a","u","FAILED"));var a=new CudaAnalyzer(config(),this::simulated).execute(l,0);assertEquals(7,a.securityResult().getFailedLogins());}
    @Test void mismatchedFailureMap(){assertThrows(IOException.class,()->new CudaAnalyzer(config(),(i,c)->new CudaNativeResult(new ForkJoinPartialResult(i.logs.size(),1,5,2,Map.of("wrong",5),Map.of("alice",5)),1,256,0,0,0,0,0)).execute(logs(),0));}
    @Test void mismatchedClassification(){assertThrows(IOException.class,()->new CudaAnalyzer(config(),(i,c)->new CudaNativeResult(new ForkJoinPartialResult(i.logs.size(),2,5,1,Map.of("192.0.2.1",5),Map.of("alice",5)),1,256,0,0,0,0,0)).execute(logs(),0));}
    @Test void inputProtocol() throws Exception {var i=new CudaInput(logs());var p=dir.resolve("input");i.write(p);var lines=Files.readAllLines(p);assertEquals("DSLA_CUDA_V1 8 1 1",lines.get(0));assertEquals("1 2 0 0",lines.get(1));assertEquals("0 2 -1 -1",lines.get(7));assertEquals("0 0 -1 -1",lines.get(8));}
    Path output(String s) throws IOException {var p=dir.resolve("output");Files.writeString(p,s);return p;}
    String valid(){return "DSLA_CUDA_RESULT_V1\n8 1 5 2 1 256\n1 2 3 4 5\n5\n5\nEND\n";}
    @Test void parseResult() throws Exception {var r=CudaNativeResult.read(output(valid()),new CudaInput(logs()),config());assertEquals(5,r.statistics().failedLogins());assertEquals(2.0,r.kernelMs());}
    @Test void acceptsOccupancyLimitedAutomaticGrid() throws Exception {
        var input = new CudaInput(Collections.nCopies(1024,
                row("2026-12-08 00:00:00", "a", "u", "FAILED")));
        Path path = output("DSLA_CUDA_RESULT_V1\n1024 0 1024 0 2 256\n1 2 3 4 5\n1024\n1024\nEND\n");
        assertEquals(2, CudaNativeResult.read(path, input, config()).gridSize());
        var fixedGrid = new CudaConfiguration(dir, 256, 4, 5, Duration.ofSeconds(1));
        assertThrows(IOException.class, () -> CudaNativeResult.read(path, input, fixedGrid));
    }
    @Test void rejectBadHeader() throws Exception {var p=output(valid().replace("RESULT_V1","RESULT_V2"));var input=new CudaInput(logs());assertThrows(IOException.class,()->CudaNativeResult.read(p,input,config()));}
    @Test void rejectTrailing() throws Exception {var p=output(valid()+"extra\n");var i=new CudaInput(logs());assertThrows(IOException.class,()->CudaNativeResult.read(p,i,config()));}
    @Test void rejectCountMismatch() throws Exception {var p=output(valid().replace("8 1 5 2","8 1 6 2"));var i=new CudaInput(logs());assertThrows(IOException.class,()->CudaNativeResult.read(p,i,config()));}
    @Test void rejectNonfiniteTime() throws Exception {var p=output(valid().replace("1 2 3 4 5","1 NaN 3 4 5"));var i=new CudaInput(logs());assertThrows(IOException.class,()->CudaNativeResult.read(p,i,config()));}
    @Test void rejectMapMismatch() throws Exception {var p=output(valid().replace("\n5\n5\n","\n4\n5\n"));var i=new CudaInput(logs());assertThrows(IOException.class,()->CudaNativeResult.read(p,i,config()));}
    @Test void readsHighCardinalityHistogramsAndRejectsExtraCounts() throws Exception {
        int size = 10_000;
        var rows = new ArrayList<LogEntry>(size);
        for (int i = 0; i < size; i++) {
            rows.add(row("2026-12-08 00:00:00", "address-" + i, "user-" + i, "FAILED"));
        }
        var input = new CudaInput(rows);
        String histogram = "1 ".repeat(size);
        String prefix = "DSLA_CUDA_RESULT_V1\n10000 0 10000 0 40 256\n1 2 3 4 5\n";
        Path path = output(prefix + histogram + "\n" + histogram + "\nEND\n");
        assertEquals(size, CudaNativeResult.read(path, input, config()).statistics().failedLogins());
        Path extra = output(prefix + histogram + "0\n" + histogram + "\nEND\n");
        assertThrows(IOException.class, () -> CudaNativeResult.read(extra, input, config()));
    }
}
