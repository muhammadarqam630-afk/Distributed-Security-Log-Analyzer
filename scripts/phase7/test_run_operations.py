import unittest

from run_operations import COLLECTIVES, FIELDS, parse_output


class RunOperationsTest(unittest.TestCase):
    def setUp(self):
        self.header = ",".join(FIELDS)
        self.rows = [f"{operation},1,0,1024,1,500" for operation in sorted(COLLECTIVES)]

    def test_accepts_all_rank_samples_after_launcher_banner(self):
        data = "\n".join(["MPJ Express started", self.header, *self.rows])
        self.assertEqual(5, len(parse_output(data, 1, 1024, 1)))

    def test_rejects_missing_duplicate_and_mislabeled_samples(self):
        invalid = (self.rows[:-1], self.rows + self.rows[:1],
                   self.rows + ["scatter,1,0,4096,1,500"])
        for rows in invalid:
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                parse_output("\n".join([self.header, *rows]), 1, 1024, 1)


if __name__ == "__main__":
    unittest.main()
