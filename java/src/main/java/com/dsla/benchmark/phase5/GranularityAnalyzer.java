package com.dsla.benchmark.phase5;

public final class GranularityAnalyzer {

    public record Statistics(
            int records,
            int threshold,
            long leafTasks,
            long totalTasks,
            int maximumDepth,
            int minimumLeafSize,
            int maximumLeafSize) {

        public double averageLeafSize() {

            return leafTasks == 0
                    ? 0
                    : (double) records / leafTasks;
        }

        public double tasksPerWorker(int workers) {

            if (workers < 1) {
                throw new IllegalArgumentException(
                    "Worker count must be positive"
                );
            }

            return (double) leafTasks / workers;
        }
    }

    private record Node(
            long leaves,
            int depth,
            int minimum,
            int maximum) {
    }

    public Statistics analyze(
            int records,
            int threshold) {

        if (records < 0 || threshold < 1) {

            throw new IllegalArgumentException(
                "Invalid granularity settings"
            );
        }

        if (records == 0) {

            return new Statistics(
                0, threshold, 0, 0, 0, 0, 0
            );
        }

        Node node = split(records, threshold);

        return new Statistics(
            records,
            threshold,
            node.leaves(),
            2 * node.leaves() - 1,
            node.depth(),
            node.minimum(),
            node.maximum()
        );
    }

    private Node split(int count, int threshold) {

        if (count <= threshold) {

            return new Node(
                1, 0, count, count
            );
        }

        int leftCount = count / 2;

        int rightCount = count - leftCount;

        Node left = split(leftCount, threshold);

        Node right = leftCount == rightCount
                ? left
                : split(rightCount, threshold);

        return new Node(
            left.leaves() + right.leaves(),
            1 + Math.max(left.depth(), right.depth()),
            Math.min(left.minimum(), right.minimum()),
            Math.max(left.maximum(), right.maximum())
        );
    }
}