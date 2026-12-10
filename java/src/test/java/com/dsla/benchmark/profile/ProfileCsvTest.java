package com.dsla.benchmark.profile;

import org.junit.jupiter.api.Test;
import java.io.StringWriter;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ProfileCsvTest {
    @Test
    void escapesValuesWithoutCorruptingColumnBoundaries() throws Exception {
        var csv = new StringWriter();
        ProfileCsv.row(csv, 1, "plain", "collector, \"variant\"", "", "two\nlines");
        assertEquals("1,plain,\"collector, \"\"variant\"\"\",,\"two\nlines\"\n", csv.toString());
    }
}
