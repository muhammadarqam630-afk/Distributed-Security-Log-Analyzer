package com.dsla.mpi;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.model.LogEntry;
import com.dsla.sequential.SequentialAnalyzer;
import java.util.*;
public final class RankOwnershipQualityChecks {
    private static List<LogEntry> rows(){return List.of(new LogEntry("2026-01-01 00:00:00","x","u","FAILED"),new LogEntry("2026-01-01 00:00:01","y","u","FAILED"));}
    public static void valid()throws Exception {var logs=rows();var plan=RankPlan.build(logs,new double[]{1,1,1},1,5);var p=new RankProcessor();var results=List.of(List.of(p.process(plan.get(0).get(0),0)),List.of(p.process(plan.get(1).get(0),1)),List.<TaskResponse>of());MpiSecurity.requireMatch(new SequentialAnalyzer().analyze(logs),MpiSecurity.aggregate(plan,results,2,0,5));}
    public static void swapped()throws Exception {var plan=RankPlan.build(rows(),new double[]{1,1},1,5);var p=new RankProcessor();var results=List.of(List.of(p.process(plan.get(1).get(0),0)),List.of(p.process(plan.get(0).get(0),1)));try{MpiSecurity.aggregate(plan,results,2,0,5);throw new AssertionError("Accepted swapped task responses");}catch(IllegalArgumentException expected){if(!expected.getMessage().contains("assigned task"))throw expected;}}
    public static void main(String[] a)throws Exception{valid();swapped();System.out.println("MPI_RANK_QUALITY_PASS");}
}
