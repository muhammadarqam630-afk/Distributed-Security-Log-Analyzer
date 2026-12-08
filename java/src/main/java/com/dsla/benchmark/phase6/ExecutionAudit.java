package com.dsla.benchmark.phase6;
import java.util.*; import static com.dsla.benchmark.phase6.DistributedEngine.*;
public final class ExecutionAudit {
    public static void verify(List<Task> tasks,List<Worker> workers,Settings settings,Execution execution){
        Map<String,Task> expected=new HashMap<>();int end=0;for(Task task:tasks){if(task.range().from()!=end||task.range().size()<=0||expected.put(task.id(),task)!=null)throw new IllegalStateException("Invalid task coverage");end=task.range().to();}
        Set<String> workerIds=new HashSet<>();for(Worker w:workers)workerIds.add(w.id());
        Set<String> accepted=new HashSet<>(),attemptKeys=new HashSet<>(),acceptedAttempts=new HashSet<>();
        for(Attempt a:execution.attempts()){
            Task task=expected.get(a.taskId());String key=a.taskId()+":"+a.attempt()+":"+a.workerId();
            if(task==null||!workerIds.contains(a.workerId())||a.records()!=task.range().size()||a.attempt()<1||a.attempt()>settings.maxAttempts()||!attemptKeys.add(key))throw new IllegalStateException("Invalid attempt");
            if(a.requestBytes() < -1||a.responseBytes() < -1||!Double.isFinite(a.rpcMs())||a.rpcMs()<=0||!Double.isFinite(a.workerComputeMs())||a.workerComputeMs() < -1||a.workerComputeMs()>a.rpcMs())throw new IllegalStateException("Missing or invalid telemetry");
            if(a.attempt()==1&&!a.workerId().equals(task.worker().id()))throw new IllegalStateException("Incorrect initial worker placement");
            if(a.accepted()){if(a.workerComputeMs()<0||a.requestBytes()<0||a.responseBytes()<0||!accepted.add(a.taskId()))throw new IllegalStateException("Duplicate or missing accepted telemetry");acceptedAttempts.add(key);}
        }
        Set<String> eventAccepted=new HashSet<>();for(Event e:execution.events()){
            if(!expected.containsKey(e.taskId())||!workerIds.contains(e.workerId())||e.attempt()<1||e.attempt()>settings.maxAttempts())throw new IllegalStateException("Invalid event");
            if(e.type()==EventType.ACCEPTED&&!eventAccepted.add(e.taskId()+":"+e.attempt()+":"+e.workerId()))throw new IllegalStateException("Duplicate acceptance event");
        }
        if(!accepted.equals(expected.keySet())||!eventAccepted.equals(acceptedAttempts))throw new IllegalStateException("Incomplete or inconsistent acceptance");
    }
    public static void requireFault(Fault fault,List<Event> events){
        Set<EventType> types=new HashSet<>();for(Event e:events)types.add(e.type());
        EventType needed=switch(fault){case DISCONNECT->EventType.DISCONNECT;case TIMEOUT->EventType.TIMEOUT;case MALFORMED->EventType.MALFORMED;case DUPLICATE->EventType.DUPLICATE_REJECTED;default->throw new IllegalArgumentException("Not a recovery fault");};
        if(!types.contains(needed))throw new IllegalStateException("Fault not observed");
        if(fault!=Fault.DUPLICATE){boolean recovered=events.stream().filter(e->e.type()==needed).anyMatch(f->events.stream().anyMatch(e->e.taskId().equals(f.taskId())&&e.attempt()>f.attempt()&&e.type()==EventType.ACCEPTED&& !e.workerId().equals(f.workerId()))&&events.stream().anyMatch(e->e.taskId().equals(f.taskId())&&e.type()==EventType.REASSIGNED)&&events.stream().anyMatch(e->e.taskId().equals(f.taskId())&&e.type()==EventType.RETRY));if(!recovered)throw new IllegalStateException("Retry/reassignment not demonstrated");}
    }
}
