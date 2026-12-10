package com.dsla.benchmark.profile;

import com.dsla.model.LogEntry;
import com.dsla.mpi.MpiSecurity;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ProfileEngineTest {
    @Test
    void profilesLocalEnginesWithTheSameSecurityResults() throws Exception {
        var logs = List.of(new LogEntry("2026-12-10 00:00:00", "192.0.2.1", "alice", "FAILED"),
                new LogEntry("2026-12-10 00:00:01", "192.0.2.1", "alice", "SUCCESS"));
        String expected = MpiSecurity.digest(ProfileEngine.SEQUENTIAL.analyze(logs, 0, 2, 1, null));
        for (var engine : List.of(ProfileEngine.MULTITHREADED, ProfileEngine.PRODUCER_CONSUMER,
                ProfileEngine.FORK_JOIN)) {
            assertEquals(expected, MpiSecurity.digest(engine.analyze(logs, 0, 2, 1, null)));
        }
    }
}
