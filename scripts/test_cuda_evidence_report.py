import runpy
import unittest
from tempfile import TemporaryDirectory
from pathlib import Path


SCRIPT = Path(__file__).with_name("cuda-evidence-report.py")
REPORT = runpy.run_path(str(SCRIPT))
EVIDENCE = SCRIPT.parents[1] / "results/phase-17/arqam"
PROFILE = SCRIPT.parents[1] / "results/phase-20/arqam/profile-rtx4050/gpu-summary.csv"


class CudaEvidenceReportTest(unittest.TestCase):
    def test_measures_published_trace_overlap(self):
        timeline = EVIDENCE / "nsight-timeline"
        for mode, expected in (("one-stream", 0), ("two-streams", 9760)):
            rows = REPORT["read_rows"](timeline / f"{mode}_cuda_gpu_trace.csv")
            self.assertEqual(expected, REPORT["trace_overlap"](rows))

    def test_exports_all_paired_stream_groups(self):
        with TemporaryDirectory() as tmp:
            csv = Path(tmp) / "summary.csv"
            REPORT["export_stream_summary"](EVIDENCE, csv)
            groups = REPORT["read_rows"](csv)
            self.assertEqual(6, len(groups))
            self.assertEqual({"1", "2"}, {row["streams"] for row in groups})

    def test_generates_from_published_gpu_archive(self):
        output = REPORT["generate"](EVIDENCE)
        for label in ("RTX 4050 Laptop GPU", "0.1889 ms", "6141 MiB", "parsed_to_global"):
            self.assertIn(label, output)

    def test_rejects_unpaired_and_duplicate_trials(self):
        row = dict(records="1000", trial="1", streams="1",
                   upload_ms="0.1", kernel_ms="0.1", download_ms="0.1", native_ms="1")
        for rows in ([row], [row, row]):
            with self.assertRaises(ValueError):
                REPORT["paired_stream_medians"](rows)

    def test_reports_separately_measured_gpu_use(self):
        output = REPORT["generate"](EVIDENCE, PROFILE)
        self.assertIn("Peak memory used (MiB)", output)
        self.assertIn("<td>1470.0</td>", output)

    def test_rejects_security_fingerprint_disagreement(self):
        row = dict(records="1000", dataset_sha256="a" * 64, threshold="5",
                   timing_scope="parsed_to_global", environment="test", comparison_status="MATCHED")
        with self.assertRaisesRegex(ValueError, "fingerprint mismatch"):
            list(REPORT["matched_gpu_runs"]([
                dict(row, engine="SEQUENTIAL", security_sha256="b" * 64),
                dict(row, engine="CUDA", security_sha256="c" * 64),
            ], "test"))


if __name__ == "__main__":
    unittest.main()
