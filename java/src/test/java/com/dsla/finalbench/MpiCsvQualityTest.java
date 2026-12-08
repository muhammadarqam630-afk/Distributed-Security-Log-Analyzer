package com.dsla.finalbench;
import org.junit.jupiter.api.Test;
class MpiCsvQualityTest {
 @Test void strictQuoting() throws Exception{MpiCsvQualityChecks.quoting();}
 @Test void headersAndWidths() throws Exception{MpiCsvQualityChecks.files();}
}
