package com.dsla.benchmark.profile;

import com.dsla.model.LogEntry;
import com.dsla.mpi.MpiSecurity;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

class EngineEquivalencePropertiesTest {
    @Property(tries = 50, seed = "210103")
    void localEnginesAgreeOnShuffledAndDuplicateLogTimes(@ForAll long seed,
            @ForAll @IntRange(min = 1, max = 45) int count,
            @ForAll @IntRange(min = 1, max = 6) int threshold) throws Exception {
        var random = new Random(seed);
        var time = LocalDateTime.of(2026, 12, 10, 0, 0);
        var format = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");
        var logs = new ArrayList<LogEntry>();
        for (int i = 0; i < count; i++) {
            logs.add(new LogEntry(format.format(time.plusSeconds(random.nextInt(125))),
                    "192.0.2." + (1 + random.nextInt(3)), "user" + random.nextInt(4),
                    random.nextBoolean() ? "FAILED" : "SUCCESS"));
        }
        var expected = ProfileEngine.SEQUENTIAL.analyze(logs, 0, 1, threshold, null);
        for (var engine : List.of(ProfileEngine.MULTITHREADED, ProfileEngine.PRODUCER_CONSUMER,
                ProfileEngine.FORK_JOIN)) {
            MpiSecurity.requireMatch(expected, engine.analyze(logs, 0, Math.min(4, count), threshold, null));
        }
    }
}
