package com.dsla.benchmark.phase6;
import java.io.*; import java.net.*; import java.nio.file.*; import java.util.*;
/** Separate, bounded TCP echo microbenchmark. Not the production protocol. */
public final class NetworkProbe {
    static final int MAGIC=0x44534c36, MAX=4*1024*1024;
    public record Sample(int bytes,int run,double rttMs,double roundTripPayloadMbps){}
    public static void handle(Socket socket) throws IOException {
        try(socket){socket.setSoTimeout(10000);socket.setTcpNoDelay(true);
            var in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            var out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            while(true){int magic;try{magic=in.readInt();}catch(EOFException e){return;}
                if(magic!=MAGIC) throw new IOException("Bad probe magic"); int n=in.readInt();
                if(n<1||n>MAX) throw new IOException("Invalid frame size");
                byte[] b=new byte[n];in.readFully(b);out.writeInt(n);out.write(b);out.flush();
            }
        }
    }
    public static List<Sample> measure(String host,int port,int bytes,int warmups,int runs) throws IOException {
        if(bytes<1||bytes>MAX||warmups<0||runs<1)throw new IllegalArgumentException("Invalid probe settings");
        List<Sample> rows=new ArrayList<>();byte[] sent=new byte[bytes], received=new byte[bytes];new Random(42).nextBytes(sent);
        try(Socket socket=new Socket()) {socket.connect(new InetSocketAddress(host,port),3000);socket.setSoTimeout(10000);socket.setTcpNoDelay(true);
            var in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));var out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
            for(int i=-warmups;i<runs;i++){long start=System.nanoTime();out.writeInt(MAGIC);out.writeInt(bytes);out.write(sent);out.flush();
                if(in.readInt()!=bytes)throw new IOException("Echo size mismatch");in.readFully(received);double ms=Math.max(1,System.nanoTime()-start)/1e6;
                if(!Arrays.equals(sent,received))throw new IOException("Echo mismatch");if(i>=0)rows.add(new Sample(bytes,i+1,ms,bytes*16.0/(ms*1000)));
            }
        }return List.copyOf(rows);
    }
    public static void main(String[] a)throws Exception{
        if(a.length==3&&a[0].equals("server")){try(ServerSocket server=new ServerSocket()){server.bind(new InetSocketAddress(a[1],Integer.parseInt(a[2])));System.out.println("Probe listening: "+server.getLocalSocketAddress());while(true){try{handle(server.accept());}catch(IOException e){System.err.println(e.getMessage());}}}}
        else if(a.length==6&&a[0].equals("client")){Path path=Path.of(a[3]);Files.createDirectories(path.toAbsolutePath().getParent());StringBuilder csv=new StringBuilder("bytes,run,rtt_ms,roundtrip_payload_mbps\n");for(int n:new int[]{32,1024,65536,1048576})for(Sample row:measure(a[1],Integer.parseInt(a[2]),n,Integer.parseInt(a[4]),Integer.parseInt(a[5])))csv.append(String.format(Locale.ROOT,"%d,%d,%.9f,%.9f%n",row.bytes(),row.run(),row.rttMs(),row.roundTripPayloadMbps()));Files.writeString(path,csv);System.out.println("Saved actual probe samples: "+path);}
        else throw new IllegalArgumentException("server <bind> <port> OR client <host> <port> <csv> <warmups> <runs>");
    }
}
