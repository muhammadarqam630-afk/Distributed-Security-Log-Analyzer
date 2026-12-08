package com.dsla.mpi;
import com.dsla.distributed.model.*;
import com.dsla.distributed.protocol.*;
import java.io.*;

/** MPI transports the same bounded binary task/response format used by Phase 6. */
public final class MpiFrames {
    private MpiFrames() {}
    public static final int MAX_FRAME=ProtocolConstants.MAX_PAYLOAD_BYTES+ProtocolConstants.HEADER_BYTES;
    public static void checkLength(int n) {
        if(n<ProtocolConstants.HEADER_BYTES || n>MAX_FRAME) throw new IllegalArgumentException("Invalid MPI frame length: "+n);
    }
    public static byte[] task(DistributedTask t) throws IOException {
        var out=new ByteArrayOutputStream(); MessageCodec.writeTask(out,t); return out.toByteArray();
    }
    public static byte[] response(TaskResponse r) throws IOException {
        var out=new ByteArrayOutputStream(); MessageCodec.writeResponse(out,r); return out.toByteArray();
    }
    public static DistributedTask readTask(byte[] bytes) throws IOException {
        checkLength(bytes.length); var in=new ByteArrayInputStream(bytes); var t=MessageCodec.readTask(in);
        if(in.available()!=0) throw new IOException("Trailing task bytes"); return t;
    }
    public static TaskResponse readResponse(byte[] bytes) throws IOException {
        checkLength(bytes.length); var in=new ByteArrayInputStream(bytes); var r=MessageCodec.readResponse(in);
        if(in.available()!=0) throw new IOException("Trailing response bytes"); return r;
    }
}
