import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from guard import compare, require_comparable_runtime, RUNTIME


class RegressionGuardTest(unittest.TestCase):
    def test_flags_wall_and_heap_independently(self):
        baseline = {("case",): (100, 100)}
        for timings, status in (((150, 100), "REGRESSION"), ((100, 150), "REGRESSION"),
                                ((105, 105), "PASS")):
            with self.subTest(timings=timings):
                self.assertEqual(next(compare(baseline, {("case",): timings}, 20, 25))[-1], status)
        with self.assertRaises(ValueError):
            list(compare(baseline, {("different",): (100, 100)}, 20, 25))

    def test_requires_matched_sampling_and_runtime_but_allows_a_different_revision(self):
        with TemporaryDirectory() as directory:
            a, b = [Path(directory) / label for label in ("before", "after")]
            manifest = dict.fromkeys(RUNTIME, "same")
            a.mkdir()
            b.mkdir()
            (a / "environment.json").write_text(json.dumps(manifest | {"revision": "a"}), encoding="utf-8")
            target = b / "environment.json"
            target.write_text(json.dumps(manifest | {"revision": "b"}), encoding="utf-8")
            require_comparable_runtime(a / "jvm.csv", b / "jvm.csv")
            target.write_text(json.dumps(manifest | {"sample_ms": "different"}), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "sample_ms"):
                require_comparable_runtime(a / "jvm.csv", b / "jvm.csv")


if __name__ == "__main__":
    unittest.main()
