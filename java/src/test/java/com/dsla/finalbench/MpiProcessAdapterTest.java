package com.dsla.finalbench;
import java.nio.file.Path;import java.time.Duration;import java.util.List;
import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class MpiProcessAdapterTest {
    private MpiProcessAdapter.Request request(int ranks){return new MpiProcessAdapter.Request(Path.of("data.csv"),Path.of("out"),ranks,5,2,5,Duration.ofSeconds(60));}
    @Test void rejectsZeroRanks(){assertThrows(IllegalArgumentException.class,()->request(0));}
    @Test void rejectsTooManyRanks(){assertThrows(IllegalArgumentException.class,()->request(65));}
    @Test void launcherUsesArgumentList(){var cmd=MpiProcessAdapter.command(request(4),"python");assertEquals("python",cmd.get(0));assertEquals("4",cmd.get(cmd.indexOf("--ranks")+1));assertEquals("multicore",cmd.get(cmd.indexOf("--device")+1));}
    @Test void readsQuotedCsv() throws Exception{assertEquals(List.of("a","b,c","x\"y",""),MpiProcessAdapter.fields("a,\"b,c\",\"x\"\"y\","));}
    @Test void rejectsUnclosedQuote(){assertThrows(Exception.class,()->MpiProcessAdapter.fields("a,\"b"));}
}
