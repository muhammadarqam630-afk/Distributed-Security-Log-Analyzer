"""Run DSLA's verified advanced detection benchmark over a dataset matrix."""
import argparse
import csv
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
CLASSES = ROOT / "java" / "target" / "classes"
MAIN = "com.dsla.benchmark.ParallelDetectionBenchmark"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dataset", type=Path, nargs="+", required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--batch-size", type=int, nargs="+", default=[256, 1024])
    parser.add_argument("--thread-limit", type=int, default=4)
    parser.add_argument("--threshold", type=int, default=5)
    parser.add_argument("--warmups", type=int, default=3)
    parser.add_argument("--runs", type=int, default=7)
    args = parser.parse_args()

    if (min(args.batch_size) < 1 or args.thread_limit < 1 or args.threshold < 1
            or not 0 <= args.warmups <= 100 or not 1 <= args.runs <= 100):
        parser.error("invalid benchmark matrix or trial settings")
    if args.output.exists():
        parser.error("output already exists")
    if not CLASSES.joinpath(*MAIN.split(".")).with_suffix(".class").is_file():
        parser.error("compile the Java project before benchmarking")

    rows = []
    for dataset in args.dataset:
        for batch in args.batch_size:
            command = ["java", "-Xmx1024m", "-cp", str(CLASSES), MAIN, str(dataset),
                       str(args.threshold), str(args.thread_limit), str(batch),
                       str(args.warmups), str(args.runs)]
            measured = subprocess.run(command, check=True, stdout=subprocess.PIPE, text=True)
            trials = list(csv.DictReader(measured.stdout.splitlines()))
            if len(trials) != args.runs or len({row["security_sha256"] for row in trials}) != 1:
                raise ValueError(f"unexpected measurements or fingerprints for {dataset}, batch size {batch}")
            rows.extend(trials)

    with args.output.open("x", newline="", encoding="utf-8") as raw:
        writer = csv.DictWriter(raw, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)


if __name__ == "__main__":
    main()
