"""Compare one and two CUDA streams against identical native inputs."""

import argparse
import csv
import math
from pathlib import Path
from statistics import median
import subprocess
from tempfile import TemporaryDirectory


def summarize(measurements):
    pairs = {}
    for records, trial, streams, *timings in measurements:
        pairs.setdefault(records, {}).setdefault(trial, {})[streams] = timings[-1]
    for records, trials in pairs.items():
        single = [pair[1] for pair in trials.values()]
        dual = [pair[2] for pair in trials.values()]
        yield [records, len(trials), median(single), median(dual),
               median(one / two for one, two in zip(single, dual))]


def measure(executable, dataset, records, streams):
    process = subprocess.run(
        [str(executable), str(dataset), "256", "0", str(streams)],
        capture_output=True, text=True, check=True, timeout=120,
    )
    header, counts, timings, ips, users, footer = process.stdout.splitlines()
    expected = [records]
    if (header != "DSLA_CUDA_RESULT_V1" or footer != "END"
            or [int(value) for value in counts.split()[:4]] != [records, 0, records, 0]
            or [int(value) for value in ips.split()] != expected
            or [int(value) for value in users.split()] != expected):
        raise ValueError(f"Unexpected result with {streams} streams")
    elapsed = [float(value) for value in timings.split()]
    if (len(elapsed) != 5 or not all(math.isfinite(value) and value >= 0 for value in elapsed)
            or elapsed[-1] == 0):
        raise ValueError("Invalid CUDA timing")
    return elapsed


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("executable", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    summary = args.output.with_suffix(".summary.csv")
    if args.output.exists() or summary.exists():
        parser.error("Output already exists")

    executable = args.executable.resolve(strict=True)
    measurements = []
    with TemporaryDirectory() as directory:
        dataset = Path(directory) / "input.txt"
        for records in (100_000, 1_000_000, 2_000_000):
            dataset.write_text(f"DSLA_CUDA_V1 {records} 1 1\n" + "1 2 0 0\n" * records,
                               encoding="ascii")
            for trial in range(6):
                order = (1, 2) if trial % 2 == 0 else (2, 1)
                for streams in order:
                    elapsed = measure(executable, dataset, records, streams)
                    if trial:
                        measurements.append([records, trial, streams, *elapsed])
            print(f"PASS {records:,} records", flush=True)

    with args.output.open("x", newline="", encoding="utf-8") as output:
        writer = csv.writer(output)
        writer.writerow(["records", "trial", "streams", "upload_ms", "kernel_ms",
                         "download_ms", "initialization_ms", "native_ms"])
        writer.writerows(measurements)
    with summary.open("x", newline="", encoding="utf-8") as output:
        writer = csv.writer(output)
        writer.writerow(["records", "pairs", "one_stream_median_ms", "two_stream_median_ms",
                         "paired_median_one_over_two"])
        writer.writerows(summarize(measurements))


if __name__ == "__main__":
    main()

