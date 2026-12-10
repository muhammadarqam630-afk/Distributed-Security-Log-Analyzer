package com.dsla.streaming;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class FramingPropertiesTest {
    @Property(tries = 80, seed = "210105")
    void arbitraryFileReadBoundariesPreserveMixedUtf8Records(@ForAll long seed,
            @ForAll @IntRange(min = 1, max = 32) int maxChunk) {
        var expected = List.of("αlice,光", "", "مرحبا,🙂", "end");
        byte[] bytes = (String.join("\r\n", expected) + "\npartial").getBytes(StandardCharsets.UTF_8);
        var random = new Random(seed);
        var actual = new ArrayList<String>();
        var framer = new Utf8LogFramer(128);
        int offset = 0;
        while (offset < bytes.length) {
            int length = Math.min(bytes.length - offset, 1 + random.nextInt(maxChunk));
            framer.accept(ByteBuffer.wrap(bytes, offset, length), actual::add, () -> fail("valid UTF-8 rejected"));
            offset += length;
        }
        assertEquals(expected, actual);
    }
}
