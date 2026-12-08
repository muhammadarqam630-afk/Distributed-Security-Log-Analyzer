package com.dsla.desktop.backend;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DesktopBackendTest {
    @TempDir Path dir;
    private RunRequest request() throws IOException {
        Path input=dir.resolve("sample data.csv");Files.writeString(input,"timestamp,ip,username,status\n");
        return new RunRequest(Engine.SEQUENTIAL,input,4,4,2,5,1024,128,60,null,null,256,"python");
    }
    @Test void requestRoundTrip() throws Exception {var r=request();Path path=dir.resolve("request.properties");r.save(path);assertEquals(r,RunRequest.load(path));}
    @Test void rejectsMissingInput() {assertThrows(IllegalArgumentException.class,()->new RunRequest(Engine.SEQUENTIAL,dir.resolve("missing.csv"),4,4,2,5,1024,128,60,null,null,256,"python"));}
    @Test void rejectsOutOfRangeThreads() throws Exception {var r=request();assertThrows(IllegalArgumentException.class,()->new RunRequest(r.engine(),r.dataset(),17,4,2,5,1024,128,60,null,null,256,"python"));}
    @Test void rejectsNonPowerOfTwoBlock() throws Exception {var r=request();assertThrows(IllegalArgumentException.class,()->new RunRequest(r.engine(),r.dataset(),4,4,2,5,1024,128,60,null,null,96,"python"));}
    @Test void missingCudaIsNotCpuFallback() throws Exception {var r=request();assertThrows(IllegalArgumentException.class,()->r.withEngine(Engine.CUDA));}
    @Test void cancellationIsPersistent() throws Exception {var t=new RunController.Cancellation();assertFalse(t.requested());t.check();t.cancel();assertTrue(t.requested());assertThrows(InterruptedException.class,t::check);}
    @Test void medianPreservesInputAndRejectsBadTime(){double[] data={8,2,4,6};assertEquals(5,DesktopBenchmark.median(data));assertArrayEquals(new double[]{8,2,4,6},data);assertThrows(IllegalArgumentException.class,()->DesktopBenchmark.median(new double[]{Double.NaN}));}
    @Test void duplicateWorkerEndpointsRejected()throws Exception{Path p=dir.resolve("workers.tsv");Files.writeString(p,"a\t127.0.0.1\t9000\t1\nb\t127.0.0.1\t9000\t1\n");assertThrows(IOException.class,()->LocalWorkers.read(p));}
    @Test void workerConfigAcceptsBomAndComments()throws Exception{Path p=dir.resolve("workers.tsv");Files.writeString(p,"\uFEFF# config\na\t127.0.0.1\t9000\t1\n");assertEquals(1,LocalWorkers.read(p).size());assertEquals("a",LocalWorkers.read(p).get(0).id());}
    @Test void reportParserUsesExistingGenerator()throws Exception{var r=new com.dsla.model.AnalysisResult();r.incrementSuccessfulLogins();r.incrementInvalidLogs();String text=new com.dsla.report.ReportGenerator().generateReport(r);var result=ReportSnapshot.parse(text);assertEquals(2,result.total());assertEquals(1,result.valid());assertEquals(1,result.invalid());assertEquals(0,result.alertCount());}
    @Test void reportParserRejectsCorruptTotals()throws Exception{var r=new com.dsla.model.AnalysisResult();r.incrementSuccessfulLogins();String text=new com.dsla.report.ReportGenerator().generateReport(r);assertThrows(IOException.class,()->ReportSnapshot.parse(text.replace("Total Logs: 1","Total Logs: 99")));}
    @Test void reportParserRejectsMissingAlerts()throws Exception{var r=new com.dsla.model.AnalysisResult();String text=new com.dsla.report.ReportGenerator().generateReport(r);assertThrows(IOException.class,()->ReportSnapshot.parse(text.replace("Total Alerts: 0","Total Alerts: 2")));}
}
