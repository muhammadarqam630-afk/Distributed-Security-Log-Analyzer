import csv
from pathlib import Path

import matplotlib

matplotlib.use("Agg")

import matplotlib.pyplot as plt


ROOT = Path("results/phase-04")

OUTPUT = ROOT / "graphs"

OUTPUT.mkdir(
    parents=True,
    exist_ok=True
)


def read_csv(path):

    with path.open(
        encoding="utf-8-sig",
        newline=""
    ) as file:

        return list(csv.DictReader(file))


def finish_graph(filename):

    plt.grid(alpha=0.3)

    plt.legend()

    plt.tight_layout()

    plt.savefig(
        OUTPUT / filename,
        dpi=160
    )

    plt.close()


# =====================================
# SYNCHRONIZATION BENCHMARK GRAPHS
# =====================================

sync = read_csv(
    ROOT
    / "synchronization"
    / "synchronization-summary.csv"
)

if len(sync) != 20:

    raise ValueError(
        "Expected 20 synchronization configurations"
    )

modes = sorted({
    row["mode"]
    for row in sync
})

sync_metrics = [

    (
        "median_ms",
        "Median execution time (ms)",
        "synchronization-time.png"
    ),

    (
        "attempted_throughput",
        "Attempted operations per second",
        "synchronization-throughput.png"
    ),

    (
        "lost_updates",
        "Lost updates across measured runs",
        "race-lost-updates.png"
    ),

    (
        "speedup",
        "Speedup",
        "synchronization-speedup.png"
    ),

    (
        "efficiency_percent",
        "Efficiency (%)",
        "synchronization-efficiency.png"
    )
]

for metric, ylabel, filename in sync_metrics:

    plt.figure(figsize=(11, 6))

    for mode in modes:

        rows = sorted(
            [
                row
                for row in sync
                if row["mode"] == mode
            ],
            key=lambda row: int(
                row["threads"]
            )
        )

        rows = [
            row
            for row in rows
            if row[metric] != "NA"
        ]

        if not rows:

            continue

        x = [
            int(row["threads"])
            for row in rows
        ]

        y = [
            float(row[metric])
            for row in rows
        ]

        plt.plot(
            x,
            y,
            marker="o",
            linewidth=2,
            label=mode
        )

    if metric == "speedup":

        plt.axhline(
            1,
            linestyle="--",
            label="Break-even"
        )

    plt.xlabel("Worker threads")

    plt.ylabel(ylabel)

    plt.title(
        ylabel
        + " by synchronization technique"
    )

    plt.xticks([1, 2, 4, 8])

    finish_graph(filename)


# =====================================
# PRODUCER-CONSUMER BENCHMARK GRAPHS
# =====================================

pipeline = read_csv(
    ROOT / "pipeline-summary.csv"
)

if len(pipeline) != 64:

    raise ValueError(
        "Expected 64 pipeline configurations"
    )

if any(
    row["results_match"].lower() != "true"
    for row in pipeline
):

    raise ValueError(
        "Pipeline results contain a correctness mismatch"
    )

sizes = sorted({
    int(row["records"])
    for row in pipeline
})

for size in sizes:

    data = [
        row
        for row in pipeline
        if int(row["records"]) == size
    ]

    capacities = sorted({
        int(row["queue_capacity"])
        for row in data
    })

    metrics = [

        (
            "pipeline_ms",
            "Pipeline median time (ms)"
        ),

        (
            "speedup",
            "Speedup"
        ),

        (
            "worker_efficiency",
            "Worker efficiency (%)"
        ),

        (
            "throughput",
            "Records per second"
        )
    ]

    for metric, ylabel in metrics:

        plt.figure(figsize=(11, 6))

        for capacity in capacities:

            rows = sorted(
                [
                    row
                    for row in data

                    if int(
                        row["queue_capacity"]
                    ) == capacity
                ],

                key=lambda row: int(
                    row["consumers"]
                )
            )

            plt.plot(
                [
                    int(row["consumers"])
                    for row in rows
                ],

                [
                    float(row[metric])
                    for row in rows
                ],

                marker="o",

                linewidth=2,

                label=f"Queue {capacity}"
            )

        if metric == "speedup":

            plt.axhline(
                1,
                linestyle="--",
                label="Sequential break-even"
            )

        plt.xlabel("Consumer threads")

        plt.ylabel(ylabel)

        plt.title(
            f"{ylabel} — {size:,} records"
        )

        plt.xticks([1, 2, 4, 8])

        finish_graph(
            f"{metric}-{size}.png"
        )


print(
    "Synchronization graphs generated: 5"
)

print(
    "Pipeline graphs generated:",
    len(sizes) * 4
)

print(
    "Total graphs:",
    5 + len(sizes) * 4
)

print(
    "Graph directory:",
    OUTPUT
)