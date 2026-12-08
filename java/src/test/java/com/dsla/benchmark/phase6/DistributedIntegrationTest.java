package com.dsla.benchmark.phase6;

import com.dsla.benchmark.ResultValidator;
import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.distributed.worker.WorkerServer;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static com.dsla.benchmark.phase6.DistributedEngine.*;
import static com.dsla.benchmark.phase6.WorkloadAllocator.Strategy.*;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(60)
class DistributedIntegrationTest {
    @TempDir Path temp;
    private final DistributedAdapter adapter=new DistributedAdapter();

    private static WorkerServer server(String id)throws Exception {
        return new WorkerServer(id,InetAddress.getByName("127.0.0.1"),0,2,8,4,5000,15000,1000);
    }
    private static Worker endpoint(WorkerServer server,int threads){
        return new Worker(server.workerId(),"127.0.0.1",server.port(),threads);
    }
    private static Settings settings(LocalMode mode,int failureThreshold,Fault fault){
        return new Settings(mode,2,failureThreshold,1000,fault==Fault.TIMEOUT?1000:5000,3,fault);
    }
    private static List<LogEntry> success(int n){
        return Collections.nCopies(n,new LogEntry("2026-12-07 10:00:00","192.0.2.1","user","SUCCESS"));
    }
    private static List<LogEntry> attack(int kind){
        List<LogEntry> logs=new ArrayList<>();
        for(int i=0;i<6;i++)logs.add(new LogEntry("2026-12-07 10:00:0"+i,
            kind==1?"192.0.2."+(i+1):"192.0.2.1",kind==2?"user-"+i:"admin","FAILED"));
        return logs;
    }
    private static List<Task> plan(List<LogEntry> logs,List<Worker> workers,double[] weights,WorkloadAllocator.Strategy strategy){
        return DistributedBenchmark.tasks(logs.size(),workers,weights,strategy);
    }
    private Execution run(List<LogEntry> logs,int invalid,List<Worker> workers,double[] weights,WorkloadAllocator.Strategy strategy,Settings settings)throws Exception{
        var tasks=plan(logs,workers,weights,strategy);
        var result=adapter.analyze(logs,invalid,workers,tasks,settings);
        new ResultValidator().requireMatch(new SequentialAnalyzer(settings.failureThreshold()).analyze(logs,invalid),result.result());
        ExecutionAudit.verify(tasks,workers,settings,result);
        assertEquals(logs.size(),result.attempts().stream().filter(Attempt::accepted).mapToInt(Attempt::records).sum());
        for(Attempt a:result.attempts())if(a.accepted()){
            assertTrue(a.requestBytes()>ProtocolConstants.HEADER_BYTES);
            assertTrue(a.responseBytes()>ProtocolConstants.HEADER_BYTES);
            assertTrue(a.workerComputeMs()>=0);
            assertTrue(a.rpcMs()>=a.workerComputeMs());
        }
        return result;
    }
    private Execution two(List<LogEntry> logs,int invalid,LocalMode mode,int failureThreshold,double[] weights,WorkloadAllocator.Strategy strategy,Fault fault)throws Exception{
        try(var a=server("a");var b=server("b")){
            a.start();b.start();var workers=List.of(endpoint(a,2),endpoint(b,2));
            return run(logs,invalid,workers,weights,strategy,settings(mode,failureThreshold,fault));
        }
    }
    private static Map<String,Integer> recordsByWorker(Execution e){
        Map<String,Integer> counts=new HashMap<>();
        for(Attempt a:e.attempts())if(a.accepted())counts.merge(a.workerId(),a.records(),Integer::sum);
        return counts;
    }
    private static void awaitSuccessfulTasks(WorkerServer server,long expected)throws InterruptedException {
        long deadline=System.nanoTime()+2_000_000_000L;
        while(server.snapshot().successfulTasks()<expected && System.nanoTime()<deadline)Thread.sleep(10);
        assertEquals(expected,server.snapshot().successfulTasks());
    }
    @Test void oneRealWorker()throws Exception{
        try(var a=server("a")){
            a.start();var e=run(attack(0),0,List.of(endpoint(a,1)),new double[]{1},EQUAL,settings(LocalMode.SEQUENTIAL,5,Fault.NONE));
            assertEquals(Map.of("a",6),recordsByWorker(e));awaitSuccessfulTasks(a,1);
        }
    }
    @Test void twoRealWorkers()throws Exception{
        assertEquals(Map.of("a",3,"b",3),recordsByWorker(two(attack(0),0,LocalMode.SEQUENTIAL,5,new double[]{1,1},EQUAL,Fault.NONE)));
    }
    @Test void equalAllocationCoversOddCount()throws Exception{
        var e=two(success(9),0,LocalMode.SEQUENTIAL,5,new double[]{1,5},EQUAL,Fault.NONE);
        assertEquals(Map.of("a",5,"b",4),recordsByWorker(e));
    }
    @Test void weightedAllocationActuallyReachesPreferredWorkers()throws Exception{
        var e=two(success(1000),0,LocalMode.SEQUENTIAL,5,new double[]{3,1},WEIGHTED,Fault.NONE);
        assertEquals(Map.of("a",750,"b",250),recordsByWorker(e));
    }
    @Test void workerSequential()throws Exception{two(attack(0),0,LocalMode.SEQUENTIAL,5,new double[]{1,1},EQUAL,Fault.NONE);}
    @Test void workerMultithreaded()throws Exception{two(attack(0),0,LocalMode.MULTITHREADED,5,new double[]{1,1},EQUAL,Fault.NONE);}
    @Test void workerForkJoin()throws Exception{two(attack(0),0,LocalMode.FORK_JOIN,5,new double[]{1,1},EQUAL,Fault.NONE);}
    @Test void customThresholdIsNotInvalidCount()throws Exception{
        var e=two(attack(0).subList(0,4),0,LocalMode.FORK_JOIN,3,new double[]{1,1},EQUAL,Fault.NONE);
        assertEquals(4,e.result().getTotalLogs());assertEquals(0,e.result().getInvalidLogs());assertTrue(e.result().getTotalAlerts()>0);
    }
    @Test void malformedRecordsCountedExactlyOnce()throws Exception{
        var logs=new ArrayList<>(attack(0));logs.add(null);logs.add(new LogEntry("bad-date","192.0.2.1","admin","FAILED"));
        for(LocalMode mode:LocalMode.values()){
            var e=two(logs,2,mode,5,new double[]{1,1},EQUAL,Fault.NONE);
            assertEquals(10,e.result().getTotalLogs());assertEquals(4,e.result().getInvalidLogs());
        }
    }
    private void crossPartitionAttack(int kind)throws Exception{
        var logs=attack(kind);assertEquals(0,new SequentialAnalyzer(5).analyze(logs.subList(0,3)).getTotalAlerts());
        assertEquals(0,new SequentialAnalyzer(5).analyze(logs.subList(3,6)).getTotalAlerts());
        var e=two(logs,0,LocalMode.FORK_JOIN,5,new double[]{1,1},EQUAL,Fault.NONE);
        assertTrue(e.result().getTotalAlerts()>0);assertEquals(Map.of("a",3,"b",3),recordsByWorker(e));
        if(kind==0)assertTrue(e.result().getAlerts().stream().anyMatch(alert->alert.getRule().equals("BRUTE_FORCE_BURST")));
        if(kind==1){assertEquals(Map.of("admin",6),e.result().getSuspiciousUsernames());assertTrue(e.result().getSuspiciousIps().isEmpty());}
        if(kind==2){assertEquals(Map.of("192.0.2.1",6),e.result().getSuspiciousIps());assertTrue(e.result().getSuspiciousUsernames().isEmpty());}
    }
    @Test void crossPartitionBruteForce()throws Exception{crossPartitionAttack(0);}
    @Test void crossPartitionDistributedAttack()throws Exception{crossPartitionAttack(1);}
    @Test void crossPartitionPasswordSpraying()throws Exception{crossPartitionAttack(2);}
    @Test void fiveModeBenchmarkAndExports()throws Exception{
        try(var a=server("a");var b=server("b")){
            a.start();b.start();var workers=List.of(endpoint(a,2),endpoint(b,2));var logs=attack(0);
            var rows=new DistributedBenchmark(adapter).run(logs,workers,new double[]{1,1},EQUAL,settings(LocalMode.FORK_JOIN,5,Fault.NONE),2,1,2);
            assertEquals(10,rows.size());DistributedBenchmark.export(temp,rows,logs.size());
            assertEquals(6,Files.readAllLines(temp.resolve("summary.csv")).size());
            assertEquals(11,Files.readAllLines(temp.resolve("raw.csv")).size());
            assertEquals(5,Files.readAllLines(temp.resolve("attempts.csv")).size());
        }
    }
    private void recover(Fault fault)throws Exception{
        try(var peer=new FaultWorker("127.0.0.1",0,fault);var b=server("b")){
            b.start();var workers=List.of(new Worker("a","127.0.0.1",peer.port(),1),endpoint(b,1));
            var settings=settings(LocalMode.SEQUENTIAL,5,fault);
            var e=run(attack(0),0,workers,new double[]{1,1},EQUAL,settings);
            ExecutionAudit.requireFault(fault,e.events());assertEquals(Map.of("b",6),recordsByWorker(e));
            assertTrue(e.attempts().stream().anyMatch(a->!a.accepted()));
        }
    }
    @Test void disconnectThenReassign()throws Exception{recover(Fault.DISCONNECT);}
    @Test void timeoutThenReassign()throws Exception{recover(Fault.TIMEOUT);}
    @Test void malformedResponseThenReassign()throws Exception{recover(Fault.MALFORMED);}
    @Test void productionLedgerRejectsReplayOfRealResponse()throws Exception{
        var e=two(attack(0),0,LocalMode.SEQUENTIAL,5,new double[]{1,1},EQUAL,Fault.DUPLICATE);
        ExecutionAudit.requireFault(Fault.DUPLICATE,e.events());
        assertEquals(1L,e.events().stream().filter(v->v.type()==EventType.DUPLICATE_REJECTED).count());
        assertEquals(6,e.result().getTotalLogs());
    }
    @Test void allUnavailableFailsWithoutPartialReport()throws Exception{
        try(var a=server("a");var b=server("b")){
            a.start();b.start();var workers=List.of(endpoint(a,1),endpoint(b,1));a.close();b.close();
            var logs=attack(0);var tasks=plan(logs,workers,new double[]{1,1},EQUAL);
            var e=assertThrows(Exhausted.class,()->adapter.analyze(logs,0,workers,tasks,settings(LocalMode.SEQUENTIAL,5,Fault.ALL_UNAVAILABLE)));
            assertEquals(3,e.attempts().size());assertTrue(e.events().stream().noneMatch(v->v.type()==EventType.ACCEPTED));
            assertTrue(e.events().stream().anyMatch(v->v.type()==EventType.RETRY));
        }
    }
    @Test void largeWeightedAllocationSplitsProtocolTasks()throws Exception{
        var e=two(success(9000),0,LocalMode.SEQUENTIAL,5,new double[]{3,1},WEIGHTED,Fault.NONE);
        assertEquals(Map.of("a",6750,"b",2250),recordsByWorker(e));assertEquals(3,e.attempts().size());
        assertTrue(e.attempts().stream().allMatch(a->a.records()<=4096));
    }
    @Test void calibrationSupportsTenThousandRecords()throws Exception{
        try(var a=server("a")){
            a.start();Path csv=temp.resolve("input.csv"),workers=temp.resolve("workers.tsv"),weights=temp.resolve("weights.tsv");
            Files.writeString(csv,"timestamp,ip,username,status\n"+"2026-12-07 10:00:00,192.0.2.1,user,SUCCESS\n".repeat(10000));
            Files.writeString(workers,"a\t127.0.0.1\t"+a.port()+"\t1\n");
            new Phase6Cli().execute(new String[]{"distributed-calibrate",DistributedAdapter.class.getName(),csv.toString(),workers.toString(),"SEQUENTIAL","128",weights.toString(),"0","1"});
            assertTrue(Double.parseDouble(Files.readString(weights).trim().split("\t")[1])>0);
            assertEquals(2,Files.readAllLines(Path.of(weights+".raw.csv")).size());
            awaitSuccessfulTasks(a,3);
        }
    }
}
