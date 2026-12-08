import mpi.MPI;
public final class DslaMpiSmoke {
    public static void main(String[] args) throws Exception {
        MPI.Init(args);
        int rank = MPI.COMM_WORLD.Rank();
        int size = MPI.COMM_WORLD.Size();
        try {
            if (size != 4) throw new IllegalStateException("Expected four ranks, got " + size);
            int[] token = {rank == 0 ? 2026 : 0};
            MPI.COMM_WORLD.Bcast(token, 0, 1, MPI.INT, 0);
            int[] input = {rank + 1};
            int[] sum = {0};
            MPI.COMM_WORLD.Reduce(input, 0, sum, 0, 1, MPI.INT, MPI.SUM, 0);
            int[] gathered = new int[size];
            MPI.COMM_WORLD.Gather(input, 0, 1, MPI.INT, gathered, 0, 1, MPI.INT, 0);
            if (rank == 0) {
                MPI.COMM_WORLD.Send(new int[]{42}, 0, 1, MPI.INT, 1, 17);
                int[] reply = {0};
                MPI.COMM_WORLD.Recv(reply, 0, 1, MPI.INT, 1, 18);
                if (reply[0] != 43 || sum[0] != 10) throw new IllegalStateException("Communication mismatch");
                for (int i=0; i<size; i++) if(gathered[i]!=i+1) throw new IllegalStateException("Gather mismatch");
            } else if (rank == 1) {
                int[] message = {0};
                MPI.COMM_WORLD.Recv(message, 0, 1, MPI.INT, 0, 17);
                MPI.COMM_WORLD.Send(new int[]{message[0]+1}, 0, 1, MPI.INT, 0, 18);
            }
            if (token[0] != 2026) throw new IllegalStateException("Broadcast mismatch");
            System.out.println("DSLA_RANK_PASS rank="+rank+" size="+size);
            MPI.COMM_WORLD.Barrier();
            if(rank==0) System.out.println("DSLA_MPI_SMOKE_PASS ranks=4 sum=10");
        } finally { MPI.Finalize(); }
    }
}
