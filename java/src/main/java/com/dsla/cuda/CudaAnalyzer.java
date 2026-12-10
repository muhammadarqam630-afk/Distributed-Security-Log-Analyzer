package com.dsla.cuda;

import com.dsla.model.*;
import com.dsla.detection.ThreatDetector;
import com.dsla.forkjoin.ForkJoinPartialResult;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.*;

/** GPU counts/maps + unchanged global Java security rules. No silent CPU fallback. */
public final class CudaAnalyzer {
    private static final DateTimeFormatter FORMAT=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);
    @FunctionalInterface interface Transport {CudaNativeResult run(CudaInput input,CudaConfiguration config) throws IOException,InterruptedException;}
    public record Execution(AnalysisResult securityResult,CudaNativeResult nativeResult,long encodingNanos,long processNanos,long globalDetectionNanos,long totalNanos,int batches) {}
    private final CudaConfiguration configuration;
    private final Transport transport;
    private final int batchSize;
    public CudaAnalyzer(CudaConfiguration configuration){this(configuration,CudaProcess::execute);}
    CudaAnalyzer(CudaConfiguration configuration,Transport transport){this(configuration,transport,CudaInput.MAX_RECORDS);}
    CudaAnalyzer(CudaConfiguration configuration,Transport transport,int batchSize){
        this.configuration=Objects.requireNonNull(configuration);
        this.transport=Objects.requireNonNull(transport);
        if(batchSize<1||batchSize>CudaInput.MAX_RECORDS)throw new IllegalArgumentException("Invalid CUDA batch size");
        this.batchSize=batchSize;}
    public Execution execute(List<LogEntry> logs,int readerInvalidRecords) throws IOException,InterruptedException {
        Objects.requireNonNull(logs);if(readerInvalidRecords<0) throw new IllegalArgumentException("Negative reader-invalid count");
        int total=Math.addExact(logs.size(),readerInvalidRecords);
        long start=System.nanoTime(),encodingNanos=0,processNanos=0;
        var statistics=ForkJoinPartialResult.empty();
        int grid=1,batches=0;
        double h2d=0,kernel=0,d2h=0,initialization=0,nativeMs=0;
        int from=0;
        do {
            int to=from+Math.min(batchSize,logs.size()-from);
            long batchStart=System.nanoTime();
            var input=new CudaInput(logs.subList(from,to));
            long encoded=System.nanoTime();
            var batch=transport.run(input,configuration);
            encodingNanos+=encoded-batchStart;
            processNanos+=System.nanoTime()-encoded;
            var counts=batch.statistics();
            if(counts.totalLogs()!=input.logs.size())throw new IOException("CUDA record coverage mismatch");
            if(counts.successfulLogins()!=input.expectedSuccessful||counts.invalidLogs()!=input.expectedInvalid)
                throw new IOException("CUDA classification count mismatch");
            statistics=statistics.merge(counts);
            grid=Math.max(grid,batch.gridSize());
            h2d+=batch.h2dMs();
            kernel+=batch.kernelMs();
            d2h+=batch.d2hMs();
            initialization+=batch.initializationMs();
            nativeMs+=batch.nativeMs();
            batches++;
            from=to;
        } while(from<logs.size());
        var s=statistics;
        var nativeResult=new CudaNativeResult(s,grid,configuration.blockSize(),h2d,kernel,d2h,initialization,nativeMs);
        long processed=System.nanoTime();
        var detector=new ThreatDetector(configuration.failureThreshold());
        for(var log:logs){
            if(Thread.currentThread().isInterrupted()) throw new InterruptedException("CUDA global detection interrupted");
            if(log==null||log.getTimestamp()==null||!"FAILED".equals(log.getStatus()==null?null:log.getStatus().toUpperCase(Locale.ROOT))) continue;
            try{detector.processLog(LocalDateTime.parse(log.getTimestamp(),FORMAT),log.getIpAddress(),log.getUsername(),"FAILED");}
            catch(java.time.format.DateTimeParseException ignored){}
        }
        var alerts=detector.finish();
        if(alerts.getFailedLogins()!=s.failedLogins()||!alerts.getFailuresByIp().equals(s.failuresByIp())||!alerts.getFailuresByUsername().equals(s.failuresByUsername())) throw new IOException("CUDA failure statistics differ from global event history");
        var result=new AnalysisResult(total,s.successfulLogins(),s.failedLogins(),s.failuresByIp(),s.failuresByUsername(),Map.of(),Map.of());
        if(result.getInvalidLogs()!=Math.addExact(s.invalidLogs(),readerInvalidRecords)) throw new IOException("CUDA invalid count mismatch");
        alerts.getAlerts().forEach(result::addAlert);result.setExecutionMode("CUDA");long finished=System.nanoTime();result.setExecutionTimeNanos(finished-start);
        return new Execution(result,nativeResult,encodingNanos,processNanos,finished-processed,finished-start,batches);
    }
    public AnalysisResult analyze(List<LogEntry> logs,int readerInvalidRecords) throws IOException,InterruptedException {return execute(logs,readerInvalidRecords).securityResult();}
}
