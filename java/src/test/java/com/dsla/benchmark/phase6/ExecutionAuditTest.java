package com.dsla.benchmark.phase6;
import com.dsla.model.AnalysisResult;import org.junit.jupiter.api.Test;import java.util.*;import static org.junit.jupiter.api.Assertions.*;import static com.dsla.benchmark.phase6.DistributedEngine.*;
class ExecutionAuditTest {
 Worker a=new Worker("a","127.0.0.1",9001,1),b=new Worker("b","127.0.0.1",9002,1);Task task=new Task("T0",a,new WorkloadAllocator.Range(0,10));Settings settings=new Settings(LocalMode.SEQUENTIAL,128,5,100,100,3,Fault.NONE);
 Attempt attempt(int n,Worker w,boolean ok){return new Attempt("T0",w.id(),n,10,100,20,10,5,ok);}
 Event event(int n,Worker w,EventType type){return new Event("T0",w.id(),n,type);}
 Execution execution(List<Event> events,List<Attempt> attempts){return new Execution(new AnalysisResult(),events,attempts);}
 @Test void acceptsOnce(){ExecutionAudit.verify(List.of(task),List.of(a,b),settings,execution(List.of(event(1,a,EventType.ACCEPTED)),List.of(attempt(1,a,true))));}
 @Test void rejectsDoubleAcceptance(){assertThrows(IllegalStateException.class,()->ExecutionAudit.verify(List.of(task),List.of(a,b),settings,execution(List.of(event(1,a,EventType.ACCEPTED),event(2,b,EventType.ACCEPTED)),List.of(attempt(1,a,true),attempt(2,b,true)))));}
 @Test void rejectsMissingTask(){assertThrows(IllegalStateException.class,()->ExecutionAudit.verify(List.of(task),List.of(a,b),settings,execution(List.of(),List.of())));}
 @Test void validatesReassignment(){ExecutionAudit.requireFault(Fault.DISCONNECT,List.of(event(1,a,EventType.DISCONNECT),event(2,b,EventType.RETRY),event(2,b,EventType.REASSIGNED),event(2,b,EventType.ACCEPTED)));}
 @Test void rejectsMissingReassignment(){assertThrows(IllegalStateException.class,()->ExecutionAudit.requireFault(Fault.TIMEOUT,List.of(event(1,a,EventType.TIMEOUT))));}
 @Test void rejectsMissingDuplicateEvidence(){assertThrows(IllegalStateException.class,()->ExecutionAudit.requireFault(Fault.DUPLICATE,List.of(event(1,a,EventType.ACCEPTED))));}
}
