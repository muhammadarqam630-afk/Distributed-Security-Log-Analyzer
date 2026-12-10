"""Generate Mahnoor's advanced DSLA submission presentation."""

from argparse import ArgumentParser
from pathlib import Path

from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.util import Inches, Pt


BACKGROUND = RGBColor.from_string("101C30")
TEXT = RGBColor.from_string("F2F6FC")
ACCENT = RGBColor.from_string("5DD8FC")


def text(slide, value, left, top, width, height, size, color=TEXT):
    box = slide.shapes.add_textbox(Inches(left), Inches(top), Inches(width), Inches(height))
    box.text_frame.word_wrap = True
    paragraph = box.text_frame.paragraphs[0]
    paragraph.text = value
    paragraph.font.name = "Aptos"
    paragraph.font.size = Pt(size)
    paragraph.font.color.rgb = color


def build(root, output):
    deck = Presentation()
    deck.slide_width = Inches(13.33)
    deck.slide_height = Inches(7.5)
    deck.core_properties.title = "DSLA Advanced Development"
    deck.core_properties.author = "Mahnoor Fatima"

    def slide(title, subtitle):
        page = deck.slides.add_slide(deck.slide_layouts[6])
        page.background.fill.solid()
        page.background.fill.fore_color.rgb = BACKGROUND
        text(page, title, 0.55, 0.45, 12.1, 0.8, 33, ACCENT)
        text(page, subtitle, 0.59, 1.38, 12, 0.65, 17)
        return page

    def points(title, subtitle, items):
        page = slide(title, subtitle)
        for index, item in enumerate(items):
            text(page, item, 0.65, 2.16 + index * 1.16, 12.0, 0.9, 23)

    def evidence(title, subtitle, filename, caption):
        page = slide(title, subtitle)
        page.shapes.add_picture(str(root / filename), Inches(0.65), Inches(2.05), width=Inches(8.7))
        text(page, caption, 9.6, 2.1, 3.1, 3.9, 19)

    points("Distributed Security Log Analyzer", "Mahnoor Fatima · Advanced development · Phases 13–22", [
        "Swing security analytics, worker monitoring and real-time alerts",
        "Parallel, MPI and CUDA benchmarking and reporting",
        "Application security, quality assurance and documented execution evidence",
    ])
    points("Contribution and implementation", "The desktop work builds on Arqam’s backend interfaces.", [
        "Verified batch results are published after sequential security comparison.",
        "Heartbeat and streaming observations reach Swing through bounded snapshots.",
        "Benchmark reports keep input fingerprints, timing scope and environment visible.",
    ])
    evidence("Advanced threat analytics", "Phase 13 · Verified Windows Swing run",
             "results/phase-13/mahnoor/02-advanced-threats.png",
             "12 records and 11 alerts. Four advanced findings appeared with numeric risk scores.")
    evidence("Distributed worker monitoring", "Phase 15 · Local TCP worker run",
             "results/phase-15/mahnoor/worker-monitor.png",
             "Two workers reported heartbeats. Scheduler tests verified task reassignment and checkpoint restoration.")
    evidence("Real-time monitoring", "Phase 18 · Authentication file append",
             "results/phase-18/mahnoor/02-live-alerts.png",
             "The dashboard displayed three event rows and two alerts. The live tables retain 500 rows each.")
    points("Measured performance", "Measurements from separate experiments retain their original scope.", [
        "Parallel evaluation matched sequential findings across 80 measured runs on 20,000 records.",
        "The local MPI sweep recorded 380 rank observations. Historical LAN evidence is separate.",
        "Published RTX 4050 events show 9.760 µs of copy and kernel overlap in one trace.",
    ])
    points("Security and quality assurance", "Verification uses real child processes and disposable TLS identities.", [
        "Mutual TLS authenticates external workers. The desktop exposes audit filtering and live identity masking.",
        "Verified Windows runs cover the standard desktop flow, advanced analysis, workers and streaming append.",
        "GPU and two-computer evidence comes from the recorded hardware runs.",
    ])
    points("Limits and conclusions", "Evidence determines what the results support.", [
        "A lower kernel time does not guarantee lower end-to-end latency.",
        "Controlled pinned/pageable and isolated grid comparisons need additional hardware measurements.",
        "Implementation and submission preparation used disclosed OpenAI Codex assistance.",
    ])
    deck.save(output)
    check = Presentation(output)
    if len(check.slides) != 8 or check.core_properties.author != "Mahnoor Fatima":
        raise RuntimeError("PowerPoint verification failed")


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    build(Path(__file__).resolve().parents[2], args.output)
