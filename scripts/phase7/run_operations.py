"""Run a repeatable local MPJ collective and exchange benchmark matrix."""

import argparse
import csv
import os
import subprocess
from pathlib import Path


FIELDS = ("operation", "ranks", "rank", "elements", "run", "elapsed_ns")
COLLECTIVES = {"broadcast", "scatter", "gather", "reduce", "allreduce"}
PAIRS = {"blocking_pair", "nonblocking_pair", "blocking_compute_pair", "nonblocking_compute_pair"}


def parse_output(output, ranks, size, runs):
    lines = output.splitlines()
    header = ",".join(FIELDS)
    if lines.count(header) != 1:
        raise ValueError("Missing or repeated operation CSV header")
    rows = list(csv.DictReader(lines[lines.index(header):]))
    operations = COLLECTIVES | PAIRS if ranks == 2 else COLLECTIVES
    remaining = {(operation, rank, run) for operation in operations
                 for rank in range(ranks) for run in range(1, runs + 1)}
    for row in rows:
        key = (row["operation"], int(row["rank"]), int(row["run"]))
        if (key not in remaining or int(row["ranks"]) != ranks or int(row["elements"]) != size
                or int(row["elapsed_ns"]) < 0):
            raise ValueError("Invalid or duplicate operation timing")
        remaining.remove(key)
    if remaining:
        raise ValueError(f"Missing {len(remaining)} operation timings")
    return rows


def benchmark(args):
    home = Path(os.environ.get("MPJ_HOME", r"C:\mpj"))
    launcher = home / "bin" / ("mpjrun.bat" if os.name == "nt" else "mpjrun.sh")
    classes = Path("java/target/mpi-operations").resolve()
    if not launcher.is_file() or not (classes / "com/dsla/mpi/MpiOperationBenchmark.class").is_file():
        raise ValueError("Build the operation benchmark and configure MPJ_HOME first")
    rows = []
    for ranks in dict.fromkeys(args.ranks):
        for size in dict.fromkeys(args.elements):
            command = [str(launcher), "-np", str(ranks), "-dev", "multicore", "-cp", str(classes),
                       "com.dsla.mpi.MpiOperationBenchmark", str(size), str(args.warmups), str(args.runs)]
            result = subprocess.run(command, check=True, capture_output=True, text=True, timeout=args.timeout)
            rows.extend(parse_output(result.stdout, ranks, size, args.runs))
    with args.output.open("x", encoding="utf-8", newline="") as destination:
        writer = csv.DictWriter(destination, fieldnames=FIELDS)
        writer.writeheader()
        writer.writerows(rows)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    parser.add_argument("--ranks", type=int, nargs="+", default=[2, 4])
    parser.add_argument("--elements", type=int, nargs="+", default=[1024, 16384])
    parser.add_argument("--warmups", type=int, default=2)
    parser.add_argument("--runs", type=int, default=5)
    parser.add_argument("--timeout", type=int, default=60)
    args = parser.parse_args()
    if (min(args.ranks) < 1 or min(args.elements) < 1 or max(args.ranks) * max(args.elements) > 4_000_000
            or not 0 <= args.warmups <= 100 or not 1 <= args.runs <= 100 or args.timeout < 1):
        parser.error("Invalid ranks, payload size, repetitions or timeout")
    benchmark(args)
