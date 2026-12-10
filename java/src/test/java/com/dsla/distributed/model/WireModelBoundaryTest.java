package com.dsla.distributed.model;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class WireModelBoundaryTest {
    @Test
    void enforcesStringLimitsInBytesRatherThanCharacters() {
        assertDoesNotThrow(() -> NetworkLogRecord.of(null, null, "é".repeat(128), null));
        assertThrows(IllegalArgumentException.class,
                () -> NetworkLogRecord.of(null, null, "é".repeat(128) + "a", null));
    }

    @Test
    void rejectsTaskIndexOverflowWhileAllowingTheLastValidEndIndex() {
        var payload = List.of(NetworkLogRecord.absent());
        var last = new DistributedTask(UUID.randomUUID(), Integer.MAX_VALUE - 1,
                ProcessingMode.SEQUENTIAL, 1, 1, 1, payload);
        assertEquals(Integer.MAX_VALUE, last.endExclusive());
        assertThrows(ArithmeticException.class, () -> new DistributedTask(UUID.randomUUID(),
                Integer.MAX_VALUE, ProcessingMode.SEQUENTIAL, 1, 1, 1, payload));
    }
}
