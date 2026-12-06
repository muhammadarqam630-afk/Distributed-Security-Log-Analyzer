import csv
import re
import statistics

from pathlib import Path


ROOT = Path("results/phase-05")

DOC = Path("docs/phase-05-optimization.md")

START = "<!-- PHASE5-ACTUAL-START -->"

END = "<!-- PHASE5-ACTUAL-END -->"


def read_csv(path):

    with path.open(
        encoding="utf-8-sig",
        newline=""
    ) as file:

        return list(csv.DictReader(file))


def read_text(path):

    data = path.read_bytes()

    if data.startswith(
        (b"\xff\xfe", b"\xfe\xff")
    ):

        return data.decode("utf-16")

    return data.decode("utf-8-sig")


def table(headers, rows):

    result = [

        "| " + " | ".join(headers) + " |",

        "| " + " | ".join(
            ["---"] * len(headers)
        ) + " |"
    ]

    for row in rows:

        values = [
            str(value)
                .replace("|", "\\|")
                .replace("\n", " ")
            for value in row
        ]

        result.append(
            "| " + " | ".join(values) + " |"
        )

    return result + [""]


summary = read_csv(
    ROOT / "phase5-summary.csv"
)

raw = read_csv(
    ROOT / "phase5-raw.csv"
)

best = read_csv(
    ROOT / "best-thresholds.csv"
)

confirmation = read_csv(
    ROOT / "threshold-confirmation.csv"
)

confirmation_summary = read_csv(
    ROOT / "confirmation-summary.csv"
)

confirmation_raw = read_csv(
    ROOT / "confirmation-raw.csv"
)

work = read_csv(
    ROOT / "work-stealing"
    / "work-stealing-raw.csv"
)

graphs = sorted(
    (ROOT / "graphs").glob("*.png")
)

test_output = read_text(
    ROOT / "test-results.txt"
)

test_matches = re.findall(

    r"Tests run:\s*(\d+),\s*"
    r"Failures:\s*(\d+),\s*"
    r"Errors:\s*(\d+),\s*"
    r"Skipped:\s*(\d+)",

    test_output
)

if not test_matches:

    raise ValueError(
        "Missing Maven test summary"
    )

test_count, failures, errors, skipped = map(
    int, test_matches[-1]
)

if (
    failures != 0
    or errors != 0
    or skipped != 0
    or "BUILD SUCCESS" not in test_output
):

    raise ValueError(
        "Automated regression tests did not pass"
    )

if test_count < 286:

    raise ValueError(
        "Unexpected regression test count"
    )

if len(summary) != 320 or len(raw) != 1600:

    raise ValueError(
        "Incomplete tuning results"
    )

if len(best) != 16 or len(confirmation) != 16:

    raise ValueError(
        "Incomplete threshold recommendations"
    )

if len(work) != 120:

    raise ValueError(
        "Incomplete work-stealing results"
    )

if len(graphs) != 60:

    raise ValueError(
        "Expected 60 actual performance graphs"
    )

if any(
    row["results_match"].lower() != "true"
    for row in summary + confirmation_summary
):

    raise ValueError(
        "Security validation failed"
    )

fork = [
    row for row in summary
    if row["mode"] == "FORK_JOIN"
]

if len(fork) != 80:

    raise ValueError(
        "Incorrect ForkJoin configuration count"
    )

if any(
    row["mean_steals"] == "NA"
    or row["actual_leaf_tasks_mean"] == "NA"
    for row in fork
):

    raise ValueError(
        "Actual analyzer telemetry missing"
    )

faster = [
    row for row in fork
    if float(row["speedup"]) > 1
]

slower = [
    row for row in fork
    if float(row["speedup"]) < 1
]

equal = [
    row for row in fork
    if float(row["speedup"]) == 1
]

best_speedup = max(
    fork,
    key=lambda row: float(row["speedup"])
)

best_throughput = max(
    fork,
    key=lambda row: float(row["throughput"])
)

confirmed = sum(
    row["within_5_percent"].lower() == "true"
    for row in confirmation
)

lines = [

    START,

    "",

    "## 18. Verified Automated Testing",

    "",

    f"- Tests run: {test_count}",

    f"- Failures: {failures}",

    f"- Errors: {errors}",

    f"- Skipped: {skipped}",

    "- Build status: SUCCESS",

    "",

    "## 19. Experimental Coverage",

    "",

    f"- Tuning configurations: {len(fork)}",

    f"- Tuning summary rows: {len(summary)}",

    f"- Tuning measured executions: {len(raw)}",

    f"- Threshold recommendations: {len(best)}",

    f"- Confirmation groups: {len(confirmation)}",

    f"- Confirmation summary rows: {len(confirmation_summary)}",

    f"- Confirmation measured executions: {len(confirmation_raw)}",

    f"- Work-stealing measurements: {len(work)}",

    f"- Performance graphs: {len(graphs)}",

    "- Tuning and confirmation security mismatches: 0",

    "",

    "## 20. Complete Four-Mode Measurements",

    ""
]

fields = [

    "records",
    "parallelism",
    "threshold",
    "mode",
    "workers",
    "median_ms",
    "stddev_ms",
    "speedup",
    "efficiency_percent",
    "overhead_ms",
    "throughput",
    "karp_flatt",
    "results_match"
]

lines += table(
    fields,
    [[row[field] for field in fields]
     for row in summary]
)

lines += [
    "## 21. Fork/Join Granularity and Telemetry",
    ""
]

fields = [

    "records",
    "parallelism",
    "threshold",
    "mean_steals",
    "actual_leaf_tasks_mean",
    "predicted_leaves",
    "predicted_total_tasks",
    "average_leaf_size",
    "leaves_per_worker"
]

lines += table(
    fields,
    [[row[field] for field in fields]
     for row in fork]
)

lines += [
    "## 22. Amdahl and Karp-Flatt Analysis",
    ""
]

fields = [

    "records",
    "parallelism",
    "threshold",
    "speedup",
    "amdahl_10",
    "amdahl_20",
    "amdahl_30",
    "karp_flatt"
]

lines += table(
    fields,
    [[row[field] for field in fields]
     for row in fork]
)

lines += [
    "## 23. Selected Task Thresholds",
    ""
]

fields = [

    "records",
    "parallelism",
    "threshold",
    "median_ms",
    "speedup"
]

lines += table(
    fields,
    [[row[field] for field in fields]
     for row in best]
)

lines += [
    "## 24. Independent Threshold Confirmation",
    ""
]

fields = [

    "records",
    "parallelism",
    "tuning_threshold",
    "tuning_median_ms",
    "confirmation_selected_ms",
    "confirmation_best_threshold",
    "confirmation_best_ms",
    "selected_to_best_ratio",
    "within_5_percent",
    "results_match"
]

lines += table(
    fields,
    [[row[field] for field in fields]
     for row in confirmation]
)

lines += [
    "## 25. Controlled Work-Stealing Results",
    ""
]

work_summary = []

for workload in ["UNIFORM", "SKEWED"]:

    for p in [1, 2, 4, 8]:

        for threshold in [64, 512, 4096]:

            trials = [

                row for row in work

                if row["workload"] == workload

                and int(row["parallelism"]) == p

                and int(row["threshold"]) == threshold
            ]

            if len(trials) != 5:

                raise ValueError(
                    "Incomplete work-stealing group"
                )

            work_summary.append([

                workload,

                p,

                threshold,

                round(statistics.median(
                    float(r["time_ms"])
                    for r in trials
                ), 6),

                statistics.median(
                    int(r["steals"])
                    for r in trials
                ),

                statistics.median(
                    int(r["leaf_tasks"])
                    for r in trials
                ),

                statistics.median(
                    int(r["participating_workers"])
                    for r in trials
                )
            ])

lines += table(

    [
        "Workload", "Parallelism", "Threshold",
        "Median ms", "Median steals",
        "Median leaves", "Median participating workers"
    ],

    work_summary
)

lines += [

    "## 26. Actual Performance Conclusions",

    "",

    f"- Faster Fork/Join configurations: {len(faster)}",

    f"- Slower Fork/Join configurations: {len(slower)}",

    f"- Equal at exported precision: {len(equal)}",

    f"- Highest measured speedup: {best_speedup['speedup']}",

    f"- Dataset for highest speedup: {best_speedup['records']}",

    f"- Parallelism for highest speedup: {best_speedup['parallelism']}",

    f"- Threshold for highest speedup: {best_speedup['threshold']}",

    f"- Highest throughput: {best_throughput['throughput']} records/s",

    f"- Confirmation groups within 5% of best: {confirmed}/16",

    ""
]

if len(faster) == 0:

    lines += [

        "No measured Fork/Join tuning configuration "

        "outperformed the sequential reference.",

        "",

        "Task management, memory allocation, result "

        "aggregation and serial detection are potential "

        "contributors. Additional profiling is required "

        "to isolate the actual causes.",

        ""
    ]

else:

    lines += [

        f"Fork/Join outperformed sequential analysis "

        f"in {len(faster)} tuning configurations.",

        "",

        "Performance improvements depend on the tested "

        "dataset, parallelism and threshold.",

        ""
    ]

lines += [

    "## 27. Security Scenario Evidence",

    ""
]

cases = [

    "normal_logins",

    "brute_force",

    "distributed_attack",

    "password_spraying",

    "invalid_records",

    "threshold_boundary"
]

for case in cases:

    report = ROOT / "security" / f"{case}-report.txt"

    lines += [

        f"### {case.replace('_', ' ').title()}",

        "",

        "```text",

        read_text(report).strip(),

        "```",

        ""
    ]

lines += [

    "## 28. Experimental Environment",

    "",

    "```text",

    read_text(
        ROOT / "environment.txt"
    ).strip(),

    "```",

    "",

    "## 29. Actual Performance Graphs",

    ""
]

for graph in graphs:

    caption = graph.stem.replace("-", " ").replace("_", " ")

    lines += [

        f"### {caption}",

        "",

        f"![{caption}](../results/phase-05/graphs/{graph.name})",

        "",

        "Figure generated from the actual recorded experiment data.",

        ""
    ]

lines.append(END)

content = DOC.read_text(
    encoding="utf-8-sig"
)

content = re.sub(

    re.escape(START)
    + r".*?"
    + re.escape(END),

    "",

    content,

    flags=re.DOTALL
)

DOC.write_text(

    content.rstrip()
    + "\n\n"
    + "\n".join(lines)
    + "\n",

    encoding="utf-8"
)

print("PHASE 5 DOCUMENTATION UPDATED")

print("Actual automated tests:", test_count)

print("Tuning summary rows:", len(summary))

print("Tuning raw measurements:", len(raw))

print("Threshold confirmation groups:", len(confirmation))

print("Work-stealing measurements:", len(work))

print("Graphs included:", len(graphs))