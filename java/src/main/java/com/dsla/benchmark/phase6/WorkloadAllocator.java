package com.dsla.benchmark.phase6;
import java.util.*;
public final class WorkloadAllocator {
    public enum Strategy { EQUAL, WEIGHTED }
    public record Range(int from, int to) { public int size(){return to-from;} }
    public static List<Range> allocate(int records, double[] capacity, Strategy strategy) {
        Objects.requireNonNull(strategy);
        if(records<0 || capacity.length==0) throw new IllegalArgumentException("Invalid allocation");
        double max=0;
        for(double c:capacity){if(!Double.isFinite(c)||c<=0) throw new IllegalArgumentException("Invalid capacity"); max=Math.max(max,c);}
        int n=capacity.length; double[] w=new double[n], fraction=new double[n]; int[] count=new int[n];
        double sum=0; for(int i=0;i<n;i++){w[i]=strategy==Strategy.EQUAL?1:capacity[i]/max;sum+=w[i];}
        long assigned=0; Integer[] order=new Integer[n];
        for(int i=0;i<n;i++){double exact=records*(w[i]/sum);count[i]=(int)Math.floor(exact);fraction[i]=exact-count[i];assigned+=count[i];order[i]=i;}
        Arrays.sort(order,Comparator.<Integer>comparingDouble(i->fraction[i]).reversed().thenComparingInt(i->i));
        for(long k=assigned;k<records;k++) count[order[(int)((k-assigned)%n)]]++;
        List<Range> out=new ArrayList<>(); int start=0;
        for(int c:count){out.add(new Range(start,Math.addExact(start,c)));start+=c;}
        if(start!=records) throw new IllegalStateException("Allocation mismatch"); return List.copyOf(out);
    }
}
