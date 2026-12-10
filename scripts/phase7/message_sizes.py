"""Measure task-frame size caps while verifying identical MPI findings."""
import argparse
import statistics
from pathlib import Path

from scaling import launch, read_csv, write_csv


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--ranks", type=int, default=2)
    parser.add_argument("--chunk", type=int, default=512)
    parser.add_argument("--warmups", type=int, default=2)
    parser.add_argument("--runs", type=int, default=5)
    parser.add_argument("--timeout", type=int, default=180)
    parser.add_argument("--cap", type=int, nargs="+", default=[4096, 16384, 65536])
    args = parser.parse_args()
    if len(set(args.cap)) != len(args.cap) or not all(49 <= cap <= 16 * 1024 * 1024 + 11 for cap in args.cap):
        parser.error("provide distinct caps inside the permitted wire frame size")

    args.weights = "equal"
    dataset = args.input.resolve(strict=True)
    out = args.output.resolve()
    out.mkdir(parents=True, exist_ok=False)
    evidence, summaries = [], []
    reference = None
    for cap in args.cap:
        args.max_task_bytes = cap
        destination = out / f"cap-{cap}"
        rows = launch(dataset, destination, args.ranks, args)
        digest = rows[0]["security_sha256"]
        if reference is None:
            reference = digest
        elif digest != reference:
            raise ValueError("task byte cap changed the security findings")
        profile = read_csv(destination / "communication.csv")
        summaries.append({
            "max_task_bytes": cap,
            "observed_max_task_bytes": max(int(row["max_task_frame_bytes"]) for row in profile),
            "ranks": args.ranks,
            "records": rows[0]["records"],
            "median_mpi_ns": statistics.median(int(row["mpi_ns"]) for row in rows),
            "security_sha256": digest,
        })
        evidence.extend({"max_task_bytes": cap, **row} for row in rows)

    write_csv(out / "message-size-trials.csv", evidence)
    write_csv(out / "message-size-summary.csv", summaries)
    print("DSLA_MPI_MESSAGE_SIZE_PASS", out)


if __name__ == "__main__":
    main()
