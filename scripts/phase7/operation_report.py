"""Summarize local MPJ operation samples and archived DSLA scaling evidence."""

import argparse
import csv
from collections import defaultdict
from html import escape
from pathlib import Path
from statistics import median


def read_rows(path):
    with path.open(encoding="utf-8-sig", newline="") as source:
        rows = list(csv.DictReader(source))
    if not rows:
        raise ValueError(f"Empty measurement file: {path}")
    return rows


def operation_medians(rows):
    trials = defaultdict(dict)
    for row in rows:
        ranks, rank, count, run, elapsed = (
            int(row[key]) for key in ("ranks", "rank", "elements", "run", "elapsed_ns")
        )
        key = (row["operation"], ranks, count, run)
        if not 0 <= rank < ranks or min(count, run) < 1 or elapsed < 0 or rank in trials[key]:
            raise ValueError(f"Invalid timing row: {key}")
        trials[key][rank] = elapsed
    groups = defaultdict(list)
    for (operation, ranks, count, _), times in trials.items():
        if len(times) != ranks:
            raise ValueError(f"Missing ranks for {operation}, {ranks} ranks, {count} elements")
        groups[operation, ranks, count].append(max(times.values()))
    return [(operation, ranks, count, len(times), median(times) / 1000)
            for (operation, ranks, count), times in sorted(groups.items())]


def export_operation_summary(operations, output):
    summary = operation_medians(read_rows(operations))
    with output.open("x", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream)
        writer.writerow(("operation", "ranks", "elements", "trials", "median_slowest_rank_us"))
        writer.writerows((*row[:-1], f"{row[-1]:.3f}") for row in summary)


def rank_medians(allocation, communication):
    def key(row):
        return tuple(row[field] for field in ("scaling", "ranks", "run", "rank"))

    calls = {key(row): row for row in communication}
    if len(calls) != len(communication) or len({key(row) for row in allocation}) != len(allocation):
        raise ValueError("Duplicate rank trace")
    if calls.keys() != {key(row) for row in allocation}:
        raise ValueError("Allocation and communication traces describe different trials")
    groups = defaultdict(list)
    for row in allocation:
        scope, ranks, _, rank = key(row)
        call = calls[key(row)]
        groups[scope, int(ranks), int(rank)].append((
            int(row["records"]), int(row["compute_ns"]),
            int(call["p2p_post_ns"]) + int(call["p2p_wait_ns"]),
            int(call["scatter_and_reduce_ns"]),
        ))
    summary = []
    for group, rows in sorted(groups.items()):
        records, *timings = zip(*rows)
        summary.append((*group, median(records), *(f"{median(v) / 1000:.2f}" for v in timings)))
    return summary


def table(headings, rows):
    heading = "".join(f"<th scope='col'>{escape(label)}</th>" for label in headings)
    body = "".join("<tr>" + "".join(f"<td>{escape(str(value))}</td>" for value in row) + "</tr>"
                   for row in rows)
    return f"<table><thead><tr>{heading}</tr></thead><tbody>{body}</tbody></table>"


def compute_comparison(summary):
    groups = defaultdict(dict)
    for operation, ranks, count, _, latency in summary:
        if operation.endswith("_compute_pair"):
            groups[ranks, count][operation] = latency
    rows = []
    for (ranks, count), timings in sorted(groups.items()):
        if timings.keys() != {"blocking_compute_pair", "nonblocking_compute_pair"}:
            raise ValueError("Incomplete independent-compute comparison")
        blocking = timings["blocking_compute_pair"]
        nonblocking = timings["nonblocking_compute_pair"]
        rows.append((ranks, count, f"{blocking:.2f}", f"{nonblocking:.2f}", f"{blocking - nonblocking:.2f}"))
    if not rows:
        return ""
    return ("<h2>Independent computation during exchanges</h2>"
            "<p>Identical local work runs after the blocking exchange or before waiting on the "
            "non-blocking requests. The difference is an elapsed-time observation.</p>"
            + table(("Ranks", "Ints per rank", "Blocking (µs)", "Non-blocking (µs)", "Difference (µs)"), rows))


def residual_table(trials):
    groups = defaultdict(list)
    for row in trials:
        if row["results_match"].lower() != "true":
            raise ValueError("Scaling trial failed security equivalence")
        key = row["scaling"], int(row["ranks"]), int(row["records"])
        groups[key].append((int(row["mpi_ns"]), int(row["max_rank_compute_ns"]),
                            int(row["non_compute_residual_ns"])))
    return table(("Scaling", "Ranks", "Records", "Median MPI (ms)", "Median peak compute (ms)",
                  "Median non-compute residual (ms)"),
                 ((*key, *(f"{median(metric) / 1e6:.3f}" for metric in zip(*rows)))
                  for key, rows in sorted(groups.items())))


def lan_evidence(directory):
    records = read_rows(directory / "deployment.csv")
    ranks = {int(row["rank"]) for row in records}
    hosts = {row["hostname"].strip().casefold() for row in records}
    validation = (directory / "validation.txt").read_text(encoding="utf-8-sig").strip()
    if ranks != set(range(len(records))) or "" in hosts or "unknown" in hosts or len(hosts) < 2:
        raise ValueError("LAN evidence does not identify two distinct hosts and complete ranks")
    if not validation.startswith("PASS:") or f"ranks={len(records)};" not in validation:
        raise ValueError("LAN security validation is missing or does not cover the listed ranks")
    return ("<h2>Archived physical LAN validation</h2>"
            "<p>This deployment is historical and separate from the local operation timings.</p>"
            + table(("Ranks", "Distinct hosts", "Result"), [(len(ranks), len(hosts), validation)]))


def render(operations, archived, lan=None):
    summary = operation_medians(read_rows(operations))
    operation_table = table(("Operation", "Ranks", "Ints per rank", "Trials", "Median slowest rank (µs)"),
                            ((*row[:-1], f"{row[-1]:.2f}") for row in summary))
    scaling = read_rows(archived / "scaling-summary.csv")
    maximum = max(int(row["median_mpi_ns"]) for row in scaling)
    charts = "".join(
        f"<p>{escape(row['scaling'])}, {int(row['ranks'])} rank(s), "
        f"{int(row['records']):,} records: <meter max='{maximum}' value='{int(row['median_mpi_ns'])}'></meter>"
        f" {int(row['median_mpi_ns']) / 1_000_000:.3f} ms "
        + (f"(speedup {float(row['speedup']):.3f}, efficiency {float(row['efficiency']):.3f})"
           if row["speedup"] and row["efficiency"] else "")
        + "</p>"
        for row in scaling
    )
    workload_rows = rank_medians(read_rows(archived / "allocations.csv"), read_rows(archived / "communication.csv"))
    workload = table(("Scaling", "Ranks", "Rank", "Median records", "Compute (µs)",
                      "Point-to-point calls (µs)", "Scatter and reductions (µs)"),
                     workload_rows)
    max_records = max(row[3] for row in workload_rows) or 1
    workload_chart = "".join(
        f"<p>{escape(scope)} · {ranks} ranks · rank {rank} "
        f"<meter max='{max_records}' value='{records}'></meter> {records:,.0f} records</p>"
        for scope, ranks, rank, records, *_ in workload_rows
    )
    frames = read_rows(archived / "message-size-summary.csv")
    frame_table = table(("Frame cap (bytes)", "Largest frame (bytes)", "Ranks", "Records", "Median (ms)"),
                        ((int(row["max_task_bytes"]), int(row["observed_max_task_bytes"]),
                          int(row["ranks"]), int(row["records"]), f"{int(row['median_mpi_ns']) / 1e6:.3f}")
                         for row in frames))
    return f"""<!doctype html>
<html lang="en"><meta charset="utf-8"><title>DSLA MPI benchmark report</title>
<style>
body {{ font: 16px system-ui; max-width: 65rem; padding: 0 1rem; margin: 2rem auto; }}
table {{ border-collapse: collapse; }} th, td {{ border: 1px solid #bbb; padding: .4rem; }}
th {{ background: #eaf1fa; }} meter {{ width: 10rem; }}
</style>
<h1>DSLA MPI benchmark report</h1>
<h2>Local operation timings</h2>
<p>MPJ Express multicore. The aggregation takes the slowest rank for each
trial, then the median across trials. Payload checks and synchronization
before each call are outside the timing interval.</p>
{operation_table}
{compute_comparison(summary)}
<h2>Archived DSLA scaling</h2>
<p>Arqam's local multicore measurements. Strong scaling fixes total records.
Weak scaling fixes records per rank.</p>
{charts}
<h2>End-to-end non-compute residual</h2>
<p>Residual includes more than communication. Rank-local transport timings
are shown separately below.</p>
{residual_table(read_rows(archived / "trials.csv"))}
<h2>Rank workload and communication</h2>
<p>Each row shows rank-local medians from the scaling trials. The compute and
communication intervals can overlap across ranks.</p>
{workload}
<h3>Records assigned at each rank</h3>
{workload_chart}
<h2>Task frame-size experiment</h2>
<p>Archived timings at fixed workload and rank count, grouped by configured byte budget.</p>
{frame_table}
{lan_evidence(lan) if lan else ""}
</html>
"""


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("operations", type=Path)
    parser.add_argument("archive", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--lan-evidence", type=Path)
    parser.add_argument("--csv-summary", type=Path)
    args = parser.parse_args()
    args.output.write_text(render(args.operations, args.archive, args.lan_evidence), encoding="utf-8")
    if args.csv_summary:
        export_operation_summary(args.operations, args.csv_summary)
