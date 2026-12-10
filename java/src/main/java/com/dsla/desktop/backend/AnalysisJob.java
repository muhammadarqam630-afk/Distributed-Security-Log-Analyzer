package com.dsla.desktop.backend;

import java.io.IOException;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.model.*;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.parallel.MultithreadedAnalyzer;
import com.dsla.producerconsumer.ProducerConsumerAnalyzer;
import com.dsla.forkjoin.ForkJoinAnalyzer;
import com.dsla.benchmark.phase6.*;
import com.dsla.cuda.*;
import com.dsla.finalbench.*;
import com.dsla.mpi.MpiSecurity;
import com.dsla.report.ReportGenerator;
import java.nio.file.*;
import java.time.Duration;
import java.time.LocalTime;
import java.util.*;
import static com.dsla.benchmark.phase6.DistributedEngine.*;

/** Child JVM: execute a real engine and verify complete security equivalence before publishing. */
public final class AnalysisJob {
    private AnalysisJob(){}
    public static void main(String[] a)throws Exception{
        if(a.length!=1)throw new IllegalArgumentException("Request properties file required");
        Path request=Path.of(a[0]).toAbsolutePath();Path out=request.getParent();RunRequest r=RunRequest.load(request);
        String inputHash=ComparisonMain.sha(r.dataset());
        System.out.println("Engine: "+r.engine()+" | Dataset: "+r.dataset());
        String report,digest;
        if (r.engine()!=Engine.ADVANCED_DETECTION && LargeDatasetAnalysis.applies(r.dataset())) {
            AnalysisResult actual=LargeDatasetAnalysis.run(r,out,LargeDatasetAnalysis.BATCH_RECORDS);
            report=new ReportGenerator().generateReport(actual);
            digest=MpiSecurity.digest(actual);
        }else if(r.engine()==Engine.MPI){
            var evidence=new MpiProcessAdapter().execute(Path.of("."),r.python(),new MpiProcessAdapter.Request(r.dataset(),out.resolve("mpi"),r.ranks(),r.threshold(),0,1,Duration.ofSeconds(Math.max(2,r.timeoutSeconds()-2))));
            report=Files.readString(evidence.output().resolve("security.txt"));digest=evidence.securitySha256();
            if(!inputHash.equals(evidence.datasetSha256()))throw new IllegalStateException("MPI dataset changed");
            System.out.println("MPI adapter verified "+evidence.ranks()+" ranks; multicore deployment.");
        }else{
            LogReader reader=new LogReader();List<LogEntry> logs=Collections.unmodifiableList(reader.readLogs(r.dataset().toString()));int invalid=reader.getInvalidRecords();
            AnalysisResult actual;
            if (r.engine()==Engine.DISTRIBUTED && r.workerFile()==null) {
                try (var workers=new LocalWorkers(out,r.workers())) {
                    actual=runEngine(r,logs,invalid,workers.list(),out);
                }
            } else {
                actual=runEngine(r,logs,invalid,List.of(),out);
            }
            AnalysisResult expected=new SequentialAnalyzer(r.threshold()).analyze(logs,invalid);
            digest=MpiSecurity.digest(actual);
            if (r.engine() == Engine.ADVANCED_DETECTION) {
                var baseline = new AnalysisResult(actual.getTotalLogs(), actual.getSuccessfulLogins(),
                        actual.getFailedLogins(), actual.getFailuresByIp(), actual.getFailuresByUsername(),
                        actual.getSuspiciousIps(), actual.getSuspiciousUsernames());
                actual.getAlerts().stream().filter(alert -> alert.getRiskScore().isEmpty())
                        .forEach(baseline::addAlert);
                MpiSecurity.requireMatch(expected,baseline);
            } else {
                MpiSecurity.requireMatch(expected,actual);
                if(!digest.equals(MpiSecurity.digest(expected)))throw new IllegalStateException("Complete security fingerprint mismatch");
            }
            actual.setExecutionMode(r.engine().toString());report=new ReportGenerator().generateReport(actual);
        }
        if(!inputHash.equals(ComparisonMain.sha(r.dataset())))throw new IllegalStateException("Dataset changed during execution");
        ReportSnapshot snapshot=ReportSnapshot.parse(report.replace("\r\n","\n"));
        Path path=out.resolve("security.txt");Files.writeString(path,snapshot.report(),StandardOpenOption.CREATE_NEW);
        Properties meta=new Properties();meta.setProperty("engine",r.engine().name());meta.setProperty("dataset_sha256",inputHash);meta.setProperty("security_sha256",digest);meta.setProperty("report_sha256",ComparisonMain.sha(path));meta.setProperty("threshold",String.valueOf(r.threshold()));
        try(var writer=Files.newBufferedWriter(out.resolve("verified.properties"),StandardOpenOption.CREATE_NEW)){meta.store(writer,"Verified complete security findings");}
        System.out.println("DSLA_DESKTOP_ANALYSIS_PASS engine="+r.engine().name()+" records="+snapshot.total()+" alerts="+snapshot.alertCount());
    }
    static AnalysisResult runEngine(RunRequest r,List<LogEntry> logs,int invalid,List<Worker> workers,Path out)
            throws Exception {
        long start=System.nanoTime();
        AnalysisResult actual=switch(r.engine()){
            case SEQUENTIAL -> new SequentialAnalyzer(r.threshold()).analyze(logs,invalid);
            case ADVANCED_DETECTION -> SequentialAnalyzer.withAdvancedDetection(r.threshold(),
                    DetectionWindows.uniform(Duration.ofSeconds(60)),
                    new LoginHours(LocalTime.of(9,0),LocalTime.of(17,0))).analyze(logs,invalid);
            case MULTITHREADED -> new MultithreadedAnalyzer(r.threads()).analyzeSecurity(logs,invalid,r.threshold());
            case PRODUCER_CONSUMER -> new ProducerConsumerAnalyzer(r.threads(),r.queue()).analyzeSecurity(logs,invalid,r.threshold());
            case FORK_JOIN -> new ForkJoinAnalyzer(r.threads(),r.chunk(),r.threshold()).analyze(logs,invalid);
            case DISTRIBUTED -> r.workerFile()==null
                    ?MonitoredWorkerRun.execute(r,logs,invalid,workers,out,System.out)
                    :externalWorkers(r,logs,invalid,out);
            case CUDA -> {
                var execution=new CudaAnalyzer(new CudaConfiguration(r.cudaExecutable(),r.cudaBlock(),0,r.threshold(),
                        Duration.ofSeconds(Math.max(1,r.timeoutSeconds()-2)))).execute(logs,invalid);
                System.out.println("CUDA batches completed: "+execution.batches());
                yield execution.securityResult();
            }
            case MPI -> throw new IllegalArgumentException("MPI requires a dataset file");
        };
        actual.setExecutionTimeNanos(System.nanoTime()-start);
        return actual;
    }
    private static AnalysisResult externalWorkers(RunRequest request, List<LogEntry> logs, int invalid, Path directory)
            throws Exception {
        var endpoints = LocalWorkers.read(request.workerFile());
        com.dsla.distributed.security.TlsTransport tls;
        try {
            tls = com.dsla.distributed.security.TlsSettings.loadEnvironment();
        } catch (IllegalArgumentException | IOException invalidTls) {
            throw new IOException("Secure worker configuration is invalid. Check the identity and trust files.");
        }
        if (tls == null) return distributed(request, logs, invalid, endpoints);
        var audit = new com.dsla.distributed.security.SecurityAudit("desktop");
        audit.record(com.dsla.distributed.security.SecurityAudit.Event.TLS_JOB_STARTED);
        try {
            var client = com.dsla.distributed.coordinator.WorkerClient.secure(3000, 10000, 15000, tls);
            var result = MonitoredWorkerRun.execute(request, logs, invalid, endpoints, directory, System.out, client);
            audit.record(com.dsla.distributed.security.SecurityAudit.Event.TLS_JOB_COMPLETED);
            return result;
        } catch (InterruptedException interrupted) {
            audit.record(com.dsla.distributed.security.SecurityAudit.Event.TLS_JOB_FAILED);
            throw interrupted;
        } catch (Exception failed) {
            audit.record(com.dsla.distributed.security.SecurityAudit.Event.TLS_JOB_FAILED);
            throw new IOException("Authenticated worker analysis failed. Check worker availability and certificate identity.");
        }
    }
    private static AnalysisResult distributed(RunRequest r,List<LogEntry> logs,int invalid,List<Worker> workers)throws Exception{
        double[] weights=new double[workers.size()];Arrays.fill(weights,1);
        var tasks=DistributedBenchmark.tasks(logs.size(),workers,weights,WorkloadAllocator.Strategy.EQUAL);
        var settings=new Settings(LocalMode.SEQUENTIAL,r.chunk(),r.threshold(),3000,10000,3,Fault.NONE);
        var execution=new DistributedAdapter().analyze(logs,invalid,workers,tasks,settings);ExecutionAudit.verify(tasks,workers,settings,execution);
        System.out.println("Actual TCP workers configured: "+workers.size()+"; accepted tasks: "+tasks.size()+"; attempts: "+execution.attempts().size());
        return execution.result();
    }
}
