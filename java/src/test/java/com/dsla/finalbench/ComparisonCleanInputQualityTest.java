package com.dsla.finalbench;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
class ComparisonCleanInputQualityTest {
    @TempDir Path dir;
    @Test void invalidTimestampRejectedBeforeNetwork() throws Exception {
        Path input=dir.resolve("bad.csv"),config=dir.resolve("workers.tsv"),out=dir.resolve("out");
        Files.writeString(input,"timestamp,ip,username,status\nbad,192.0.2.1,u,FAILED\n");
        Files.writeString(config,"worker\t127.0.0.1\t9201\t1\n");
        var e=assertThrows(IllegalArgumentException.class,()->ComparisonMain.main(new String[]{input.toString(),out.toString(),"1",config.toString(),"1","5","0","1","host"}));
        assertTrue(e.getMessage().contains("valid timestamps"));assertFalse(Files.exists(out));
    }
}
