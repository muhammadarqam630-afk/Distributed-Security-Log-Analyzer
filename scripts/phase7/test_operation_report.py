import unittest
from pathlib import Path
from tempfile import TemporaryDirectory

from operation_report import compute_comparison, lan_evidence, operation_medians, render


class OperationReportTest(unittest.TestCase):
    def test_reads_complete_local_and_archived_data(self):
        root = Path(__file__).resolve().parents[2]
        evidence = root / "results/phase-16"
        page = render(evidence / "mahnoor/operations-local.csv", evidence / "arqam")
        for label in ("blocking_pair", "allreduce", "weak", "Median records"):
            self.assertIn(label, page)

    def test_rejects_incomplete_and_duplicate_ranks(self):
        row = dict(operation="broadcast", ranks="2", rank="0", elements="10", run="1", elapsed_ns="100")
        with self.assertRaisesRegex(ValueError, "Missing ranks"):
            operation_medians([row])
        with self.assertRaisesRegex(ValueError, "Invalid timing"):
            operation_medians([row, row])

    def test_validates_archived_lan_hosts(self):
        root = Path(__file__).resolve().parents[2]
        archive = root / "results/phase-07/lan-two-pc-20261209-065800"
        self.assertIn("Distinct hosts", lan_evidence(archive))
        with TemporaryDirectory() as folder:
            fake = Path(folder)
            (fake / "deployment.csv").write_text("rank,hostname\n0,one\n1,ONE\n", encoding="utf-8")
            (fake / "validation.txt").write_text("PASS: ranks=2;", encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "two distinct hosts"):
                lan_evidence(fake)

    def test_requires_both_independent_compute_variants(self):
        with self.assertRaisesRegex(ValueError, "Incomplete"):
            compute_comparison([("blocking_compute_pair", 2, 1024, 5, 100)])


if __name__ == "__main__":
    unittest.main()
