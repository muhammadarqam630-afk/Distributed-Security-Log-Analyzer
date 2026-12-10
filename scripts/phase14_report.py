"""Render a verified Phase 14 sweep as a standalone HTML report."""

import argparse
import csv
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


def render(sweep):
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
</html>
"""


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("sweep", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.write_text(render(read_csv(args.sweep)), encoding="utf-8")
