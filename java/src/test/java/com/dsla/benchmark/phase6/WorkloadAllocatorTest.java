package com.dsla.benchmark.phase6;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;import static com.dsla.benchmark.phase6.WorkloadAllocator.*;
class WorkloadAllocatorTest {
 @Test void equal(){assertEquals(java.util.List.of(new Range(0,4),new Range(4,7),new Range(7,10)),allocate(10,new double[]{1,5,2},Strategy.EQUAL));}
 @Test void weighted(){assertEquals(java.util.List.of(new Range(0,8),new Range(8,12)),allocate(12,new double[]{2,1},Strategy.WEIGHTED));}
 @Test void rounding(){var rows=allocate(17,new double[]{7,3,1},Strategy.WEIGHTED);assertEquals(17,rows.stream().mapToInt(Range::size).sum());assertEquals(rows.get(0).to(),rows.get(1).from());}
 @Test void small(){assertEquals(1,allocate(1,new double[]{1,1,1},Strategy.EQUAL).stream().mapToInt(Range::size).sum());}
 @Test void empty(){assertEquals(0,allocate(0,new double[]{1},Strategy.WEIGHTED).get(0).size());}
 @Test void bad(){assertThrows(IllegalArgumentException.class,()->allocate(5,new double[]{0},Strategy.WEIGHTED));}
}
