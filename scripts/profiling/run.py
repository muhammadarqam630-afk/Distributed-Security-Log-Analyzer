"""Run reproducible JVM, GPU and TCP profiling from an existing Maven build."""

import argparse
import json
import os
from pathlib import Path
import platform
import re
import subprocess

from gpu import capture


ROOT = Path(__file__).resolve().parents[2]
LOCAL = ("SEQUENTIAL", "MULTITHREADED", "PRODUCER_CONSUMER", "FORK_JOIN")
JAVA = ["java", "-Xms256m", "-Xmx3g", "-cp", str(ROOT / "java/target/classes")]


def run_java(main, *arguments):
    subprocess.run([*JAVA, main, *map(str, arguments)], cwd=ROOT, check=True, timeout=900)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    parser.add_argument("--environment", required=True)
    parser.add_argument("--sizes", nargs="+", type=int, default=[100_000, 1_000_000])
    parser.add_argument("--engines", nargs="+", choices=LOCAL, default=LOCAL)
    parser.add_argument("--threads", type=int, default=4)
    parser.add_argument("--warmups", type=int, default=1)
    parser.add_argument("--runs", type=int, default=3)
    parser.add_argument("--sample-ms", type=int, default=10)
    parser.add_argument("--cuda", type=Path)
    args = parser.parse_args()
    if (not re.fullmatch(r"[A-Za-z0-9._-]{1,80}", args.environment)
            or len(set(args.sizes)) != len(args.sizes) or min(args.sizes) < 1
            or max(args.sizes) > 2_000_000 or len(set(args.engines)) != len(args.engines)
            or not 1 <= args.threads <= 64 or not 0 <= args.warmups <= 20
            or not 1 <= args.runs <= 50 or not 1 <= args.sample_ms <= 1000):
        parser.error("Invalid profile settings")
    cuda = args.cuda.resolve(strict=True) if args.cuda else None
    if not (ROOT / "java/target/classes/com/dsla/benchmark/profile/ProfileMain.class").is_file():
        parser.error("Compile the Maven project before running profiles")
    output = args.output.resolve()
    output.mkdir()
    environment = {
        "environment": args.environment,
        "revision": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(),
        "java": subprocess.check_output(["java", "-version"], stderr=subprocess.STDOUT, text=True).strip(),
        "os": platform.platform(),
        "architecture": platform.machine(),
        "logical_processors": os.cpu_count(),
        "jvm": ["-Xms256m", "-Xmx3g"],
        "seed": 42,
        "threshold": 5,
        "threads": args.threads,
        "sizes": args.sizes,
        "warmups": args.warmups,
        "trials": args.runs,
        "sample_ms": args.sample_ms,
    }
    (output / "environment.json").write_text(json.dumps(environment, indent=2) + "\n", encoding="utf-8")
    for size in args.sizes:
        folder = output / f"n{size}"
        folder.mkdir()
        dataset = folder / "auth.csv"
        run_java("com.dsla.app.Main", "generate", dataset, size, 42)
        shared = [args.threads, 5, args.warmups, args.runs, args.sample_ms, args.environment]
        for engine in args.engines:
            run_java("com.dsla.benchmark.profile.ProfileMain", dataset, folder / engine, engine, *shared)
        if cuda:
            with capture(folder / "gpu-samples.csv"):
                run_java("com.dsla.benchmark.profile.ProfileMain", dataset, folder / "CUDA", "CUDA", *shared, cuda)
    run_java("com.dsla.benchmark.profile.NetworkProfileMain", output / "network-trials.csv", 2, 10)
    (output / "PASS.txt").write_text("All requested JVM and TCP experiments completed.\n", encoding="utf-8")
    print("DSLA_PROFILE_PASS", output)


if __name__ == "__main__":
    main()
