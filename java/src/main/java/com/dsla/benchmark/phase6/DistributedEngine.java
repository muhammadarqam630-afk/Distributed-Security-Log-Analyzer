package com.dsla.benchmark.phase6;
import com.dsla.model.*; import java.util.*;
/** Proposed integration seam, NOT an implemented wire protocol. */
public interface DistributedEngine {
    enum LocalMode { SEQUENTIAL, MULTITHREADED, FORK_JOIN }
    enum Fault { NONE, DISCONNECT, TIMEOUT, MALFORMED, DUPLICATE, ALL_UNAVAILABLE }
    enum EventType { ASSIGNED, DISCONNECT, TIMEOUT, MALFORMED, RETRY, REASSIGNED, ACCEPTED, DUPLICATE_REJECTED }
    record Worker(String id,String host,int port,int threads){public Worker{if(!id.matches("[A-Za-z0-9_-]+")||host.isBlank()||port<1||port>65535||threads<1)throw new IllegalArgumentException("Invalid worker");}}
    record Settings(LocalMode mode,int threshold,int failureThreshold,int connectTimeoutMs,int readTimeoutMs,int maxAttempts,Fault fault){public Settings{Objects.requireNonNull(mode);Objects.requireNonNull(fault);if(threshold<1||failureThreshold<1||connectTimeoutMs<1||readTimeoutMs<1||maxAttempts<1)throw new IllegalArgumentException("Invalid settings");}}
    record Task(String id,Worker worker,WorkloadAllocator.Range range){}
    record Event(String taskId,String workerId,int attempt,EventType type){}
    /** Per-attempt metrics, including failed attempts. Application frame bytes include the DSLA frame header but exclude TCP/IP headers. -1 means unavailable (not allowed in final healthy benchmark). */
    record Attempt(String taskId,String workerId,int attempt,int records,long requestBytes,long responseBytes,double rpcMs,double workerComputeMs,boolean accepted){}
    record Execution(AnalysisResult result,List<Event> events,List<Attempt> attempts){public Execution{Objects.requireNonNull(result);events=List.copyOf(events);attempts=List.copyOf(attempts);}}
    /** Explicit bounded exhaustion; never return a partial AnalysisResult. */
    class Exhausted extends Exception {
        private final List<Event> events;
        private final List<Attempt> attempts;
        public Exhausted(String message,List<Event> events){this(message,events,List.of());}
        public Exhausted(String message,List<Event> events,List<Attempt> attempts){super(message);this.events=List.copyOf(events);this.attempts=List.copyOf(attempts);}
        public List<Attempt> attempts(){return attempts;}
        public List<Event> events(){return events;}
    }
    /** Tasks are contiguous input ranges. Use real protocol, stable task IDs on retry, global detection and exact-once acceptance. Invalid count is external and distinct from threshold. */
    Execution analyze(List<LogEntry> logs,int readerInvalidRecords,List<Worker> available,List<Task> tasks,Settings settings)throws Exception;
}
