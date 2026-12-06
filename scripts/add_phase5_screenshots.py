import re

from pathlib import Path


DOC = Path("docs/phase-05-optimization.md")

DIRECTORY = Path("docs/screenshots/phase-05")

START = "<!-- PHASE5-SCREENSHOTS-START -->"

END = "<!-- PHASE5-SCREENSHOTS-END -->"


screenshots = {

    "mahnoor-scaling-tests.png":
        "Advanced performance metric automated tests.",

    "mahnoor-granularity-tests.png":
        "Recursive granularity and scheduling experiment tests.",

    "mahnoor-all-tests.png":
        "Complete project regression testing.",

    "mahnoor-forkjoin-execution.png":
        "Production Fork/Join security analysis and actual telemetry.",

    "mahnoor-four-mode-comparison.png":
        "Measured comparison of the four security processing modes.",

    "mahnoor-threshold-experiments.png":
        "Performance sensitivity to different task thresholds.",

    "mahnoor-threshold-optimization.png":
        "Best observed task thresholds selected from tuning results.",

    "mahnoor-threshold-confirmation.png":
        "Independent confirmation of selected task thresholds.",

    "mahnoor-work-stealing.png":
        "Actual controlled work-stealing experiment measurements.",

    "mahnoor-task-granularity.png":
        "Comparison of predicted decomposition and actual leaf-task counts.",

    "mahnoor-amdahl-karpflatt.png":
        "Theoretical and experimental scaling analysis.",

    "mahnoor-validation.png":
        "Complete tuning experiment matrix and correctness validation.",

    "mahnoor-performance-graphs.png":
        "Performance graph generated from measured results.",

    "mahnoor-github-commits.png":
        "Mahnoor's individual development contributions."
}


missing = [

    filename

    for filename in screenshots

    if not (
        DIRECTORY / filename
    ).is_file()
]

if missing:

    print("Missing screenshots:")

    for filename in missing:
        print(filename)

    raise SystemExit(1)


lines = [

    START,

    "",

    "## 30. Execution Screenshot Evidence",

    ""
]


for number, (filename, caption) in enumerate(
    screenshots.items(), start=1
):

    title = filename.removeprefix(
        "mahnoor-"
    ).removesuffix(
        ".png"
    ).replace("-", " ").title()

    lines += [

        f"### Screenshot {number}: {title}",

        "",

        f"![{title}](screenshots/phase-05/{filename})",

        "",

        f"**Explanation:** {caption}",

        ""
    ]

    print("ADDED:", filename)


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

print("SCREENSHOT DOCUMENTATION UPDATED")

print("Screenshots added:", len(screenshots))