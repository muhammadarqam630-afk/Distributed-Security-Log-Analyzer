package com.dsla.cuda;

import com.dsla.model.*;
import com.dsla.detection.ThreatDetector;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.*;

/** GPU counts/maps + unchanged global Java security rules. No silent CPU fallback. */
public final class CudaAnalyzer {
    private static final DateTimeFormatter FORMAT=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);
    @FunctionalInterface interface Transport {CudaNativeResult run(CudaInput input,CudaConfiguration config) throws IOException,InterruptedException;}
    public record Execution(AnalysisResult securityResult,CudaNativeResult nativeResult,long encodingNanos,long processNanos,long globalDetectionNanos,long totalNanos) {}
    private final CudaConfiguration configuration;
    private final Transport transport;
    public CudaAnalyzer(CudaConfiguration configuration){this(configuration,CudaProcess::execute);}
    CudaAnalyzer(CudaConfiguration configuration,Transport transport){this.configuration=Objects.requireNonNull(configuration);this.transport=Objects.requireNonNull(transport);}
    public Execution execute(List<LogEntry> logs,int readerInvalidRecords) throws IOException,InterruptedException {
        Objects.requireNonNull(logs);if(readerInvalidRecords<0) throw new IllegalArgumentException("Negative reader-invalid count");
        int total=Math.addExact(logs.size(),readerInvalidRecords);
        long start=System.nanoTime();var input=new CudaInput(logs);long encoded=System.nanoTime();
        var nativeResult=transport.run(input,configuration);long processed=System.nanoTime();var s=nativeResult.statistics();
        if(s.totalLogs()!=input.logs.size()) throw new IOException("CUDA record coverage mismatch");
        if(s.successfulLogins()!=input.expectedSuccessful||s.invalidLogs()!=input.expectedInvalid) throw new IOException("CUDA classification count mismatch");
        var detector=new ThreatDetector(configuration.failureThreshold());
        for(var log:input.logs){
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
        return new Execution(result,nativeResult,encoded-start,processed-encoded,finished-processed,finished-start);
    }
    public AnalysisResult analyze(List<LogEntry> logs,int readerInvalidRecords) throws IOException,InterruptedException {return execute(logs,readerInvalidRecords).securityResult();}
}
