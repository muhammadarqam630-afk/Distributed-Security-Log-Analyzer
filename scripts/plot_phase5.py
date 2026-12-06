import csv
import statistics
from pathlib import Path

import matplotlib

matplotlib.use("Agg")

import matplotlib.pyplot as plt


ROOT = Path("results/phase-05")
OUTPUT = ROOT / "graphs"

OUTPUT.mkdir(parents=True, exist_ok=True)


def read_csv(path):
    with path.open(
        encoding="utf-8-sig",
        newline=""
    ) as file:
        return list(csv.DictReader(file))


def save(filename, xlabel, ylabel, title):

    plt.xlabel(xlabel)
    plt.ylabel(ylabel)
    plt.title(title)
    plt.grid(alpha=0.25)
    plt.legend()
    plt.tight_layout()

    plt.savefig(
        OUTPUT / filename,
        dpi=160
    )

    plt.close()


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

work = read_csv(
    ROOT / "work-stealing"
    / "work-stealing-raw.csv"
)

if len(summary) != 320 or len(raw) != 1600:

    raise ValueError(
        "Incomplete tuning measurements"
    )

if len(best) != 16 or len(confirmation) != 16:

    raise ValueError(
        "Incomplete threshold optimization results"
    )

if len(work) != 120:

    raise ValueError(
        "Incomplete work-stealing experiments"
    )

if any(
    row["results_match"].lower() != "true"
    for row in summary
):

    raise ValueError(
        "Security validation mismatch"
    )


fork = [
    row for row in summary
    if row["mode"] == "FORK_JOIN"
]

sizes = sorted({
    int(row["records"])
    for row in fork
})

workers = [1, 2, 4, 8]

modes = [
    "SEQUENTIAL",
    "MULTITHREADED",
    "PRODUCER_CONSUMER",
    "FORK_JOIN"
]


# ====================================
# Threshold and scaling experiments
# ====================================

metrics = [

    ("median_ms", "Median time (ms)"),

    ("speedup", "Speedup"),

    ("efficiency_percent", "Efficiency (%)"),

    ("throughput", "Records per second"),

    ("overhead_ms", "Aggregate overhead (ms)"),

    ("karp_flatt", "Karp-Flatt fraction"),

    ("mean_steals", "Mean estimated steals"),

    ("actual_leaf_tasks_mean", "Mean actual leaf tasks")
]

for size in sizes:

    rows = [
        row for row in fork
        if int(row["records"]) == size
    ]

    for metric, label in metrics:

        plt.figure(figsize=(10, 6))

        for p in workers:

            values = sorted(
                [
                    row for row in rows
                    if int(row["parallelism"]) == p
                    and row[metric] != "NA"
                ],
                key=lambda row: int(row["threshold"])
            )

            if not values:
                continue

            plt.plot(
                [int(row["threshold"]) for row in values],

                [float(row[metric]) for row in values],

                marker="o",

                label=f"Parallelism {p}"
            )

        plt.xscale("log", base=2)

        if metric == "speedup":
            plt.axhline(
                1,
                linestyle="--",
                label="Sequential break-even"
            )

        save(
            f"{metric}-{size}.png",
            "Task threshold",
            label,
            f"{label}: {size:,} security records"
        )


# ====================================
# Four-mode comparison
# At the selected ForkJoin threshold
# ====================================

for size in sizes:

    selected = {
        int(row["parallelism"]):
            int(row["threshold"])

        for row in best

        if int(row["records"]) == size
    }

    for metric, label in [

        ("median_ms", "Median execution time (ms)"),

        ("speedup", "Speedup"),

        ("throughput", "Records per second"),

        ("efficiency_percent", "Efficiency (%)")
    ]:

        plt.figure(figsize=(10, 6))

        for mode in modes:

            values = []

            for p in workers:

                row = next(
                    row for row in summary
                    if int(row["records"]) == size
                    and int(row["parallelism"]) == p
                    and int(row["threshold"]) == selected[p]
                    and row["mode"] == mode
                )

                values.append(
                    float(row[metric])
                )

            plt.plot(
                workers,
                values,
                marker="o",
                label=mode
            )

        plt.xticks(workers)

        save(
            f"four-mode-{metric}-{size}.png",
            "Configured parallelism / consumer count",
            label,
            f"Four-mode comparison: {size:,} records"
        )


# ====================================
# Amdahl comparison
# ====================================

for size in sizes:

    selected_rows = []

    for p in workers:

        threshold = next(
            int(row["threshold"])
            for row in best
            if int(row["records"]) == size
            and int(row["parallelism"]) == p
        )

        selected_rows.append(
            next(
                row for row in fork
                if int(row["records"]) == size
                and int(row["parallelism"]) == p
                and int(row["threshold"]) == threshold
            )
        )

    plt.figure(figsize=(10, 6))

    plt.plot(
        workers,
        workers,
        linestyle="--",
        label="Ideal speedup"
    )

    plt.plot(
        workers,

        [float(row["speedup"])
         for row in selected_rows],

        marker="o",

        label="Measured selected thresholds"
    )

    for fraction in [0.1, 0.2, 0.3]:

        theoretical = [
            1 / (
                fraction + (1 - fraction) / p
            )
            for p in workers
        ]

        plt.plot(
            workers,
            theoretical,
            marker=".",
            label=f"Amdahl {fraction:.0%} serial"
        )

    plt.xticks(workers)

    save(
        f"amdahl-{size}.png",
        "Configured ForkJoin parallelism",
        "Speedup",
        f"Amdahl comparison: {size:,} records"
    )


# ====================================
# Selected task thresholds
# ====================================

plt.figure(figsize=(10, 6))

for p in workers:

    rows = sorted(
        [
            row for row in best
            if int(row["parallelism"]) == p
        ],
        key=lambda row: int(row["records"])
    )

    plt.plot(
        [int(row["records"]) for row in rows],

        [int(row["threshold"]) for row in rows],

        marker="o",

        label=f"Parallelism {p}"
    )

plt.xscale("log")
plt.yscale("log", base=2)

save(
    "selected-thresholds.png",
    "Dataset records",
    "Selected task threshold",
    "Best observed threshold by workload size"
)


# ====================================
# Independent confirmation
# ====================================

plt.figure(figsize=(10, 6))

for p in workers:

    rows = sorted(
        [
            row for row in confirmation
            if int(row["parallelism"]) == p
        ],
        key=lambda row: int(row["records"])
    )

    plt.plot(
        [int(row["records"]) for row in rows],

        [
            float(row["selected_to_best_ratio"])
            for row in rows
        ],

        marker="o",

        label=f"Parallelism {p}"
    )

plt.xscale("log")

plt.axhline(
    1.05,
    linestyle="--",
    label="5% descriptive tolerance"
)

save(
    "threshold-confirmation.png",
    "Independent dataset records",
    "Selected / best confirmation time",
    "Threshold confirmation on seed 99 datasets"
)


# ====================================
# Controlled work-stealing experiments
# ====================================

for workload in ["UNIFORM", "SKEWED"]:

    data = [
        row for row in work
        if row["workload"] == workload
    ]

    for metric, label in [

        ("time_ms", "Median execution time (ms)"),

        ("steals", "Median estimated steals"),

        ("participating_workers",
         "Median participating workers")
    ]:

        plt.figure(figsize=(10, 6))

        for threshold in [64, 512, 4096]:

            values = []

            for p in workers:

                trials = [
                    float(row[metric])

                    for row in data

                    if int(row["threshold"]) == threshold
                    and int(row["parallelism"]) == p
                ]

                values.append(
                    statistics.median(trials)
                )

            plt.plot(
                workers,
                values,
                marker="o",
                label=f"Threshold {threshold}"
            )

        plt.xticks(workers)

        save(
            f"stealing-{workload.lower()}-{metric}.png",
            "Configured parallelism",
            label,
            f"{workload.title()} workload: {label}"
        )


print("Expected Phase 5 graph files: 60")

print(
    "Actual PNG files:",
    len(list(OUTPUT.glob("*.png")))
)