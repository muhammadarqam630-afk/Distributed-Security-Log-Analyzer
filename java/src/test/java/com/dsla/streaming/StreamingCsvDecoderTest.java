package com.dsla.streaming;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StreamingCsvDecoderTest {
    private final StreamingCsvDecoder decoder = new StreamingCsvDecoder();

    @Test
    void recognizesRotatedHeadersAndBatchRecords() {
        assertTrue(decoder.decode("\uFEFFtimestamp,ip,username,status").header());
        assertTrue(decoder.decode(" TIMESTAMP,IP,USERNAME,STATUS ").header());
        var event = decoder.decode("2026-12-10 02:00:01, 192.0.2.9 , user , failed");
        assertEquals("FAILED", event.attempt().status());
        assertEquals("192.0.2.9", event.attempt().ip());
        assertEquals("user", event.attempt().username());
    }

    @Test
    void rejectsInvalidStatusTimestampAndColumns() {
        assertTrue(decoder.decode("2026-02-30 02:00:01,x,y,SUCCESS").invalid());
        assertTrue(decoder.decode("2026-12-10 02:00:01,x,y,UNKNOWN").invalid());
        assertTrue(decoder.decode("2026-12-10 02:00:01,x,,FAILED").invalid());
    }
}
