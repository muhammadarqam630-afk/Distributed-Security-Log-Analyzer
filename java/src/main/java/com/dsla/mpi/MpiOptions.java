package com.dsla.mpi;
import java.util.Arrays;
import java.nio.file.Path;

public record MpiOptions(Path dataset,Path output,int chunk,int threshold,int warmups,int runs,String weights,int maxTaskBytes) {
    public MpiOptions {
        if(dataset==null||output==null||chunk<1||chunk>4096||threshold<1||warmups<0||runs<1||runs>100||warmups>100)
            throw new IllegalArgumentException("Invalid MPI configuration");
        if(weights==null||weights.isBlank()) throw new IllegalArgumentException("Missing rank weights");
        if (maxTaskBytes <= MpiFrames.TASK_HEADER_BYTES || maxTaskBytes > MpiFrames.MAX_FRAME)
            throw new IllegalArgumentException("Invalid encoded task size limit");
    }
    public MpiOptions(Path dataset, Path output, int chunk, int threshold, int warmups, int runs, String weights) {
        this(dataset, output, chunk, threshold, warmups, runs, weights, MpiFrames.MAX_FRAME);
    }

    public static MpiOptions parse(String[] args){
        if(args.length!=7 && args.length!=8)throw new IllegalArgumentException("Usage: dataset output chunk threshold warmups runs weights(equal, adaptive, or comma-separated) [max-task-bytes]");
        return new MpiOptions(Path.of(args[0]),Path.of(args[1]),Integer.parseInt(args[2]),Integer.parseInt(args[3]),Integer.parseInt(args[4]),Integer.parseInt(args[5]),args[6],
                args.length == 8 ? Integer.parseInt(args[7]) : MpiFrames.MAX_FRAME);
    }
    public boolean adaptive() { return weights.equalsIgnoreCase("adaptive"); }

    public double[] capacities(int size){
        if(size<1)throw new IllegalArgumentException("Invalid rank count");
        double[] result=new double[size];
        if(weights.equalsIgnoreCase("equal") || adaptive()){Arrays.fill(result,1);return result;}
        String[] parts=weights.split(",",-1);if(parts.length!=size)throw new IllegalArgumentException("One weight per rank required");
        for(int i=0;i<size;i++){result[i]=Double.parseDouble(parts[i]);if(!Double.isFinite(result[i])||result[i]<=0)throw new IllegalArgumentException("Invalid weight");}
        return result;
    }
}
