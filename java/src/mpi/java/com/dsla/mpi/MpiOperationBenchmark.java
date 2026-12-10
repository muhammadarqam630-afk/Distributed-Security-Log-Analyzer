package com.dsla.mpi;

import mpi.MPI;

import java.util.Arrays;
import java.util.Locale;

/** MPJ microbenchmark with rank-level timing and payload checks. */
public final class MpiOperationBenchmark {
    private static volatile long computeResult;
    private MpiOperationBenchmark() {}

    public static void main(String[] args) throws Exception {
        String[] app = MPI.Init(args);
        try {
            if (app.length != 3) throw new IllegalArgumentException("Expected: elements warmups runs");
            int count = Integer.parseInt(app[0]);
            int warmups = Integer.parseInt(app[1]);
            int runs = Integer.parseInt(app[2]);
            int rank = MPI.COMM_WORLD.Rank();
            int ranks = MPI.COMM_WORLD.Size();
            if (count < 1 || warmups < 0 || warmups > 100 || runs < 1 || runs > 100
                    || (long) count * ranks > 4_000_000) {
                throw new IllegalArgumentException("Invalid operation benchmark size or repetitions");
            }
            int[] local = new int[count];
            int[] output = new int[count];
            int[] root = new int[count * ranks];
            long[] rankElapsed = new long[ranks];
            if (rank == 0) System.out.println("operation,ranks,rank,elements,run,elapsed_ns");

            for (String operation : new String[]{"broadcast", "scatter", "gather", "reduce", "allreduce",
                    "blocking_pair", "nonblocking_pair", "blocking_compute_pair", "nonblocking_compute_pair"}) {
                if (operation.endsWith("_pair") && ranks != 2) continue;
                for (int run = -warmups; run < runs; run++) {
                    Arrays.fill(local, rank + 1);
                    Arrays.fill(output, 0);
                    for (int worker = 0; worker < ranks; worker++) {
                        Arrays.fill(root, worker * count, (worker + 1) * count, worker + 1);
                    }
                    if (operation.equals("gather")) Arrays.fill(root, 0);
                    MPI.COMM_WORLD.Barrier();
                    long start = System.nanoTime();
                    switch (operation) {
                        case "broadcast" -> MPI.COMM_WORLD.Bcast(local, 0, count, MPI.INT, 0);
                        case "scatter" -> MPI.COMM_WORLD.Scatter(root, 0, count, MPI.INT, output, 0, count, MPI.INT, 0);
                        case "gather" -> MPI.COMM_WORLD.Gather(local, 0, count, MPI.INT, root, 0, count, MPI.INT, 0);
                        case "reduce" -> MPI.COMM_WORLD.Reduce(local, 0, output, 0, count, MPI.INT, MPI.SUM, 0);
                        case "allreduce" -> MPI.COMM_WORLD.Allreduce(local, 0, output, 0, count, MPI.INT, MPI.SUM);
                        case "blocking_pair", "blocking_compute_pair" -> {
                            if (rank == 0) {
                                MPI.COMM_WORLD.Send(local, 0, count, MPI.INT, 1, 51);
                                MPI.COMM_WORLD.Recv(output, 0, count, MPI.INT, 1, 51);
                            } else {
                                MPI.COMM_WORLD.Recv(output, 0, count, MPI.INT, 0, 51);
                                MPI.COMM_WORLD.Send(local, 0, count, MPI.INT, 0, 51);
                            }
                            if (operation.equals("blocking_compute_pair")) computeResult = independentWork(count);
                        }
                        case "nonblocking_pair", "nonblocking_compute_pair" -> {
                            var receive = MPI.COMM_WORLD.Irecv(output, 0, count, MPI.INT, 1 - rank, 52);
                            var send = MPI.COMM_WORLD.Isend(local, 0, count, MPI.INT, 1 - rank, 52);
                            if (operation.equals("nonblocking_compute_pair")) computeResult = independentWork(count);
                            receive.Wait();
                            send.Wait();
                        }
                        default -> throw new AssertionError(operation);
                    }
                    long elapsed = System.nanoTime() - start;
                    boolean valid = switch (operation) {
                        case "broadcast" -> uniform(local, 1);
                        case "scatter" -> uniform(output, rank + 1);
                        case "gather" -> rank != 0 || gathered(root, count);
                        case "reduce" -> rank != 0 || uniform(output, ranks * (ranks + 1) / 2);
                        case "allreduce" -> uniform(output, ranks * (ranks + 1) / 2);
                        default -> uniform(output, 2 - rank);
                    };
                    int[] failures = new int[1];
                    MPI.COMM_WORLD.Allreduce(new int[]{valid ? 0 : 1}, 0, failures, 0, 1, MPI.INT, MPI.SUM);
                    if (failures[0] != 0) throw new IllegalStateException("Payload mismatch: " + operation);
                    MPI.COMM_WORLD.Gather(new long[]{elapsed}, 0, 1, MPI.LONG, rankElapsed, 0, 1, MPI.LONG, 0);
                    if (rank == 0 && run >= 0) {
                        for (int worker = 0; worker < ranks; worker++) {
                            System.out.printf(Locale.ROOT, "%s,%d,%d,%d,%d,%d%n", operation, ranks,
                                    worker, count, run + 1, rankElapsed[worker]);
                        }
                    }
                }
            }
        } finally {
            MPI.Finalize();
        }
    }

    private static boolean uniform(int[] payload, int expected) {
        for (int value : payload) if (value != expected) return false;
        return true;
    }

    private static boolean gathered(int[] payload, int count) {
        for (int i = 0; i < payload.length; i++) if (payload[i] != i / count + 1) return false;
        return true;
    }

    private static long independentWork(int elements) {
        long value = elements;
        for (int i = 0; i < elements * 8; i++) {
            value = Long.rotateLeft(value ^ i, 9) * 31 + i;
        }
        return value;
    }
}
