package com.dsla.mpi;
import com.dsla.reader.LogReader;
import com.dsla.model.*;
import com.dsla.sequential.SequentialAnalyzer;
import java.util.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
class MpiCoreTest {
    private List<LogEntry> logs(int n){return java.util.stream.IntStream.range(0,n).mapToObj(i->new LogEntry("2026-01-01 00:00:00","10.0.0.1","u","FAILED")).toList();}
    @ParameterizedTest @ValueSource(ints={1,2,3,4,8,16}) void rankCoverage(int n){double[] w=new double[n];Arrays.fill(w,1);var plan=RankPlan.build(logs(7),w,2,5);assertEquals(n,plan.size());assertEquals(7,plan.stream().flatMap(List::stream).mapToInt(t->t.recordCount()).sum());}
    @Test void weighted(){var p=RankPlan.build(logs(10),new double[]{1,3},2,5);assertEquals(3,p.get(0).stream().mapToInt(t->t.recordCount()).sum());}
    @Test void empty(){assertTrue(RankPlan.build(List.of(),new double[]{1,1},1,5).stream().allMatch(List::isEmpty));}
    @Test void invalidChunk(){assertThrows(IllegalArgumentException.class,()->RankPlan.build(logs(1),new double[]{1},4097,5));}
    @Test void invalidWeights(){assertThrows(IllegalArgumentException.class,()->RankPlan.build(logs(1),new double[]{0},1,5));}
    @Test void frameRoundTrip()throws Exception{var t=RankPlan.build(logs(3),new double[]{1},3,5).get(0).get(0);assertEquals(t,MpiFrames.readTask(MpiFrames.task(t)));var r=new RankProcessor().process(t,0);assertEquals(r,MpiFrames.readResponse(MpiFrames.response(r)));}
    @Test void trailingBytes()throws Exception{var t=RankPlan.build(logs(1),new double[]{1},1,5).get(0).get(0);byte[] data=MpiFrames.task(t);assertThrows(java.io.IOException.class,()->MpiFrames.readTask(Arrays.copyOf(data,data.length+1)));}
    @Test void frameBounds(){assertThrows(IllegalArgumentException.class,()->MpiFrames.checkLength(0));assertThrows(IllegalArgumentException.class,()->MpiFrames.checkLength(Integer.MAX_VALUE));}
    @ParameterizedTest @ValueSource(strings={"brute_force","distributed_attack","invalid_records","normal_logins","password_spraying","phase6_cross_worker","phase6_empty","threshold_boundary"}) void security(String dataset)throws Exception{
        Path path=Path.of("../datasets/testing",dataset+".csv");if(!Files.exists(path))path=Path.of("datasets/testing",dataset+".csv");
        var reader=new LogReader();var logs=reader.readLogs(path.toString());var expected=new SequentialAnalyzer(5).analyze(logs,reader.getInvalidRecords());
        var plan=RankPlan.build(logs,new double[]{1,2,1,1},2,5);var responses=new ArrayList<List<com.dsla.distributed.model.TaskResponse>>();
        for(int r=0;r<plan.size();r++){var rr=new ArrayList<com.dsla.distributed.model.TaskResponse>();for(var t:plan.get(r))rr.add(new RankProcessor().process(MpiFrames.readTask(MpiFrames.task(t)),r));responses.add(rr);}
        var actual=MpiSecurity.aggregate(plan,responses,logs.size(),reader.getInvalidRecords(),5);MpiSecurity.requireMatch(expected,actual);assertEquals(MpiSecurity.digest(expected),MpiSecurity.digest(actual));
    }
    @Test void missingResponse(){var plan=RankPlan.build(logs(2),new double[]{1},2,5);assertThrows(IllegalArgumentException.class,()->MpiSecurity.aggregate(plan,List.of(List.of()),2,0,5));}
    @Test void wrongRank()throws Exception{var plan=RankPlan.build(logs(2),new double[]{1},2,5);var response=new RankProcessor().process(plan.get(0).get(0),1);assertThrows(IllegalArgumentException.class,()->MpiSecurity.aggregate(plan,List.of(List.of(response)),2,0,5));}
    @Test void options(){var o=MpiOptions.parse(new String[]{"in","out","1024","5","2","5","1,2"});assertArrayEquals(new double[]{1,2},o.capacities(2));assertThrows(IllegalArgumentException.class,()->o.capacities(3));}
}
