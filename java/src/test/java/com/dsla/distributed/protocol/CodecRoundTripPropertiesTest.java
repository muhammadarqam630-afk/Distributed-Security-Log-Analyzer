package com.dsla.distributed.protocol;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.ProcessingMode;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Random;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CodecRoundTripPropertiesTest {
    @Property(tries = 100, seed = "210102")
    void preservesTaskIdentityAndAllRecordFields(@ForAll long seed,
            @ForAll @IntRange(min = 1, max = 50) int count) throws Exception {
        var random = new Random(seed);
        var records = new ArrayList<NetworkLogRecord>();
        for (int i = 0; i < count; i++) {
            records.add(switch (random.nextInt(3)) {
                case 0 -> NetworkLogRecord.absent();
                case 1 -> NetworkLogRecord.of("2026-12-10 00:00:00", "192.0.2.1",
                        "光-" + random.nextInt(), "FAILED");
                default -> NetworkLogRecord.of(null, "192.0.2.2", null, null);
            });
        }
        var task = new DistributedTask(new UUID(seed, ~seed), 10, ProcessingMode.FORK_JOIN, 2, 4, 5, records);
        var encoded = new ByteArrayOutputStream();
        MessageCodec.writeTask(encoded, task);
        assertEquals(task, MessageCodec.readTask(new ByteArrayInputStream(encoded.toByteArray())));
    }
}
