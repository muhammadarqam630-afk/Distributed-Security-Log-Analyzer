package com.dsla.benchmark.phase5;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ThresholdOptimizerTest {

    private FourModeBenchmark.Experiment sample(
            int records,
            int p,
            int threshold,
            double forkTime) {

        List<FourModeBenchmark.Measurement> rows =
                new ArrayList<>();

        for (var mode :
                FourModeBenchmark.Mode.values()) {

            int workers = switch (mode) {

                case SEQUENTIAL -> 1;

                case PRODUCER_CONSUMER -> p + 1;

                default -> p;
            };

            rows.add(
                new FourModeBenchmark.Measurement(
                    mode,
                    1,
                    workers,

                    mode == FourModeBenchmark.Mode.FORK_JOIN
                        ? forkTime : 100,

                    -1,
                    -1
                )
            );
        }

        return new FourModeBenchmark.Experiment(
            "sample.csv",
            records,
            new FourModeBenchmark.Settings(
                p, threshold, 128, 5, 0, 1
            ),
            rows
        );
    }

    @Test
    void selectsLowestMedianThreshold() {

        var results =
            new ThresholdOptimizer().select(
                List.of(
                    sample(1000, 4, 64, 60),
                    sample(1000, 4, 512, 20),
                    sample(1000, 4, 4096, 40)
                )
            );

        assertEquals(1, results.size());

        assertEquals(
            512, results.get(0).threshold()
        );
    }

    @Test
    void separatesParallelismLevels() {

        var results =
            new ThresholdOptimizer().select(
                List.of(
                    sample(1000, 2, 64, 20),
                    sample(1000, 4, 512, 10)
                )
            );

        assertEquals(2, results.size());
    }

    @Test
    void separatesDatasetSizes() {

        var results =
            new ThresholdOptimizer().select(
                List.of(
                    sample(1000, 4, 64, 20),
                    sample(10000, 4, 512, 80)
                )
            );

        assertEquals(2, results.size());
    }

    @Test
    void resolvesTiesDeterministically() {

        var results =
            new ThresholdOptimizer().select(
                List.of(
                    sample(1000, 4, 512, 20),
                    sample(1000, 4, 64, 20)
                )
            );

        assertEquals(
            64, results.get(0).threshold()
        );
    }
}