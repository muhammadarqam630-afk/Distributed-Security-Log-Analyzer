import unittest
from pathlib import Path

from operation_report import operation_medians, render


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


if __name__ == "__main__":
    unittest.main()
