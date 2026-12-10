import unittest
from pathlib import Path

from phase14_report import read_csv, render


class Phase14ReportTest(unittest.TestCase):
    def test_renders_archived_sweeps(self):
        data = Path(__file__).resolve().parents[1] / "results/phase-14"
        page = render(read_csv(data / "parallel-sweep-heap.csv"),
                      read_csv(data / "worker-distribution.csv"),
                      read_csv(data / "optimized-detector-sweep.csv"))
        for label in ("Median elapsed time", "Worker distribution", "<meter",
                      "JVM heap", "Original and optimized advanced detection"):
            self.assertIn(label, page)

    def test_rejects_unverified_runs(self):
        with self.assertRaisesRegex(ValueError, "unverified"):
            render([{"security_equivalence": "FAIL"}])


if __name__ == "__main__":
    unittest.main()
