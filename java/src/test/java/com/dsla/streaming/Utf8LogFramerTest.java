package com.dsla.streaming;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class Utf8LogFramerTest {
    @Test
    void framesUtf8AndCrLfAcrossReads() {
        var framer = new Utf8LogFramer(16);
        var lines = new ArrayList<String>();
        var rejected = new AtomicInteger();
        for (byte value : "café\r\nsecond\nunfinished".getBytes(StandardCharsets.UTF_8)) {
            framer.accept(ByteBuffer.wrap(new byte[]{value}), lines::add, rejected::incrementAndGet);
        }
        assertEquals(List.of("café", "second"), lines);
        assertEquals(0, rejected.get());
    }

    @Test
    void rejectsOversizedAndMalformedRecordsAndRecovers() {
        var framer = new Utf8LogFramer(3);
        var lines = new ArrayList<String>();
        var rejected = new AtomicInteger();
        byte[] input = {'1', '2', '3', '4', '\n', (byte) 0xff, '\n', 'o', 'k', '\n'};
        framer.accept(ByteBuffer.wrap(input), lines::add, rejected::incrementAndGet);
        assertEquals(List.of("ok"), lines);
        assertEquals(2, rejected.get());
    }
}
