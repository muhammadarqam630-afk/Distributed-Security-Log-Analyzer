package com.dsla.benchmark.phase6;
import org.junit.jupiter.api.Test;import org.junit.jupiter.api.Timeout;import java.net.*;import java.io.*;import java.util.concurrent.*;import static org.junit.jupiter.api.Assertions.*;
@Timeout(15) class NetworkProbeTest {
 @Test void echo()throws Exception{try(ServerSocket server=new ServerSocket(0,1,InetAddress.getLoopbackAddress())){ExecutorService pool=Executors.newSingleThreadExecutor();try{Future<?> future=pool.submit(()->{NetworkProbe.handle(server.accept());return null;});var rows=NetworkProbe.measure(server.getInetAddress().getHostAddress(),server.getLocalPort(),1024,2,5);assertEquals(5,rows.size());assertTrue(rows.stream().allMatch(r->r.rttMs()>0&&r.roundTripPayloadMbps()>0));future.get(5,TimeUnit.SECONDS);}finally{pool.shutdownNow();}}}
 @Test void rejectsOversize(){assertThrows(IllegalArgumentException.class,()->NetworkProbe.measure("127.0.0.1",1,NetworkProbe.MAX+1,0,1));}
 @Test void rejectsMalformedFrame()throws Exception{try(ServerSocket server=new ServerSocket(0,1,InetAddress.getLoopbackAddress());Socket client=new Socket(server.getInetAddress(),server.getLocalPort());Socket peer=server.accept()){var out=new DataOutputStream(client.getOutputStream());out.writeInt(0);out.flush();assertThrows(IOException.class,()->NetworkProbe.handle(peer));}}
}
