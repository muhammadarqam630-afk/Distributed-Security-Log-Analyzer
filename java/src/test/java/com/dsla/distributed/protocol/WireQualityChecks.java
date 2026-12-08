package com.dsla.distributed.protocol;

import com.dsla.distributed.model.*;
import com.dsla.distributed.scheduler.TaskPartitioner;
import com.dsla.distributed.worker.WorkerAnalyzer;
import com.dsla.model.LogEntry;
import java.io.*;
import java.util.*;

public final class WireQualityChecks {
    private static List<LogEntry> rows() { return Arrays.asList(
        new LogEntry("2026-01-01 00:00:00","192.0.2.1","élève","FAILED"),
        new LogEntry("2026-01-01 00:00:01","192.0.2.2","雪","SUCCESS"),
        new LogEntry("bad","x","y","FAILED"),null); }
    private static byte[] encode(DistributedTask t) throws IOException { var b=new ByteArrayOutputStream(); MessageCodec.writeTask(b,t);return b.toByteArray(); }
    private static void check(boolean b) { if(!b)throw new AssertionError("Wire quality check failed"); }
    private static DistributedTask task(ProcessingMode mode) { return TaskPartitioner.partition(rows(),4,mode,mode==ProcessingMode.SEQUENTIAL?1:2,2,5).get(0); }
    public static void roundTrips() throws Exception {
        for(var mode:ProcessingMode.values()) {
            var t=task(mode); var decoded=MessageCodec.readTask(new ByteArrayInputStream(encode(t)));check(t.equals(decoded));
            var stats=new WorkerAnalyzer(2).analyze(decoded);check(stats.totalLogs()==4&&stats.failedLogins()==1&&stats.successfulLogins()==1&&stats.invalidLogs()==2);
            var response=TaskResponse.success(decoded,"worker",stats,42);var b=new ByteArrayOutputStream();MessageCodec.writeResponse(b,response);
            check(response.equals(MessageCodec.readResponse(new ByteArrayInputStream(b.toByteArray()))));
        }
    }
    private static void reject(byte[] b) throws Exception {try {MessageCodec.readTask(new ByteArrayInputStream(b));throw new AssertionError("Accepted corrupt frame");}catch(IOException expected){}}
    public static void corruptHeaders() throws Exception {
        byte[] good=encode(task(ProcessingMode.SEQUENTIAL));
        for(int i=0;i<good.length;i++) reject(Arrays.copyOf(good,i));
        for(int pos:new int[]{0,5,6}) {byte[] b=good.clone();b[pos]^=0x7f;reject(b);}
        for(int len:new int[]{0,-1,ProtocolConstants.MAX_PAYLOAD_BYTES+1}) {byte[] b=good.clone();java.nio.ByteBuffer.wrap(b).putInt(7,len);reject(b);}
    }
    public static void responseTruncation() throws Exception {
        var t=task(ProcessingMode.SEQUENTIAL);var r=TaskResponse.success(t,"worker",new WorkerAnalyzer().analyze(t),0);var b=new ByteArrayOutputStream();MessageCodec.writeResponse(b,r);byte[] frame=b.toByteArray();
        for(int i=0;i<frame.length;i++) { try {MessageCodec.readResponse(new ByteArrayInputStream(Arrays.copyOf(frame,i)));throw new AssertionError("Accepted truncated response");}catch(IOException expected){} }
    }
    public static void main(String[] args) throws Exception {roundTrips();corruptHeaders();responseTruncation();System.out.println("WIRE_QUALITY_PASS");}
}
