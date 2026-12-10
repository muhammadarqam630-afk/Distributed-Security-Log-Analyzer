"""Render a verified Phase 14 sweep as a standalone HTML report."""

import argparse
import csv
import math
from html import escape
from pathlib import Path


def read_csv(path):
    with path.open(encoding="utf-8-sig", newline="") as source:
        rows = list(csv.DictReader(source))
    if not rows:
        raise ValueError(f"No data in {path}")
    return rows


def table(headings, rows):
    header = "".join(f"<th scope='col'>{escape(text)}</th>" for text in headings)
    content = "".join(
        "<tr>" + "".join(f"<td>{escape(str(value))}</td>" for value in row) + "</tr>"
        for row in rows
    )
    return f"<table><thead><tr>{header}</tr></thead><tbody>{content}</tbody></table>"


def bars(rows, label, value, unit):
    measurements = [(label(row), float(row[value])) for row in rows]
    if not measurements or any(not math.isfinite(number) or number < 0 for _, number in measurements):
        raise ValueError(f"Invalid chart data for {value}")
    maximum = max(number for _, number in measurements) or 1
    return "<ul>" + "".join(
        f"<li>{escape(name)} <meter min='0' max='{maximum}' value='{number}'></meter> "
        f"{number:,.3f} {escape(unit)}</li>" for name, number in measurements
    ) + "</ul>"


def workload_table(rows):
    groups = {}
    for row in rows:
        key = (int(row["requested_parallelism"]), row["mode"], row["measurement"])
        workers = groups.setdefault(key, {})
        records = int(row["records"])
        if records < 0 or row["worker"] in workers:
            raise ValueError("Invalid worker distribution")
        workers[row["worker"]] = records
    return table(("Requested", "Mode", "Measurement", "Listed workers", "Total records", "Min", "Max"),
                 ((*key, len(counts), sum(counts), min(counts), max(counts))
                  for key, workers in sorted(groups.items()) for counts in [list(workers.values())]))


def render(sweep, workload=None):
    if any(row["security_equivalence"] != "PASS" for row in sweep):
        raise ValueError("Sweep contains unverified security results")
    columns = ("requested_parallelism", "mode", "workers", "median_ms", "speedup",
               "efficiency_percent", "records_per_second")
    comparison = table(
        ("Requested parallelism", "Mode", "Workers", "Median (ms)", "Speedup", "Efficiency (%)", "Records/s"),
        ([row[column] for column in columns] for row in sweep),
    )
    hashes = ", ".join(sorted({row.get("dataset_sha256", "Unavailable") for row in sweep}))
    records = ", ".join(sorted({row["records"] for row in sweep}))
    parallel = [row for row in sweep if row["mode"] != "SEQUENTIAL"]
    label = lambda row: f"{row['mode']}, {row['requested_parallelism']} requested"
    elapsed = bars(parallel, label, "median_ms", "ms")
    speedup = bars(parallel, label, "speedup", "×")
    heap = [row for row in sweep if row.get("mean_heap_after_bytes")]
    heap_section = "" if not heap else (
        "<h2>JVM heap after each run</h2>"
        "<p>Mean observed process-wide heap snapshot. GC can affect the observed values. "
        "These samples do not measure peak heap or allocation volume.</p>"
        + bars(heap, label, "mean_heap_after_bytes", "bytes"))
    workload_section = "" if workload is None else (
        "<h2>Worker distribution</h2><p>Static assignments and observed worker counts "
        "are reported separately by measurement type.</p>" + workload_table(workload))
    return f"""<!doctype html>
<html lang="en"><meta charset="utf-8"><title>DSLA parallel evaluation</title>
<style>
body {{ font: 16px system-ui; margin: 2rem auto; padding: 0 1rem; max-width: 75rem; }}
table {{ border-collapse: collapse; }} th, td {{ border: 1px solid #aebdca; padding: .5rem; }}
th {{ background: #eaf1fa; }} meter {{ width: 12rem; }}
</style>
<h1>DSLA parallel evaluation</h1>
<p>Input records: {escape(records)}. Dataset fingerprint: {escape(hashes)}.
Timing scope: parsed records through completed global detection.</p>
<h2>Engine comparison</h2>
{comparison}
<h2>Median elapsed time</h2>
{elapsed}
<h2>Speedup against sequential</h2>
{speedup}
{heap_section}
{workload_section}
</html>
"""


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("sweep", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--workload", type=Path)
    args = parser.parse_args()
    workload = read_csv(args.workload) if args.workload else None
    args.output.write_text(render(read_csv(args.sweep), workload), encoding="utf-8")
