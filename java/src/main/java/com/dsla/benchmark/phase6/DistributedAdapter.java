package com.dsla.benchmark.phase6;

import com.dsla.distributed.analysis.DistributedResultAggregator;
import com.dsla.distributed.coordinator.*;
import com.dsla.distributed.model.*;
import com.dsla.distributed.protocol.ProtocolException;
import com.dsla.distributed.scheduler.*;
import com.dsla.model.LogEntry;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Uses the production DSLA scheduler, TCP codec, worker server and global aggregator. */
public final class DistributedAdapter implements DistributedEngine {
    private record Key(UUID task,String worker) {}
    private record Measurement(long sent,long received,double compute,boolean disconnected) {}

    @Override
    public Execution analyze(List<LogEntry> logs,int readerInvalidRecords,List<Worker> available,
                             List<Task> tasks,Settings settings) throws Exception {
        if(readerInvalidRecords<0) throw new IllegalArgumentException("Negative reader-invalid count");
        long start=System.nanoTime();
        var registry=new WorkerRegistry(available.stream().map(w->new WorkerEndpoint(w.id(),w.host(),w.port())).toList());
        List<DistributedTask> wire=new ArrayList<>(); Map<UUID,Task> original=new HashMap<>();
        Map<UUID,String> preferred=new HashMap<>(); Set<String> ids=new HashSet<>();
        int cursor=0;
        for(Task task:tasks){
            if(!ids.add(task.id())||!available.contains(task.worker())||task.range().from()!=cursor||task.range().size()<=0||task.range().to()>logs.size())throw new IllegalArgumentException("Invalid task plan");
            var records=logs.subList(cursor,task.range().to()).stream().map(NetworkLogRecord::fromLogEntry).toList();
            var remote=new DistributedTask(UUID.randomUUID(),cursor,ProcessingMode.valueOf(settings.mode().name()),
                settings.mode()==LocalMode.SEQUENTIAL?1:task.worker().threads(),settings.threshold(),settings.failureThreshold(),records);
            wire.add(remote);original.put(remote.taskId(),task);preferred.put(remote.taskId(),task.worker().id());cursor=task.range().to();
        }
        TaskPartitioner.verifyCoverage(wire,logs.size());
        if(settings.fault()!=Fault.NONE && wire.isEmpty()) throw new IllegalArgumentException("Fault validation requires input");
        // Each task's transport calls are serial; distinct tasks may run concurrently.
        Map<Key,List<Measurement>> measured=new ConcurrentHashMap<>();
        DistributedScheduler.TaskTransport transport=(endpoint,task)->{
            CountingSocket socket=new CountingSocket(); TaskResponse response=null; boolean disconnect=false;
            try {
                int deadline=Math.max(30000,Math.max(settings.connectTimeoutMs(),settings.readTimeoutMs()));
                response=new WorkerClient(settings.connectTimeoutMs(),settings.readTimeoutMs(),deadline,()->socket).exchange(endpoint,task);
                return response;
            } catch(IOException e) {
                disconnect=isDisconnect(e);throw e;
            } finally {
                try{socket.close();}catch(IOException ignored){}
                measured.computeIfAbsent(new Key(task.taskId(),endpoint.workerId()),k->Collections.synchronizedList(new ArrayList<>()))
                    .add(new Measurement(socket.writeUncertain?-1:socket.sent,socket.received,response==null?-1:response.processingMilliseconds(),disconnect));
            }
        };
        Set<UUID> replay=settings.fault()==Fault.DUPLICATE?Set.of(wire.get(0).taskId()):Set.of();
        var scheduler=new DistributedScheduler(registry,transport,available.size(),new RetryPolicy(settings.maxAttempts(),50),preferred,replay);
        ScheduleResult schedule;
        try{schedule=scheduler.schedule(wire,logs.size());}
        catch(TaskExecutionException e){
            List<Event> events=new ArrayList<>();List<Attempt> failedAttempts=new ArrayList<>();convert(e.attempts(),original,measured,events,failedAttempts);
            Exhausted failure=new Exhausted(e.getMessage(),events,failedAttempts);failure.initCause(e);throw failure;
        }
        var aggregate=new DistributedResultAggregator().aggregate(wire,schedule.responses(),logs.size(),readerInvalidRecords,settings.failureThreshold());
        List<Event> events=new ArrayList<>();List<Attempt> attempts=new ArrayList<>();
        convert(schedule.attempts(),original,measured,events,attempts);
        if(!replay.isEmpty()){
            if(schedule.duplicateResponses()!=1)throw new IllegalStateException("Production ledger did not reject replay");
            String taskId=original.get(wire.get(0).taskId()).id();
            Attempt accepted=attempts.stream().filter(a->a.taskId().equals(taskId)&&a.accepted()).findFirst().orElseThrow();
            events.add(new Event(taskId,accepted.workerId(),accepted.attempt(),EventType.DUPLICATE_REJECTED));
        }
        var result=aggregate.securityResult();result.setExecutionMode("Distributed ("+settings.mode()+")");result.setExecutionTimeNanos(System.nanoTime()-start);
        var execution=new Execution(result,events,attempts);ExecutionAudit.verify(tasks,available,settings,execution);return execution;
    }

    private static void convert(List<TaskAttempt> source,Map<UUID,Task> original,Map<Key,List<Measurement>> measured,List<Event> events,List<Attempt> attempts){
        Map<Key,Integer> offset=new HashMap<>();Map<UUID,String> prior=new HashMap<>();
        for(TaskAttempt a:source){
            Task task=Objects.requireNonNull(original.get(a.taskId()));String id=task.id(),worker=a.workerId();int n=a.attemptNumber();
            Key key=new Key(a.taskId(),worker);int position=offset.merge(key,1,Integer::sum)-1;
            Measurement m=Objects.requireNonNull(measured.get(key),"Missing socket telemetry").get(position);
            String previous=prior.put(a.taskId(),worker);
            if(n>1){events.add(new Event(id,worker,n,EventType.RETRY));if(previous!=null&&!previous.equals(worker))events.add(new Event(id,worker,n,EventType.REASSIGNED));}
            events.add(new Event(id,worker,n,EventType.ASSIGNED));
            boolean accepted=a.outcome()==TaskAttempt.Outcome.SUCCESS;
            EventType type=switch(a.outcome()){
                case SUCCESS->EventType.ACCEPTED;
                case TIMEOUT->EventType.TIMEOUT;
                case PROTOCOL_ERROR->m.disconnected()?EventType.DISCONNECT:EventType.MALFORMED;
                case IO_ERROR,TLS_REJECTED->EventType.DISCONNECT;
                case REMOTE_FAILURE->null;
            };
            if(type!=null)events.add(new Event(id,worker,n,type));
            attempts.add(new Attempt(id,worker,n,task.range().size(),m.sent(),m.received(),a.elapsedMilliseconds(),m.compute(),accepted));
        }
    }
    private static boolean isDisconnect(Throwable e){
        for(Throwable cause=e;cause!=null;cause=cause.getCause())if(cause instanceof EOFException||cause instanceof SocketException && !(cause instanceof SocketTimeoutException))return true;
        return false;
    }
    /** Count application frame bytes, excluding TCP/IP headers; failed partial writes are unknown. */
    private static final class CountingSocket extends Socket {
        long sent,received;boolean writeUncertain;
        @Override public OutputStream getOutputStream() throws IOException {
            OutputStream raw=super.getOutputStream();return new OutputStream(){
                @Override public void write(int b)throws IOException{try{raw.write(b);sent++;}catch(IOException e){writeUncertain=true;throw e;}}
                @Override public void write(byte[] b,int off,int len)throws IOException{try{raw.write(b,off,len);sent+=len;}catch(IOException e){writeUncertain=true;throw e;}}
                @Override public void flush()throws IOException{raw.flush();}
            };
        }
        @Override public InputStream getInputStream()throws IOException{
            InputStream raw=super.getInputStream();return new InputStream(){
                @Override public int read()throws IOException{int n=raw.read();if(n>=0)received++;return n;}
                @Override public int read(byte[] b,int off,int len)throws IOException{int n=raw.read(b,off,len);if(n>0)received+=n;return n;}
            };
        }
    }
}
