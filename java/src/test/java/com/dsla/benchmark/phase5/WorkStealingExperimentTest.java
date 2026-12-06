package com.dsla.benchmark.phase5;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class WorkStealingExperimentTest {

    @TempDir
    Path directory;

    private final WorkStealingExperiment experiment =
            new WorkStealingExperiment();

    @Test
    void uniformWorkloadPreservesChecksum()
            throws Exception {

        var workload =
            WorkStealingExperiment.Workload.UNIFORM;

        var result = experiment.run(
            1024, 4, 64, workload
        );

        assertEquals(
            experiment.sequentialChecksum(
                1024, workload
            ),
            result.checksum()
        );
    }

    @Test
    void skewedWorkloadPreservesChecksum()
            throws Exception {

        var workload =
            WorkStealingExperiment.Workload.SKEWED;

        var result = experiment.run(
            1024, 4, 64, workload
        );

        assertEquals(
            experiment.sequentialChecksum(
                1024, workload
            ),
            result.checksum()
        );
    }

    @Test
    void recordsActualLeafTasks()
            throws Exception {

        var result = experiment.run(
            1024, 4, 64,
            WorkStealingExperiment.Workload.UNIFORM
        );

        assertEquals(16, result.leafTasks());

        assertTrue(result.steals() >= 0);

        assertTrue(
            result.participatingWorkers() >= 1
        );

        assertTrue(result.milliseconds() > 0);
    }

    @Test
    void rejectsInvalidThreshold() {

        assertThrows(
            IllegalArgumentException.class,

            () -> experiment.run(
                100, 4, 0,
                WorkStealingExperiment.Workload.UNIFORM
            )
        );
    }

    @Test
    void exportsActualMeasurement()
            throws Exception {

        var result = experiment.run(
            100, 2, 16,
            WorkStealingExperiment.Workload.UNIFORM
        );

        experiment.export(
            List.of(result),
            directory
        );

        assertEquals(
            2,
            Files.readAllLines(
                directory.resolve(
                    "work-stealing-raw.csv"
                )
            ).size()
        );
    }
}