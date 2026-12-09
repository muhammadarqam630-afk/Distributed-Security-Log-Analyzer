"""Recompute archived CPU timing statistics. Run from the repository root."""
import csv
import math
from collections import defaultdict
from pathlib import Path
from statistics import median


def read(path):
    with path.open(encoding="utf-8-sig", newline="") as source:
        return list(csv.DictReader(source))


def experiments():
    for phase, name in [(4, "pipeline"), (5, "phase5"), (5, "confirmation")]:
        folder = Path(f"results/phase-{phase:02}")
        keys = ["dataset", "consumers", "queue_capacity"] if phase == 4 else [
            "dataset", "parallelism", "threshold", "queue_capacity", "failure_threshold", "mode"]
        groups = defaultdict(list)
        for raw in read(folder / f"{name}-raw.csv"):
            groups[tuple(raw[k] for k in keys)].append(raw)
        for summary in read(folder / f"{name}-summary.csv"):
            key = tuple(summary[k] for k in keys)
            trials = groups.pop(key)
            count = int(summary["runs"])
            if sorted(int(t["run"]) for t in trials) != list(range(1, count + 1)):
                raise ValueError(f"Missing or repeated run for {key}")
            metrics = {}
            if phase == 4:
                for column in ["sequential_ms", "parallel_ms", "pipeline_ms"]:
                    metrics[column] = median(float(t[column]) for t in trials)
                elapsed = metrics["pipeline_ms"]
                metrics["speedup"] = metrics["sequential_ms"] / elapsed
            else:
                elapsed = median(float(t["time_ms"]) for t in trials)
                metrics["median_ms"] = elapsed
            metrics["throughput"] = int(summary["records"]) * 1000 / elapsed
            for column, actual in metrics.items():
                # Timing summaries retain six or nine decimals and throughput three.
                if not math.isclose(actual, float(summary[column]), abs_tol=0.00051 if column=="throughput" else 0.000001):
                    raise ValueError(f"{name} {key} {column}: {actual} differs from {summary[column]}")
            yield name, {k:summary[k] for k in keys}, count, metrics
        if groups:
            raise ValueError(f"Unreported configurations in {name}")


if __name__ == "__main__":
    for suite, configuration, runs, metrics in experiments():
        print(suite, configuration, runs, metrics)
