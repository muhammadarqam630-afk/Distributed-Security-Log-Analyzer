package com.dsla.benchmark.phase6;

import com.dsla.distributed.protocol.MessageCodec;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import static com.dsla.benchmark.phase6.DistributedEngine.Fault;

/** Controlled test peer for an authorized lab; reads the real task before inducing a fault. */
public final class FaultWorker implements AutoCloseable {
    private final ServerSocket server;
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private volatile Socket active;
    private final Fault fault;
    public FaultWorker(String host,int port,Fault fault)throws IOException{
        if(fault!=Fault.DISCONNECT&&fault!=Fault.TIMEOUT&&fault!=Fault.MALFORMED)throw new IllegalArgumentException("Unsupported peer fault");
        this.fault=fault;server=new ServerSocket();server.bind(new InetSocketAddress(host,port));
        executor.submit(this::loop);
    }
    public int port(){return server.getLocalPort();}
    private void loop(){
        while(!server.isClosed()){
            try(Socket socket=server.accept()){
                active=socket;if(server.isClosed())return;socket.setSoTimeout(30000);
                var task=MessageCodec.readTask(socket.getInputStream());
                System.out.println("CONTROLLED "+fault+" task="+task.taskId());
                switch(fault){
                    case DISCONNECT -> socket.setSoLinger(true,0);
                    case TIMEOUT -> {while(socket.getInputStream().read()!=-1){ /* wait for client close */ }}
                    case MALFORMED -> {var out=new DataOutputStream(socket.getOutputStream());out.writeInt(0);out.writeShort(1);out.writeByte(2);out.writeInt(1);out.writeByte(0);out.flush();}
                    default -> throw new IllegalStateException();
                }
            }catch(IOException e){if(!server.isClosed())System.out.println("Fault peer: "+e.getClass().getSimpleName());}
            finally{active=null;}
        }
    }
    @Override public void close()throws IOException{
        server.close();Socket socket=active;if(socket!=null)socket.close();executor.shutdownNow();
        try{if(!executor.awaitTermination(5,TimeUnit.SECONDS))throw new IOException("Fault peer cleanup failed");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException(e);}
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=3)throw new IllegalArgumentException("FaultWorker <bind IPv4> <port> <DISCONNECT|TIMEOUT|MALFORMED>");
        try(var peer=new FaultWorker(args[0],Integer.parseInt(args[1]),Fault.valueOf(args[2]))){
            System.out.println("FAULT WORKER READY: "+peer.port()+" "+peer.fault);new CountDownLatch(1).await();
        }
    }
}
