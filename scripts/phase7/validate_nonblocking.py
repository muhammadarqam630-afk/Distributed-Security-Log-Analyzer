"""Verify sparse and empty MPI input still completes with idle participating ranks."""
import argparse
import csv
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HEADER = "timestamp,ip,username,status\n"


def validate(records, output):
    dataset = output / f"input-{records}.csv"
    lines = ["2026-01-01 10:00:00,192.0.2.1,alice,FAILED\n"] if records else []
    dataset.write_text(HEADER + "".join(lines), encoding="utf-8")
    destination = output / f"case-{records}"
    subprocess.run(
        [sys.executable, str(ROOT / "scripts/phase7/launch.py"), "--dataset", str(dataset),
         "--output", str(destination), "--ranks", "4", "--chunk", "1", "--warmups", "0",
         "--runs", "1", "--weights", "adaptive", "--max-task-bytes", "128", "--timeout", "30"],
        cwd=ROOT, check=True,
    )

    with (destination / "ranks.csv").open(newline="", encoding="utf-8") as stream:
        ranks = list(csv.DictReader(stream))
    if sorted(int(row["records"]) for row in ranks) != [0, 0, 0, records]:
        raise ValueError("sparse workload did not account for idle ranks")
    with (destination / "raw.csv").open(newline="", encoding="utf-8") as stream:
        rows = list(csv.DictReader(stream))
    if len(rows) != 1 or int(rows[0]["records"]) != records or rows[0]["results_match"] != "true":
        raise ValueError("sparse result did not verify")
    return rows[0]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=False)
    results = [validate(records, output) for records in (0, 1)]
    with (output / "sparse-results.csv").open("x", newline="", encoding="utf-8") as stream:
        writer = csv.DictWriter(stream, fieldnames=list(results[0]))
        writer.writeheader()
        writer.writerows(results)
    print("DSLA_MPI_SPARSE_PASS", output)


if __name__ == "__main__":
    main()
