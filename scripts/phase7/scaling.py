"""Run verified strong and weak multicore scaling experiments with MPJ Express."""
import argparse
import csv
import math
import statistics
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def read_csv(path):
    with path.open(newline="", encoding="utf-8") as source:
        return list(csv.DictReader(source))


def write_csv(path, rows):
    with path.open("x", newline="", encoding="utf-8") as target:
        writer = csv.DictWriter(target, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)


def validate_rank_telemetry(destination, rows, ranks, max_task_bytes):
    keys = {(int(row["run"]), rank) for row in rows for rank in range(ranks)}
    by_key = []
    for name in ("ranks.csv", "communication.csv", "allocation.csv"):
        entries = read_csv(destination / name)
        indexed = {(int(row["run"]), int(row["rank"])): row for row in entries}
        if len(entries) != len(keys) or indexed.keys() != keys:
            raise ValueError(f"missing or duplicate rank samples in {destination / name}")
        by_key.append(indexed)

    rank_rows, communication, allocations = by_key
    for key in keys:
        rank = rank_rows[key]
        profile = communication[key]
        allocation = allocations[key]
        posted = int(profile["p2p_post_ns"])
        waited = int(profile["p2p_wait_ns"])
        frame = int(profile["max_frame_bytes"])
        task_frame = int(profile["max_task_frame_bytes"])
        if (min(posted, waited, int(profile["scatter_and_reduce_ns"]), frame) < 0
                or not 0 <= task_frame <= min(frame, max_task_bytes)
                or frame > 16 * 1024 * 1024 + 11
                or posted + waited != int(rank["p2p_call_ns"])):
            raise ValueError(f"inconsistent communication profile in {destination} for {key}")
        if (allocation["records"] != rank["records"] or allocation["compute_ns"] != rank["compute_ns"]
                or not all(math.isfinite(float(allocation[column])) and float(allocation[column]) > 0
                           for column in ("weight_used", "next_weight"))):
            raise ValueError(f"inconsistent allocation profile in {destination} for {key}")


def launch(dataset, destination, ranks, options):
    subprocess.run([
        sys.executable, str(ROOT / "scripts/phase7/launch.py"),
        "--dataset", str(dataset), "--output", str(destination), "--ranks", str(ranks),
        "--chunk", str(options.chunk), "--warmups", str(options.warmups), "--runs", str(options.runs),
        "--weights", options.weights, "--max-task-bytes", str(options.max_task_bytes),
        "--timeout", str(options.timeout),
    ], cwd=ROOT, check=True)
    rows = read_csv(destination / "raw.csv")
    fingerprints = {row["security_sha256"] for row in rows}
    if len(rows) != options.runs or len(fingerprints) != 1:
        raise ValueError(f"inconsistent trial evidence for {destination}")
    validate_rank_telemetry(destination, rows, ranks, options.max_task_bytes)
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--strong-input", type=Path, required=True)
    parser.add_argument("--weak-records-per-rank", type=int, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--ranks", type=int, nargs="+", default=[1, 2, 4])
    parser.add_argument("--warmups", type=int, default=2)
    parser.add_argument("--runs", type=int, default=5)
    parser.add_argument("--chunk", type=int, default=256)
    parser.add_argument("--max-task-bytes", type=int, default=16384)
    parser.add_argument("--weights", choices=("equal", "adaptive"), default="adaptive")
    parser.add_argument("--timeout", type=int, default=180)
    options = parser.parse_args()
    if (options.ranks != sorted(set(options.ranks)) or options.ranks[0] != 1
            or options.ranks[-1] > 64 or options.weak_records_per_rank < 1
            or not 0 <= options.warmups <= 100 or not 1 <= options.runs <= 100
            or options.timeout < 1):
        parser.error("expected distinct ascending ranks starting at 1 and positive bounded experiment settings")

    strong_input = options.strong_input.resolve(strict=True)
    out = options.output.resolve()
    out.mkdir(parents=True, exist_ok=False)
    summary, measured, profiles, allocations = [], [], [], []
    strong_digest = None
    for mode in ("strong", "weak"):
        reference_time = None
        for ranks in options.ranks:
            dataset = strong_input
            if mode == "weak":
                dataset = out / f"weak-{ranks}-input.csv"
                count = ranks * options.weak_records_per_rank
                subprocess.run([
                    "java", "-cp", "java/target/classes", "com.dsla.app.Main",
                    "generate", str(dataset), str(count), "42",
                ], cwd=ROOT, check=True)

            rows = launch(dataset, out / f"{mode}-{ranks}", ranks, options)
            digest = rows[0]["security_sha256"]
            if mode == "strong":
                if strong_digest is None:
                    strong_digest = digest
                elif digest != strong_digest:
                    raise ValueError("strong scaling ranks produced different security findings")
            median_ns = statistics.median(int(row["mpi_ns"]) for row in rows)
            if median_ns <= 0:
                raise ValueError("nonpositive median MPI run time")
            if reference_time is None:
                reference_time = median_ns
            relative_time = reference_time / median_ns
            summary.append({
                "scaling": mode, "ranks": ranks, "records": rows[0]["records"],
                "median_mpi_ns": median_ns,
                "speedup": f"{relative_time:.6f}" if mode == "strong" else "",
                "efficiency": f"{relative_time / ranks if mode == 'strong' else relative_time:.6f}",
                "security_sha256": digest,
            })
            measured.extend({"scaling": mode, **row} for row in rows)
            destination = out / f"{mode}-{ranks}"
            profiles.extend({"scaling": mode, "ranks": ranks, **row}
                            for row in read_csv(destination / "communication.csv"))
            allocations.extend({"scaling": mode, "ranks": ranks, **row}
                               for row in read_csv(destination / "allocation.csv"))

    write_csv(out / "trials.csv", measured)
    write_csv(out / "scaling-summary.csv", summary)
    write_csv(out / "communication.csv", profiles)
    write_csv(out / "allocations.csv", allocations)
    print("DSLA_MPI_SCALING_PASS", out)


if __name__ == "__main__":
    main()
