"""Generate a CUDA comparison report from archived measurements."""

import argparse
import csv
from hashlib import sha256
import json
import math
from collections import defaultdict
from html import escape
from pathlib import Path
import re
from statistics import median


STAGES = ("upload_ms", "kernel_ms", "download_ms", "native_ms")
EVIDENCE_FILES = (
    "stream-comparison/trials.csv", "block-tuning/median.csv", "block-tuning/raw.csv",
    "final-validation/native-correctness.csv", "final-validation/environment.json",
    "final-validation/seven-engine-summary.csv", "nsight-timeline/one-stream_cuda_gpu_trace.csv",
    "nsight-timeline/two-streams_cuda_gpu_trace.csv",
)


def read_rows(path):
    with path.open(encoding="utf-8-sig", newline="") as source:
        rows = list(csv.DictReader(source))
    if not rows:
        raise ValueError(f"No measurements in {path}")
    return rows


def measurement(row, field):
    value = float(row[field])
    if not math.isfinite(value) or value < 0:
        raise ValueError(f"Invalid measurement for {field}")
    return value


def verify_native_evidence(rows):
    cases = set()
    for row in rows:
        records, block, grid, success, failed, invalid = (
            int(row[field]) for field in ("records", "block", "grid", "success", "failed", "invalid")
        )
        if min(records, success, failed, invalid) < 0 or block < 1 or grid < 1:
            raise ValueError("Invalid native correctness case")
        if success + failed + invalid != records:
            raise ValueError("Native correctness counts do not match input records")
        cases.add((records, block, grid))
    return len(rows), len(cases)


def paired_stream_medians(rows):
    trials = defaultdict(dict)
    for row in rows:
        key = (int(row["records"]), int(row["trial"]))
        stream = int(row["streams"])
        if min(key) < 1 or stream not in (1, 2) or stream in trials[key]:
            raise ValueError("Invalid or duplicate stream trial")
        trials[key][stream] = tuple(measurement(row, stage) for stage in STAGES)
    groups = defaultdict(list)
    for (records, trial), pair in trials.items():
        if pair.keys() != {1, 2}:
            raise ValueError(f"Unpaired stream trial for {records} records, trial {trial}")
        for stream, timings in pair.items():
            groups[records, stream].append(timings)
    return [
        (records, stream, len(timings), *(median(values) for values in zip(*timings)))
        for (records, stream), timings in sorted(groups.items())
    ]


def export_stream_summary(evidence, output):
    streams = paired_stream_medians(read_rows(evidence / "stream-comparison/trials.csv"))
    with output.open("x", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream)
        writer.writerow(("records", "streams", "trials", *STAGES))
        writer.writerows((records, count, trials, *(f"{value:.6f}" for value in values))
                         for records, count, trials, *values in streams)


def table(headers, rows):
    heading = "".join(f"<th scope='col'>{escape(label)}</th>" for label in headers)
    body = "".join(
        "<tr>" + "".join(f"<td>{escape(str(value))}</td>" for value in row) + "</tr>"
        for row in rows
    )
    return f"<table><thead><tr>{heading}</tr></thead><tbody>{body}</tbody></table>"


def chart(rows, unit):
    maximum = max(value for _, value in rows) or 1
    return "".join(
        f"<div class='bar'><span>{escape(label)}</span>"
        f"<meter min='0' max='{maximum}' value='{value}'></meter>"
        f"<span>{value:,.4f} {escape(unit)}</span></div>" for label, value in rows
    )


def stream_deltas(rows):
    pairs = defaultdict(dict)
    for row in rows:
        pairs[int(row["records"]), int(row["trial"])][int(row["streams"])] = measurement(row, "native_ms")
    grouped = defaultdict(list)
    for (records, _), pair in pairs.items():
        grouped[records].append(pair[1] - pair[2])
    return [(records, len(deltas), sum(delta > 0 for delta in deltas), f"{median(deltas):.4f}")
            for records, deltas in sorted(grouped.items())]


def matched_gpu_runs(rows, environment):
    runs = defaultdict(dict)
    for row in rows:
        if row["engine"] not in ("CUDA", "SEQUENTIAL"):
            continue
        engine = row["engine"]
        key = (int(row["records"]), row["dataset_sha256"], row["threshold"], row["timing_scope"])
        if key[0] < 1 or not re.fullmatch(r"[a-f0-9]{64}", key[1]) or not key[3]:
            raise ValueError("Missing dataset fingerprint or timing scope")
        if row["environment"] != environment or row["comparison_status"] != "MATCHED" or engine in runs[key]:
            raise ValueError("Mixed environments, unmatched results, or duplicate engine summary")
        runs[key][engine] = row
    for (records, _, _, scope), engines in sorted(runs.items()):
        if engines.keys() != {"CUDA", "SEQUENTIAL"}:
            raise ValueError(f"Incomplete CPU/GPU comparison for {records} records")
        cpu, gpu = engines["SEQUENTIAL"], engines["CUDA"]
        if not re.fullmatch(r"[a-f0-9]{64}", cpu["security_sha256"]) or cpu["security_sha256"] != gpu["security_sha256"]:
            raise ValueError(f"Security fingerprint mismatch for {records} records")
        yield (records, scope, f"{measurement(cpu, 'median_ms'):.4f}",
               f"{measurement(gpu, 'median_ms'):.4f}",
               f"{measurement(gpu, 'records_per_second'):,.0f}")


def trace_overlap(rows):
    uploads = []
    kernels = []
    for row in rows:
        start = int(row["Start (ns)"])
        length = int(row["Duration (ns)"])
        if start < 0 or length < 0:
            raise ValueError("Negative Nsight trace timestamp or duration")
        interval = (row["Device"], row["Ctx"], row["Strm"], start, start + length)
        if row["Name"] == "[CUDA memcpy Host-to-Device]":
            uploads.append(interval)
        elif row["GrdX"]:
            kernels.append(interval)
    return max(
        (max(0, min(end, kernel_end) - max(start, kernel_start))
         for device, context, stream, start, end in uploads
         for kernel_device, kernel_context, kernel_stream, kernel_start, kernel_end in kernels
         if (device, context) == (kernel_device, kernel_context) and stream != kernel_stream),
        default=0,
    )


def trace_transfers(rows):
    counts = defaultdict(int)
    for row in rows:
        direction = row["Name"]
        if direction in ("[CUDA memcpy Host-to-Device]", "[CUDA memcpy Device-to-Host]"):
            counts[direction.removeprefix("[CUDA memcpy ").removesuffix("]"),
                   row["SrcMemKd"], row["DstMemKd"]] += 1
    return [(*transfer, count) for transfer, count in sorted(counts.items())]


def observed_grid(rows):
    grids = defaultdict(set)
    for row in rows:
        if row["equivalent"].lower() != "true":
            raise ValueError("Block tuning row failed result equivalence")
        key = int(row["records"]), int(row["block"]), int(row["requested_grid"])
        grid = int(row["actual_grid"])
        if grid < 1:
            raise ValueError("Invalid actual CUDA grid")
        grids[key].add(grid)
    return [(*key, ", ".join(map(str, sorted(values)))) for key, values in sorted(grids.items())]


def generate(evidence, profiling=None):
    stream_trials = read_rows(evidence / "stream-comparison/trials.csv")
    streams = paired_stream_medians(stream_trials)
    traces = [(label, read_rows(evidence / "nsight-timeline" / name))
                  for label, name in (("One stream", "one-stream_cuda_gpu_trace.csv"),
                                      ("Two streams", "two-streams_cuda_gpu_trace.csv"))]
    trace_rows = [(label, trace_overlap(rows)) for label, rows in traces]
    blocks = []
    block_throughput = []
    grids = observed_grid(read_rows(evidence / "block-tuning/raw.csv"))
    for row in read_rows(evidence / "block-tuning/median.csv"):
        block_throughput.append((f"{int(row['block'])} threads per block",
                                 measurement(row, "gpu_records_per_second")))
        blocks.append((
            int(row["records"]), int(row["block"]), int(row["requested_grid"]) or "Automatic",
            *(f"{measurement(row, field):,.3f}" for field in
              ("cpu_median_ms", "gpu_median_ms", "speedup", "gpu_records_per_second")),
        ))

    stream_table = table(
        ("Records", "Streams", "Trials", "Host to device (ms)", "Kernel (ms)",
         "Device to host (ms)", "Native process (ms)"),
        ((records, stream, count, *(f"{value:,.4f}" for value in times))
         for records, stream, count, *times in streams),
    )
    block_table = table(
        ("Records", "Threads per block", "Grid", "CPU median (ms)", "GPU median (ms)",
         "CPU/GPU speedup", "GPU records/s"), blocks,
    )
    validation = evidence / "final-validation"
    correctness_runs, configurations = verify_native_evidence(read_rows(validation / "native-correctness.csv"))
    environment = json.loads((validation / "environment.json").read_text(encoding="utf-8-sig"))
    matched = list(matched_gpu_runs(read_rows(validation / "seven-engine-summary.csv"),
                                   environment["environment"]))
    if not matched:
        raise ValueError("Missing matched CPU/GPU validation runs")
    matched_table = table(("Records", "Timing scope", "CPU median (ms)", "GPU median (ms)",
                           "GPU records/s"), matched)
    utilization = ""
    fingerprint_rows = [(name, sha256((evidence / name).read_bytes()).hexdigest()) for name in EVIDENCE_FILES]
    if profiling is not None:
        fingerprint_rows.append((profiling.name, sha256(profiling.read_bytes()).hexdigest()))
        profile_rows = read_rows(profiling)
        utilization_table = table(
            ("Records", "Device", "Samples", "Median utilization (%)", "Peak utilization (%)",
             "Peak memory used (MiB)"),
            ((int(row["records"]), row["device_name"], int(row["samples"]),
              *(measurement(row, field) for field in
                ("median_gpu_percent", "peak_gpu_percent", "peak_memory_used_mib")))
             for row in profile_rows),
        )
        utilization = ("<h2>Device utilization and memory use</h2>"
                       "<p>Separate Phase 20 device-wide samples. Sampling may miss short spikes.</p>"
                       + utilization_table
                       + "<h3>Peak sampled device memory</h3>"
                       + chart([(f"{int(row['records']):,} records", measurement(row, "peak_memory_used_mib"))
                                for row in profile_rows], "MiB"))
    kernel_chart = chart([(f"{row[0]:,} records, {row[1]} stream(s)", row[4]) for row in streams], "ms")
    upload_chart = chart([(f"{row[0]:,} records, {row[1]} stream(s)", row[3]) for row in streams], "ms")
    download_chart = chart([(f"{row[0]:,} records, {row[1]} stream(s)", row[5]) for row in streams], "ms")
    return f"""<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>DSLA CUDA execution evidence</title>
<style>
body {{ font: 16px system-ui; margin: 2rem auto; max-width: 70rem; padding: 0 1rem; color: #142033; }}
table {{ border-collapse: collapse; }} th, td {{ padding: .5rem; border: 1px solid #cbd5e1; text-align: right; }}
th {{ background: #e9f0f8; }} .bar {{ display: grid; grid-template-columns: 15rem 1fr 7rem; gap: .5rem; }}
meter {{ width: 100%; }}
</style>
<h1>DSLA CUDA execution evidence</h1>
<p>Published Phase 17 measurements from Arqam's GPU host.
Device inventory: {escape(environment["gpu"])}.</p>
<h2>One versus two streams</h2>
<p>CUDA event times are accumulated across chunks. Stages can overlap.
Native process time includes host-side work.</p>
{stream_table}
<h3>Paired native wall-time differences</h3>
<p>Positive differences favor two streams. Each difference uses both variants of the same trial.</p>
{table(("Records", "Pairs", "Two streams faster", "Median difference (ms)"), stream_deltas(stream_trials))}
<h3>Observed copy and kernel overlap</h3>
<p>Longest interval intersection on different streams in each captured Nsight trace.</p>
{table(("Capture", "Longest overlap (ns)"), trace_rows)}
<h3>Transfer memory kinds</h3>
<p>The trace records memory kinds used in the captured pipeline.</p>
{table(("Capture", "Direction", "Source memory", "Destination memory", "Copies"),
        ((label, *item) for label, rows in traces for item in trace_transfers(rows)))}
<h3>Median kernel event time</h3>
{kernel_chart}
<h3>Median host-to-device event time</h3>
{upload_chart}
<h3>Median device-to-host event time</h3>
{download_chart}
<h2>Block size and CPU comparison</h2>
<p>End-to-end medians for automatic grid selection. This timing scope differs
from individual CUDA event measurements.</p>
{block_table}
<h3>GPU throughput by block size</h3>
{chart(block_throughput, "records/s")}
{table(("Records", "Block", "Grid request (0 = automatic)", "Observed grid"), grids)}
<h2>Matched security results</h2>
<p>The native correctness archive contains {correctness_runs} checked runs
across {configurations} input-size, block and grid combinations.</p>
<p>Each CPU/GPU comparison uses the same dataset, threshold, timing scope,
host, and resulting security fingerprint.</p>
{matched_table}
{utilization}
<h2>Measurement limits</h2>
<p>These inputs contain no controlled pinned-versus-pageable trial, explicit
grid-size sweep, or per-kernel utilization measurement.</p>
<h2>Evidence fingerprints</h2>
{table(("Input", "SHA-256"), fingerprint_rows)}
</html>
"""


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("evidence", type=Path, help="Published Phase 17 Arqam evidence directory")
    parser.add_argument("output", type=Path)
    parser.add_argument("--gpu-summary", type=Path, help="Optional Phase 20 GPU profiling summary CSV")
    parser.add_argument("--stream-csv", type=Path, help="Export verified stream medians as CSV")
    args = parser.parse_args()
    try:
        report = generate(args.evidence, args.gpu_summary)
        args.output.write_text(report, encoding="utf-8")
        if args.stream_csv:
            export_stream_summary(args.evidence, args.stream_csv)
    except (OSError, ValueError, KeyError) as error:
        parser.exit(1, f"Cannot generate CUDA evidence report: {error}\n")


if __name__ == "__main__":
    main()
