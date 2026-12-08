package com.dsla.finalbench;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class ComparisonMainTest {
    @TempDir Path temp;
    @Test void shaMatchesKnownVector() throws Exception {Path p=temp.resolve("a");Files.writeString(p,"abc");assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",ComparisonMain.sha(p));}
    @Test void malformedInputChangesReference() throws Exception {Path a=temp.resolve("a.csv"),b=temp.resolve("b.csv");String header="timestamp,ip,username,status\n";Files.writeString(a,header);Files.writeString(b,header+"malformed\n");assertNotEquals(ComparisonMain.reference(a,5),ComparisonMain.reference(b,5));}
    @Test void missingDatasetRejected(){assertThrows(Exception.class,()->ComparisonMain.reference(temp.resolve("missing.csv"),5));}
    @Test void invalidThresholdRejected() throws Exception{Path p=temp.resolve("a.csv");Files.writeString(p,"timestamp,ip,username,status\n");assertThrows(IllegalArgumentException.class,()->ComparisonMain.reference(p,0));}
}
