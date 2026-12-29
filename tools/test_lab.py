import tempfile
import unittest
from pathlib import Path

import lab


class LabHelpersTest(unittest.TestCase):
    def test_expected_gametests_matches_repo_suite(self):
        gametest_dir = Path(__file__).resolve().parent / "gametest"
        self.assertGreater(lab.expected_gametests(gametest_dir), 0)

    def test_expected_gametests_ignores_comments_and_rejects_empty(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            with self.assertRaises(RuntimeError):
                lab.expected_gametests(root)
            (root / "Sample.java").write_text(
                """
                // @class_6302(method_35936 = "ignored")
                /* @class_6302(method_35936 = "ignored too") */
                @class_6302(method_35936 = "a")
                public void one() {}
                @class_6302(method_35936 = "b")
                public void two() {}
                """,
                encoding="utf8",
            )
            self.assertEqual(lab.expected_gametests(root), 2)

    def test_tail_log_handles_missing_and_truncates(self):
        with tempfile.TemporaryDirectory() as tmp:
            log = Path(tmp) / "run.log"
            self.assertIn("missing log", lab.tail_log(log))
            log.write_text("\n".join(f"line-{i}" for i in range(1, 51)), encoding="utf8")
            tail = lab.tail_log(log, lines=3)
            self.assertEqual(tail, "line-48\nline-49\nline-50")


if __name__ == "__main__":
    unittest.main()
