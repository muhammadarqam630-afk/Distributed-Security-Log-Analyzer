"""Check comparable benchmark summaries for configured regressions."""

import argparse
import csv
import json
import math
import sys
from pathlib import Path

from report import KEY, table


METRICS = ("wall_median_ns", "max_sampled_heap_bytes")
RUNTIME = ("environment", "java", "os", "architecture", "logical_processors", "jvm",
           "sample_ms", "warmups", "trials")


def require_comparable_runtime(baseline, candidate):
    left, right = [json.loads(path.with_name("environment.json").read_text(encoding="utf-8"))
                   for path in (baseline, candidate)]
    for field in RUNTIME:
        if left[field] != right[field]:
            raise ValueError(f"Benchmark runtime mismatch: {field}")


def indexed(path):
    result = {}
    for row in table(path):
        key = tuple(row[field] for field in KEY)
        if key in result or int(row["trials"]) < 3:
            raise ValueError("Repeated case or fewer than three measured trials")
        values = tuple(float(row[name]) for name in METRICS)
        if not all(math.isfinite(value) and value > 0 for value in values):
            raise ValueError("Regression metrics must be positive and finite")
        result[key] = values
    if not result:
        raise ValueError("No comparable cases")
    return result


def compare(baseline, candidate, wall_limit, heap_limit):
    if set(baseline) != set(candidate):
        raise ValueError("Experiment cases, settings or security fingerprints do not match")
    for key in sorted(baseline):
        changes = tuple(100 * (new / old - 1) for old, new in zip(baseline[key], candidate[key]))
        yield (*key, *changes, "REGRESSION" if changes[0] > wall_limit or changes[1] > heap_limit else "PASS")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("candidate", type=Path)
    parser.add_argument("--wall-percent", type=float, default=20)
    parser.add_argument("--heap-percent", type=float, default=25)
    args = parser.parse_args()
    if not all(math.isfinite(value) and value >= 0 for value in (args.wall_percent, args.heap_percent)):
        parser.error("Regression limits must be finite and nonnegative")
    try:
        require_comparable_runtime(args.baseline, args.candidate)
        baseline = indexed(args.baseline)
        candidate = indexed(args.candidate)
        rows = list(compare(baseline, candidate, args.wall_percent, args.heap_percent))
    except (KeyError, ValueError, OSError) as invalid:
        parser.error(str(invalid))
    writer = csv.writer(sys.stdout, lineterminator="\n")
    writer.writerow((*KEY, "wall_change_percent", "heap_change_percent", "status"))
    writer.writerows(rows)
    return int(any(row[-1] == "REGRESSION" for row in rows))


if __name__ == "__main__":
    raise SystemExit(main())
