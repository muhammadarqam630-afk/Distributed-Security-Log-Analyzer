package com.dsla.benchmark.phase5;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;

public final class ThresholdOptimizer {

    public record Recommendation(
            String dataset,
            int records,
            int parallelism,
            int queueCapacity,
            int failureThreshold,
            int threshold,
            double medianMilliseconds,
            double speedup) {
    }

    private record Key(
            String dataset,
            int records,
            int parallelism,
            int queueCapacity,
            int failureThreshold) {
    }

    public List<Recommendation> select(
            List<FourModeBenchmark.Experiment>
                    experiments) {

        Map<Key, FourModeBenchmark.Experiment> best =
                new LinkedHashMap<>();

        Comparator<FourModeBenchmark.Experiment>
                comparator = Comparator
                    .comparingDouble(
                        (FourModeBenchmark.Experiment e)
                        -> e.median(
                            FourModeBenchmark.Mode.FORK_JOIN
                        )
                    )
                    .thenComparingInt(
                        e -> e.settings().threshold()
                    );

        for (var experiment : experiments) {

            var settings = experiment.settings();

            Key key = new Key(
                experiment.dataset(),
                experiment.records(),
                settings.parallelism(),
                settings.queueCapacity(),
                settings.failureThreshold()
            );

            best.merge(
                key,
                experiment,
                (first, second) ->
                    comparator.compare(first, second) <= 0
                        ? first : second
            );
        }

        List<Recommendation> recommendations =
                new ArrayList<>();

        for (var experiment : best.values()) {

            var settings = experiment.settings();

            recommendations.add(
                new Recommendation(
                    experiment.dataset(),
                    experiment.records(),
                    settings.parallelism(),
                    settings.queueCapacity(),
                    settings.failureThreshold(),
                    settings.threshold(),
                    experiment.median(
                        FourModeBenchmark.Mode.FORK_JOIN
                    ),
                    experiment.speedup(
                        FourModeBenchmark.Mode.FORK_JOIN
                    )
                )
            );
        }

        return List.copyOf(recommendations);
    }
}