import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from performance_dashboard import export_comparison, read, regressions, render


ARCHIVE = Path(__file__).resolve().parents[1] / "results/phase-20/arqam"


class PerformanceDashboardTest(unittest.TestCase):
    def test_renders_full_profiling_archive(self):
        page = render(ARCHIVE)
        for feature in ("data-workload=", "CUDA device profiling", "JVM process CPU utilization",
                        "Garbage collection", "MPI non-compute", "Network round-trip"):
            self.assertIn(feature, page)

    def test_exports_same_engine_rows_and_security_fingerprints(self):
        with TemporaryDirectory() as directory:
            destination = Path(directory) / "comparison.csv"
            export_comparison(ARCHIVE, destination)
            source = read(ARCHIVE / "compatibility/seven-engine-summary.csv")
            exported = read(destination)
            self.assertEqual([row["security_sha256"] for row in source],
                             [row["security_sha256"] for row in exported])

    def test_regression_screening_rejects_unmatched_environments(self):
        baseline = read(ARCHIVE / "compatibility/seven-engine-summary.csv")[0]
        current = dict(baseline, median_ms=str(float(baseline["median_ms"]) * 1.25))
        self.assertIn("Review", regressions([current], [baseline]))
        self.assertIn("No baseline rows matched", regressions([dict(current, environment="different")], [baseline]))


if __name__ == "__main__":
    unittest.main()
