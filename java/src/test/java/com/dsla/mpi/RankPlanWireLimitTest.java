package com.dsla.mpi;

import com.dsla.distributed.scheduler.TaskPartitioner;
import com.dsla.model.LogEntry;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankPlanWireLimitTest {
    @Test
    void respectsTheEncodedCapForMultibyteAndAbsentRecordsWithoutLosingCoverage() throws Exception {
        var logs = new ArrayList<LogEntry>();
        logs.add(null);
        logs.add(new LogEntry("2026-01-01 10:00:00", "192.0.2.1", "\u96ea".repeat(12), "FAILED"));
        logs.add(new LogEntry("2026-01-01 10:00:01", "192.0.2.2", "\u96ea".repeat(12), "SUCCESS"));
        logs.add(null);
        int cap = 150;
        var plan = RankPlan.build(logs, new double[]{1, 1}, 20, 5, cap);
        var tasks = plan.stream().flatMap(List::stream).toList();

        TaskPartitioner.verifyCoverage(tasks, logs.size());
        for (var task : tasks) {
            byte[] encoded = MpiFrames.task(task);
            assertTrue(encoded.length <= cap);
            assertEquals(MpiFrames.TASK_HEADER_BYTES
                    + task.records().stream().mapToInt(MpiFrames::recordWireBytes).sum(), encoded.length);
            assertEquals(task, MpiFrames.readTask(encoded));
        }
    }

    @Test
    void refusesAnIndividualRecordThatDoesNotFitRatherThanDroppingIt() {
        var input = List.of(new LogEntry("2026-01-01 10:00:00", "192.0.2.1", "account", "FAILED"));
        assertThrows(IllegalArgumentException.class, () -> RankPlan.build(input, new double[]{1}, 20, 5, 50));
    }
}
