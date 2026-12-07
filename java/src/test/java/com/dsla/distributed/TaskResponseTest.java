
package com.dsla.distributed;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TaskResponseTest {

    private DistributedTask task() {

        return new DistributedTask(
                UUID.randomUUID(),
                10,
                ProcessingMode.SEQUENTIAL,
                1, 16, 5,
                List.of(
                        NetworkLogRecord.absent()
                )
        );
    }

    private PartialStatistics statistics() {

        return new PartialStatistics(
                1, 0, 0, 1,
                Map.of(), Map.of()
        );
    }

    @Test
    void createsSuccessfulResponse() {

        var task = task();

        var response = TaskResponse.success(
                task,
                "worker-a",
                statistics(),
                1_000_000
        );

        assertTrue(response.successful());

        assertEquals(
                task.taskId(),
                response.taskId()
        );

        assertEquals(
                statistics(),
                response.statistics()
        );

        assertNull(response.errorMessage());

        assertEquals(
                1.0,
                response.processingMilliseconds()
        );

        assertEquals(11, response.endExclusive());
    }

    @Test
    void createsFailureResponse() {

        var response = TaskResponse.failure(
                task(),
                "worker-a",
                "Processing failed",
                100
        );

        assertFalse(response.successful());

        assertNull(response.statistics());

        assertEquals(
                "Processing failed",
                response.errorMessage()
        );
    }

    @Test
    void responseMatchesOriginalTask() {

        var task = task();

        var response = TaskResponse.success(
                task,
                "worker-a",
                statistics(),
                100
        );

        assertTrue(
                response.matchesTask(task)
        );
    }

    @Test
    void rejectsDifferentTaskIdentity() {

        var response = TaskResponse.success(
                task(),
                "worker-a",
                statistics(),
                100
        );

        assertFalse(
                response.matchesTask(task())
        );
    }

    @Test
    void rejectsMismatchedRecordRange() {

        var original = task();

        var changed = new DistributedTask(
                original.taskId(),
                20,
                original.mode(),
                1, 16, 5,
                original.records()
        );

        var response = TaskResponse.success(
                original,
                "worker-a",
                statistics(),
                100
        );

        assertFalse(
                response.matchesTask(changed)
        );
    }

    @Test
    void rejectsMismatchedProcessingMode() {

        var original = task();

        var changed = new DistributedTask(
                original.taskId(),
                original.startIndex(),
                ProcessingMode.FORK_JOIN,
                1, 16, 5,
                original.records()
        );

        var response = TaskResponse.success(
                original,
                "worker-a",
                statistics(),
                100
        );

        assertFalse(
                response.matchesTask(changed)
        );
    }

    @Test
    void rejectsIncorrectStatisticsCount() {

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskResponse.success(
                        task(),
                        "worker-a",
                        PartialStatistics.empty(),
                        100
                )
        );
    }

    @Test
    void rejectsBlankWorkerIdentifier() {

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskResponse.success(
                        task(),
                        " ",
                        statistics(),
                        100
                )
        );
    }

    @Test
    void rejectsBlankFailureMessage() {

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskResponse.failure(
                        task(),
                        "worker-a",
                        "",
                        100
                )
        );
    }

    @Test
    void rejectsNegativeProcessingTime() {

        assertThrows(
                IllegalArgumentException.class,

                () -> TaskResponse.success(
                        task(),
                        "worker-a",
                        statistics(),
                        -1
                )
        );
    }

    @Test
    void rejectsFailureContainingStatistics() {

        var task = task();

        assertThrows(
                IllegalArgumentException.class,

                () -> new TaskResponse(
                        task.taskId(),
                        task.startIndex(),
                        task.recordCount(),
                        "worker-a",
                        task.mode(),
                        false,
                        statistics(),
                        "Failed",
                        100
                )
        );
    }

    @Test
    void rejectsSuccessContainingError() {

        var task = task();

        assertThrows(
                IllegalArgumentException.class,

                () -> new TaskResponse(
                        task.taskId(),
                        task.startIndex(),
                        task.recordCount(),
                        "worker-a",
                        task.mode(),
                        true,
                        statistics(),
                        "Unexpected error",
                        100
                )
        );
    }
}
