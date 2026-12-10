"""Validate and summarize completed JVM profile exports."""

import argparse
import csv
import json
import math
from pathlib import Path
from statistics import median


KEY = ("environment", "dataset_sha256", "security_sha256", "engine", "records",
       "threads", "threshold", "timing_scope")
JVM_SUMMARY = (*KEY, "trials", "wall_median_ns", "wall_p95_ns",
               "cpu_median_ns", "cpu_median_percent", "max_sampled_heap_bytes")
GC_SUMMARY = (*KEY, "collector", "trials", "median_collections", "median_collection_ms")
NETWORK_SUMMARY = ("scope", "bytes", "trials", "median_rtt_ms", "p95_rtt_ms",
                   "median_roundtrip_payload_mbps")
GPU_SUMMARY = ("records", "device_index", "device_name", "samples", "median_gpu_percent",
               "peak_gpu_percent", "peak_memory_used_mib", "median_power_watts")


def table(path):
    with path.open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream))


def write_table(path, header, rows):
    with path.open("x", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, header)
        writer.writeheader()
        writer.writerows(rows)


def percentile(values, fraction):
    return sorted(values)[math.ceil(fraction * len(values)) - 1]


def optional_median(rows, field):
    values = [float(row[field]) for row in rows if row[field]]
    return median(values) if values else ""


def summarize_jvm(root, metadata):
    for size in metadata["sizes"]:
        fingerprints = set()
        profiles = sorted((root / f"n{size}").glob("*/jvm-trials.csv"))
        if not profiles:
            raise ValueError(f"No JVM profiles for {size}")
        for path in profiles:
            if not (path.parent / "PASS.txt").is_file():
                raise ValueError(f"Unverified profile: {path.parent}")
            rows = table(path)
            keys = {tuple(row[field] for field in KEY) for row in rows}
            if len(keys) != 1 or len(rows) != metadata["trials"]:
                raise ValueError(f"Incomplete or inconsistent JVM trials: {path}")
            key = dict(zip(KEY, keys.pop()))
            if (key["environment"] != metadata["environment"] or key["records"] != str(size)
                    or key["engine"] != path.parent.name
                    or {int(row["trial"]) for row in rows} != set(range(1, len(rows) + 1))
                    or any(row["schema_version"] != "1" for row in rows)):
                raise ValueError(f"Profile metadata mismatch: {path}")
            fingerprints.add((key["dataset_sha256"], key["security_sha256"]))
            walls = [int(row["wall_ns"]) for row in rows]
            if min(walls) <= 0:
                raise ValueError(f"Invalid timing: {path}")
            yield dict(key, trials=len(rows), wall_median_ns=median(walls), wall_p95_ns=percentile(walls, .95),
                       cpu_median_ns=optional_median(rows, "process_cpu_ns"),
                       cpu_median_percent=optional_median(rows, "process_cpu_percent"),
                       max_sampled_heap_bytes=max(int(row["heap_peak_sample_bytes"]) for row in rows))
        if len(fingerprints) != 1:
            raise ValueError(f"Engine fingerprints differ at {size} records")


def summarize_gc(root, jvm_rows):
    for profile in jvm_rows:
        source = root / f"n{profile['records']}" / profile["engine"] / "gc-trials.csv"
        collectors = {}
        for row in table(source):
            if row["schema_version"] != "1":
                raise ValueError(f"Unsupported GC schema: {source}")
            trials = collectors.setdefault(row["collector"], {})
            trial = int(row["trial"])
            if trial in trials:
                raise ValueError(f"Duplicate GC measurement: {source}")
            trials[trial] = row
        for collector, trials in sorted(collectors.items()):
            if set(trials) != set(range(1, profile["trials"] + 1)):
                raise ValueError(f"Incomplete GC trials: {source}")
            yield dict((field, profile[field]) for field in KEY) | {
                "collector": collector, "trials": len(trials),
                "median_collections": optional_median(trials.values(), "collections"),
                "median_collection_ms": optional_median(trials.values(), "collection_ms"),
            }


def summarize_network(root):
    groups = {}
    for row in table(root / "network-trials.csv"):
        key = row["scope"], int(row["bytes"])
        trial = int(row["trial"])
        trials = groups.setdefault(key, {})
        rtt = float(row["rtt_ms"])
        throughput = float(row["roundtrip_payload_mbps"])
        if row["schema_version"] != "1" or trial in trials or not all(
                math.isfinite(value) and value > 0 for value in (rtt, throughput)):
            raise ValueError("Invalid TCP profile row")
        trials[trial] = (rtt, throughput)
    for (scope, size), trials in sorted(groups.items()):
        if set(trials) != set(range(1, len(trials) + 1)):
            raise ValueError("Missing TCP trials")
        timings, throughput = zip(*trials.values())
        yield dict(scope=scope, bytes=size, trials=len(trials), median_rtt_ms=median(timings),
                   p95_rtt_ms=percentile(timings, .95), median_roundtrip_payload_mbps=median(throughput))


def summarize_gpu(root, jvm_rows):
    for jvm in jvm_rows:
        if jvm["engine"] != "CUDA":
            continue
        series = {}
        path = root / f"n{jvm['records']}" / "gpu-samples.csv"
        for row in table(path):
            series.setdefault((row["device_index"], row["device_name"]), []).append(row)
        if not series:
            raise ValueError(f"No GPU telemetry for CUDA trials: {path}")
        for (index, name), samples in sorted(series.items()):
            utilization = [float(row["gpu_percent"]) for row in samples if row["gpu_percent"]]
            if any(not 0 <= value <= 100 for value in utilization):
                raise ValueError(f"Invalid utilization sample: {path}")
            memory = [float(row["memory_used_mib"]) for row in samples if row["memory_used_mib"]]
            yield dict(records=jvm["records"], device_index=index, device_name=name, samples=len(samples),
                       median_gpu_percent=median(utilization) if utilization else "",
                       peak_gpu_percent=max(utilization, default=""), peak_memory_used_mib=max(memory, default=""),
                       median_power_watts=optional_median(samples, "power_watts"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("experiment", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    if not (args.experiment / "PASS.txt").is_file():
        parser.error("The input experiment must have completed")
    manifest = (args.experiment / "environment.json").read_text(encoding="utf-8")
    metadata = json.loads(manifest)
    rows = list(summarize_jvm(args.experiment, metadata))
    gc = list(summarize_gc(args.experiment, rows))
    network = list(summarize_network(args.experiment))
    gpu = list(summarize_gpu(args.experiment, rows))
    args.output.mkdir()
    (args.output / "environment.json").write_text(manifest, encoding="utf-8")
    write_table(args.output / "jvm-summary.csv", JVM_SUMMARY, rows)
    write_table(args.output / "gc-summary.csv", GC_SUMMARY, gc)
    write_table(args.output / "network-summary.csv", NETWORK_SUMMARY, network)
    if gpu:
        write_table(args.output / "gpu-summary.csv", GPU_SUMMARY, gpu)


if __name__ == "__main__":
    main()
