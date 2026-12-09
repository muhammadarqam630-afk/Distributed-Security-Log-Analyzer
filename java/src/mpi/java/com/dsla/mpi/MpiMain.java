package com.dsla.mpi;
import mpi.MPI;
import mpi.Request;
import com.dsla.distributed.model.*;
import com.dsla.model.*;
import com.dsla.reader.LogReader;
import com.dsla.sequential.SequentialAnalyzer;
import com.dsla.report.ReportGenerator;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Direct MPJ Express transport; compiled only by the optional MPJ build. */
public final class MpiMain {
    private static final int ROOT=0, TASK_LENGTH=10,TASK_BYTES=11, RESPONSE_LENGTH=12,RESPONSE_BYTES=13;
    private record Outbound(int[] length, byte[] bytes, Request lengthRequest, Request dataRequest) {
        void await() throws Exception {
            Request.Waitall(new Request[]{lengthRequest, dataRequest});
        }
    }

    private record IncomingLength(int source, int tag, int[] length, Request request) {
        byte[] receive() throws Exception {
            request.Wait();
            MpiFrames.checkLength(length[0]);
            byte[] bytes = new byte[length[0]];
            var status = MPI.COMM_WORLD.Irecv(bytes, 0, bytes.length, MPI.BYTE, source, tag).Wait();
            if (status.Get_count(MPI.BYTE) != bytes.length) {
                throw new IllegalStateException("MPI frame payload does not match the advertised length");
            }
            return bytes;
        }
    }

    private record RemoteTask(int rank, Outbound outgoing, IncomingLength incoming) {}

    private static Outbound send(byte[] data, int rank, int lengthTag, int dataTag) throws Exception {
        MpiFrames.checkLength(data.length);
        int[] length = {data.length};
        var header = MPI.COMM_WORLD.Isend(length, 0, 1, MPI.INT, rank, lengthTag);
        var payload = MPI.COMM_WORLD.Isend(data, 0, data.length, MPI.BYTE, rank, dataTag);
        return new Outbound(length, data, header, payload);
    }

    private static IncomingLength postLength(int rank, int lengthTag, int dataTag) throws Exception {
        int[] length = {0};
        return new IncomingLength(rank, dataTag, length,
                MPI.COMM_WORLD.Irecv(length, 0, 1, MPI.INT, rank, lengthTag));
    }

    public static void main(String[] raw) throws Exception {
        String prefix = "--dsla-startup-delay-ms=";
        if (raw.length > 0 && raw[raw.length - 1].startsWith(prefix)) {
            long delay = Long.parseLong(
                raw[raw.length - 1].substring(prefix.length())
            );

            if (delay < 0 || delay > 60000) {
                throw new IllegalArgumentException("Invalid MPI startup delay");
            }

            raw = Arrays.copyOf(raw, raw.length - 1);

            if (delay > 0) {
                System.out.println(
                    "DSLA MPI startup delay: " + delay + " ms"
                );
                Thread.sleep(delay);
            }
        }

        String[] args=MPI.Init(raw);
        try { run(args); } finally { MPI.Finalize(); }
    }
    private static void run(String[] args) throws Exception {
        int rank=MPI.COMM_WORLD.Rank(),size=MPI.COMM_WORLD.Size();
        MpiOptions options=null; List<LogEntry> logs=null; int invalid=0; double[] weights=null; AnalysisResult expected=null;
        int[] config=new int[5]; Exception preparationError=null;
        if(rank==ROOT) {
            try {
                options=MpiOptions.parse(args);weights=options.capacities(size);
                if(Files.exists(options.output()))throw new IllegalArgumentException("Output directory already exists");
                var reader=new LogReader();logs=reader.readLogs(options.dataset().toString());invalid=reader.getInvalidRecords();
                expected=new SequentialAnalyzer(options.threshold()).analyze(logs,invalid);
                // Validate protocol and allocation before entering the first communication round.
                RankPlan.build(logs,weights,options.chunk(),options.threshold(),options.maxTaskBytes());
                config=new int[]{1,options.warmups(),options.runs(),options.threshold(),logs.size()};
            } catch(Exception e){preparationError=e;}
        }
        MPI.COMM_WORLD.Bcast(config,0,config.length,MPI.INT,ROOT);
        if(config[0]!=1){if(rank==ROOT)throw preparationError;throw new IllegalStateException("Root preparation failed");}
        List<String> rawRows=new ArrayList<>(),rankRows=new ArrayList<>();AnalysisResult last=null;
        String host=System.getenv("COMPUTERNAME");
        if(host==null||host.isBlank()){try{host=java.net.InetAddress.getLocalHost().getHostName();}catch(Exception e){host="unknown";}}
        int hostBytes = 256;
        int identityBytes = Long.BYTES + hostBytes;
        byte[] name = host.getBytes(StandardCharsets.UTF_8);
        byte[] identity = ByteBuffer.allocate(identityBytes)
                .putLong(ProcessHandle.current().pid())
                .put(name, 0, Math.min(name.length, hostBytes - 1)).array();
        byte[] identities = new byte[identityBytes * size];
        MPI.COMM_WORLD.Gather(identity, 0, identityBytes, MPI.BYTE, identities, 0, identityBytes, MPI.BYTE, ROOT);
        List<String> deployment = new ArrayList<>();
        deployment.add("rank,hostname,pid");
        if (rank == ROOT) {
            for (int r = 0; r < size; r++) {
                int offset = r * identityBytes;
                long pid = ByteBuffer.wrap(identities, offset, Long.BYTES).getLong();
                String hostname = new String(identities, offset + Long.BYTES, hostBytes, StandardCharsets.UTF_8)
                        .replace("\u0000", "").replaceAll("[^a-zA-Z0-9._-]", "_");
                deployment.add(r + "," + hostname + "," + pid);
            }
        }
        rawRows.add("run,ranks,records,mpi_ns,baseline_ns,max_rank_compute_ns,non_compute_residual_ns,payload_bytes,security_sha256,results_match");
        rankRows.add("run,rank,records,tasks,compute_ns,payload_bytes,p2p_call_ns");
        List<String> allocationRows = new ArrayList<>();
        allocationRows.add("run,rank,weight_used,records,compute_ns,next_weight");
        List<String> communicationRows = new ArrayList<>();
        communicationRows.add("run,rank,p2p_post_ns,p2p_wait_ns,scatter_and_reduce_ns,max_frame_bytes,max_task_frame_bytes");
        for(int iteration=0;iteration<config[1]+config[2];iteration++) {
            long baseline=0;
            if(rank==ROOT){long t=System.nanoTime();var seq=new SequentialAnalyzer(config[3]).analyze(logs,invalid);baseline=System.nanoTime()-t;MpiSecurity.requireMatch(expected,seq);}
            MPI.COMM_WORLD.Barrier();long start=System.nanoTime();
            List<List<DistributedTask>> plan=null;List<List<TaskResponse>> responses=new ArrayList<>();int[] counts=new int[size];
            if(rank==ROOT){plan=RankPlan.build(logs,weights,options.chunk(),config[3],options.maxTaskBytes());for(int i=0;i<size;i++){counts[i]=plan.get(i).size();responses.add(new ArrayList<>());}}
            int[] dispatch = new int[size * 2];
            if (rank == ROOT) {
                int totalRounds = Arrays.stream(counts).max().orElse(0);
                for (int r = 0; r < size; r++) {
                    dispatch[2 * r] = counts[r];
                    dispatch[2 * r + 1] = totalRounds;
                }
            }
            int[] assignment = new int[2];
            long collectiveStarted = System.nanoTime();
            MPI.COMM_WORLD.Scatter(dispatch, 0, 2, MPI.INT, assignment, 0, 2, MPI.INT, ROOT);
            long collectiveNanos = System.nanoTime() - collectiveStarted;
            int assignedTasks = assignment[0];
            int sharedRounds = assignment[1];
            long compute=0,payload=0,postNanos=0,waitNanos=0;int maxFrame=0, maxTaskFrame=0, records=0, completedTasks=0;var processor=new RankProcessor();
            for(int round=0;round<sharedRounds;round++){
                if(rank==ROOT){
                    var remote = new ArrayList<RemoteTask>();
                    for (int r = 1; r < size; r++) {
                        if (round >= counts[r]) continue;
                        byte[] data = MpiFrames.task(plan.get(r).get(round));
                        long exchangeStarted = System.nanoTime();
                        var incoming = postLength(r, RESPONSE_LENGTH, RESPONSE_BYTES);
                        var outgoing = send(data, r, TASK_LENGTH, TASK_BYTES);
                        remote.add(new RemoteTask(r, outgoing, incoming));
                        postNanos += System.nanoTime() - exchangeStarted;
                        maxTaskFrame = Math.max(maxTaskFrame, data.length);
                        maxFrame = Math.max(maxFrame, data.length);
                    }
                    if(round<assignedTasks){var t=plan.get(0).get(round);var result=processor.process(t,0);responses.get(0).add(result);compute+=result.processingNanos();records+=t.recordCount();completedTasks++;}
                    for (var exchange : remote) {
                        long exchangeStarted = System.nanoTime();
                        exchange.outgoing().await();
                        byte[] data = exchange.incoming().receive();
                        waitNanos += System.nanoTime() - exchangeStarted;
                        maxFrame = Math.max(maxFrame, data.length);
                        responses.get(exchange.rank()).add(MpiFrames.readResponse(data));
                    }
                } else if(round<assignedTasks){
                    long t = System.nanoTime();
                    var incoming = postLength(ROOT, TASK_LENGTH, TASK_BYTES);
                    postNanos += System.nanoTime() - t;
                    t = System.nanoTime();
                    byte[] bytes = incoming.receive();
                    waitNanos += System.nanoTime() - t;
                    var task = MpiFrames.readTask(bytes);
                    var result = processor.process(task, rank);
                    byte[] reply = MpiFrames.response(result);
                    t = System.nanoTime();
                    var outgoing = send(reply, ROOT, RESPONSE_LENGTH, RESPONSE_BYTES);
                    postNanos += System.nanoTime() - t;
                    t = System.nanoTime();
                    outgoing.await();
                    waitNanos += System.nanoTime() - t;
                    maxTaskFrame = Math.max(maxTaskFrame, bytes.length);
                    maxFrame = Math.max(maxFrame, Math.max(bytes.length, reply.length));
                    compute += result.processingNanos();
                    records += task.recordCount();
                    completedTasks++;
                    payload += bytes.length + reply.length + 8L;
                }
            }
            collectiveStarted = System.nanoTime();
            long[] totals = new long[2];
            MPI.COMM_WORLD.Allreduce(new long[]{records, completedTasks}, 0, totals, 0, 2, MPI.LONG, MPI.SUM);
            if (totals[0] != config[4]) {
                throw new IllegalStateException("Allreduce record total mismatch");
            }
            long[] peakCompute = new long[1];
            MPI.COMM_WORLD.Reduce(new long[]{compute}, 0, peakCompute, 0, 1, MPI.LONG, MPI.MAX, ROOT);
            collectiveNanos += System.nanoTime() - collectiveStarted;
            long[] local = {records, completedTasks, compute, payload, postNanos, waitNanos, collectiveNanos, maxFrame, maxTaskFrame};
            long[] all = new long[local.length * size];
            MPI.COMM_WORLD.Gather(local, 0, local.length, MPI.LONG, all, 0, local.length, MPI.LONG, ROOT);
            // Gather finishes root data collection; the validation broadcast synchronizes the outcome.
            int[] valid={1}; Exception validationError=null;
            if(rank==ROOT){
                try {
                    last=MpiSecurity.aggregate(plan,responses,logs.size(),invalid,config[3]);long elapsed=System.nanoTime()-start;
                    if(totals[1]!=Arrays.stream(counts).asLongStream().sum())throw new IllegalStateException("Allreduce task total mismatch");
                    MpiSecurity.requireMatch(expected,last);last.setExecutionMode("MPI");last.setExecutionTimeNanos(elapsed);
                    long max=peakCompute[0],bytes=0;int run=iteration-config[1]+1;
                    long[] recordsByRank = new long[size];
                    long[] computeByRank = new long[size];
                    for(int r=0;r<size;r++){
                        int offset=local.length*r;bytes=Math.addExact(bytes,all[offset+3]);
                        recordsByRank[r] = all[offset];
                        computeByRank[r] = all[offset + 2];
                        long assigned=plan.get(r).stream().mapToLong(DistributedTask::recordCount).sum();
                        if(all[offset]!=assigned||all[offset+1]!=counts[r])throw new IllegalStateException("Rank accounting mismatch");
                        if (run > 0) {
                            rankRows.add(run + "," + r + "," + all[offset] + "," + all[offset+1] + "," + all[offset+2]
                                    + "," + all[offset+3] + "," + (all[offset+4] + all[offset+5]));
                            communicationRows.add(run + "," + r + "," + all[offset+4] + "," + all[offset+5]
                                    + "," + all[offset+6] + "," + all[offset+7] + "," + all[offset+8]);
                        }
                    }
                    double[] nextWeights = options.adaptive()
                            ? RankCapacityFeedback.update(weights, recordsByRank, computeByRank) : weights;
                    if (run > 0) {
                        for (int r = 0; r < size; r++) {
                            allocationRows.add(run + "," + r + "," + weights[r] + "," + recordsByRank[r]
                                    + "," + computeByRank[r] + "," + nextWeights[r]);
                        }
                    }
                    weights = nextWeights;
                    if(run>0)rawRows.add(run+","+size+","+last.getTotalLogs()+","+elapsed+","+baseline+","+max+","+Math.max(0,elapsed-max)+","+bytes+","+MpiSecurity.digest(last)+",true");
                    System.out.println("DSLA_MPI_ITERATION_PASS iteration="+iteration+" ranks="+size+" records="+last.getTotalLogs());
                } catch(Exception e){valid[0]=0;validationError=e;}
            }
            MPI.COMM_WORLD.Bcast(valid,0,1,MPI.INT,ROOT);
            if(valid[0]!=1){if(rank==ROOT)throw validationError;throw new IllegalStateException("Root validation failed");}
        }
        // Only root publishes evidence; write marker last. A partial folder is never a successful run.
        if(rank==ROOT){
            Files.createDirectories(options.output());Files.write(options.output().resolve("raw.csv"),rawRows);
            Files.write(options.output().resolve("ranks.csv"),rankRows);Files.write(options.output().resolve("deployment.csv"),deployment);new ReportGenerator().saveReport(last,options.output().resolve("security.txt"));
            Files.write(options.output().resolve("allocation.csv"), allocationRows);
            Files.write(options.output().resolve("communication.csv"), communicationRows);
            Files.writeString(options.output().resolve("validation.txt"),"PASS: full ResultValidator equivalence; ranks="+size+"; measured="+config[2]+"\n");
            System.out.println("DSLA_MPI_PASS ranks="+size+" runs="+config[2]);
        }
    }
}
