package com.dsla.mpi;
import org.junit.jupiter.api.Test;
class RankOwnershipQualityTest {
 @Test void emptyRankAndCompleteCoverage()throws Exception{RankOwnershipQualityChecks.valid();}
 @Test void rejectsSwappedTaskIds()throws Exception{RankOwnershipQualityChecks.swapped();}
}
