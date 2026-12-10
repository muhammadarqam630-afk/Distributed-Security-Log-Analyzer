"""Build a local dashboard from DSLA benchmark and profiling evidence."""

import argparse
import csv
import json
import math
from html import escape
from pathlib import Path


def read(path):
    with path.open(encoding="utf-8-sig", newline="") as source:
        rows = list(csv.DictReader(source))
    if not rows:
        raise ValueError(f"No rows in {path}")
    return rows


def number(row, field):
    value = float(row[field])
    if not math.isfinite(value) or value < 0:
        raise ValueError(f"Invalid value for {field}")
    return value


def comparison(rows):
    if any(row["comparison_status"] != "MATCHED" for row in rows):
        raise ValueError("Unmatched security result in compatibility evidence")
    return table(("Engine", "Records", "Median (ms)", "Runs", "Environment", "Scope"),
                 ((row["engine"], int(row["records"]), number(row, "median_ms"), int(row["runs"]),
                   row["environment"], row["timing_scope"]) for row in rows))


def table(headings, rows):
    header = "".join(f"<th scope='col'>{escape(label)}</th>" for label in headings)
    body = "".join("<tr>" + "".join(f"<td>{escape(str(value))}</td>" for value in row) + "</tr>" for row in rows)
    return f"<table><thead><tr>{header}</tr></thead><tbody>{body}</tbody></table>"


def bars(rows, field, label, unit):
    values = [(label(row), number(row, field)) for row in rows if row[field].strip()]
    unavailable = len(rows) - len(values)
    maximum = max((value for _, value in values), default=1) or 1
    note = f"<p>Missing measurements: {unavailable}.</p>" if unavailable else ""
    return "<ul>" + "".join(
        f"<li>{escape(name)} <meter min='0' max='{maximum}' value='{value}'></meter> "
        f"{value:,.3f} {escape(unit)}</li>" for name, value in values) + "</ul>" + note


def engine_chart(rows, title, field, unit):
    groups = []
    for size in sorted({int(row["records"]) for row in rows}):
        group = [row for row in rows if int(row["records"]) == size]
        groups.append(f"<section data-workload='{size}'><h3>{size:,} records</h3>"
                      + bars(group, field, lambda row: row["engine"], unit) + "</section>")
    return f"<h2>{escape(title)}</h2>" + "".join(groups)


def regressions(current, reference):
    fields = ("engine", "records", "dataset_sha256", "threshold", "environment", "timing_scope",
              "unit_kind", "units", "security_sha256")
    def key(row):
        return tuple(row[field] for field in fields)
    lookup = {key(row): row for row in reference if row["comparison_status"] == "MATCHED"}
    matched = []
    for row in current:
        previous = lookup.get(key(row))
        if previous is None or row["comparison_status"] != "MATCHED":
            continue
        baseline = number(previous, "median_ms")
        if baseline == 0:
            raise ValueError("Zero regression baseline")
        change = 100 * (number(row, "median_ms") - baseline) / baseline
        matched.append((row["engine"], row["records"], f"{change:+.2f}",
                        "Review" if change > 10 else "Within +10% screening threshold"))
    if not matched:
        return "<p>No baseline rows matched the same input, host, timing scope, units and findings.</p>"
    return table(("Engine", "Records", "Elapsed change (%)", "Screening result"), matched)


def export_comparison(root, output):
    rows = read(root / "compatibility/seven-engine-summary.csv")
    comparison(rows)
    fields = ("engine", "records", "dataset_sha256", "security_sha256", "environment",
              "timing_scope", "units", "unit_kind", "median_ms", "speedup", "efficiency",
              "records_per_second", "comparison_status")
    with output.open("x", encoding="utf-8", newline="") as destination:
        writer = csv.DictWriter(destination, fieldnames=fields, extrasaction="ignore")
        writer.writeheader()
        writer.writerows(rows)


def render(root, baseline=None):
    rows = read(root / "compatibility/seven-engine-summary.csv")
    profiles = read(root / "profile-rtx4050/jvm-summary.csv")
    environment = json.loads((root / "compatibility/environment.json").read_text(encoding="utf-8-sig"))
    profiling_environment = json.loads((root / "profile-rtx4050/environment.json").read_text(encoding="utf-8-sig"))
    mpi = [row for row in rows if row["engine"] == "MPI" and row["median_non_compute_residual_ns"]]
    mpi_chart = bars(mpi, "median_non_compute_residual_ns", lambda row: row["records"] + " records", "ns") if mpi else ""
    scaling = "".join(
        f"<h3>{escape(engine)}</h3>" + bars(sorted((row for row in rows if row["engine"] == engine),
                                                 key=lambda row: int(row["records"])),
                                          "median_ms", lambda row: f"{int(row['records']):,} records", "ms")
        for engine in sorted({row["engine"] for row in rows})
    )
    options = "".join(f"<option value='{size}'>{size:,} records</option>"
                      for size in sorted({int(row["records"]) for row in rows + profiles}))
    return f"""<!doctype html>
<html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>DSLA performance dashboard</title>
<style>
body {{ font: 16px system-ui; margin: 2rem auto; max-width: 76rem; padding: 0 1rem; }}
table {{ border-collapse: collapse; }} th, td {{ border: 1px solid #bcc9d4; padding: .45rem; }}
th {{ background: #eaf2fb; }} meter {{ width: 12rem; }}
@media print {{
  button, label[for="workload"], #workload {{ display: none; }}
  section {{ break-inside: avoid; }}
  thead {{ display: table-header-group; }}
}}
</style>
<h1>DSLA performance dashboard</h1>
<p>Engine comparison: {escape(environment["platform"])} · {int(environment["logical_processors"])} logical processors.
Profiling: {escape(profiling_environment["environment"])} · {escape(profiling_environment["os"])}.</p>
{table(("Records", "Dataset SHA-256", "Timing scope"), sorted({
    (int(row["records"]), row["dataset_sha256"], row["timing_scope"]) for row in rows + profiles}))}
<label for="workload">Chart dataset size</label>
<select id="workload"><option value="">All sizes</option>{options}</select>
<button type="button" id="print">Print or save as PDF</button>
<h2>Matched processing-engine comparison</h2>
{comparison(rows)}
{"<h2>Performance regression screening</h2>" + regressions(rows, read(baseline)) if baseline else ""}
{engine_chart(rows, "Median elapsed time by engine", "median_ms", "ms")}
{engine_chart(rows, "Speedup versus sequential", "speedup", "×")}
<p>Efficiency divides speedup by configured units. Units can be threads, ranks, workers or a GPU.</p>
{engine_chart(rows, "Efficiency per configured unit", "efficiency", "ratio")}
{engine_chart(rows, "Throughput by engine", "records_per_second", "records/s")}
<h2>Elapsed time across dataset sizes</h2>
{scaling}
<h2>MPI non-compute residual</h2>
<p>End-to-end residual beyond the slowest rank compute interval, including costs besides communication.</p>
{mpi_chart}
<script>
const filter = document.querySelector("#workload");
document.querySelector("#print").addEventListener("click", () => window.print());
filter.addEventListener("change", () => {{
    for (const section of document.querySelectorAll("[data-workload]")) {{
        section.hidden = Boolean(filter.value) && section.dataset.workload !== filter.value;
    }}
}});
</script>
<p>CPU divided by available processors over the measured interval.</p>
{engine_chart(read(root / "profile-rtx4050/jvm-summary.csv"), "JVM process CPU utilization", "cpu_median_percent", "%")}
<p>Sampled JVM heap can miss short peaks and excludes native device memory.</p>
{engine_chart(read(root / "profile-rtx4050/jvm-summary.csv"), "Maximum sampled JVM heap", "max_sampled_heap_bytes", "bytes")}
<h2>Garbage collection time</h2>
<p>Median collection time for each reported JVM collector and workload.</p>
{bars(read(root / "profile-rtx4050/gc-summary.csv"), "median_collection_ms", lambda row: row["engine"] + " / " + row["records"] + " / " + row["collector"], "ms")}
<h2>Network round-trip latency</h2>
<p>Local TCP loopback probe at each payload size.</p>
{bars(read(root / "profile-rtx4050/network-summary.csv"), "median_rtt_ms", lambda row: row["bytes"] + " bytes", "ms")}
<h2>Network round-trip throughput</h2>
<p>Loopback payload throughput reflects both message directions.</p>
{bars(read(root / "profile-rtx4050/network-summary.csv"), "median_roundtrip_payload_mbps", lambda row: row["bytes"] + " bytes", "Mbit/s")}
<h2>CUDA device profiling</h2>
<p>Device-wide samples from the recorded NVIDIA host. Short spikes may be missed.</p>
{bars(read(root / "profile-rtx4050/gpu-summary.csv"), "peak_gpu_percent", lambda row: row["device_name"] + " / " + row["records"] + " records", "%")}
{bars(read(root / "profile-rtx4050/gpu-summary.csv"), "peak_memory_used_mib", lambda row: row["device_name"] + " / " + row["records"] + " records", "MiB")}
</html>
"""


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--baseline", type=Path, help="Optional matched comparison CSV from an earlier run")
    parser.add_argument("--comparison-csv", type=Path, help="Export the matched engine comparison")
    args = parser.parse_args()
    args.output.write_text(render(args.archive, args.baseline), encoding="utf-8")
    if args.comparison_csv:
        export_comparison(args.archive, args.comparison_csv)
