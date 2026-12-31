"""Run with python3 tools/blender/move_lab/test_record.py."""
import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import record


class CaptureTest(unittest.TestCase):
    def setUp(self):
        self.pairs = ["blastoise-surf", "dragonite-hyperbeam"]
        self.log = ""
        for pair in self.pairs:
            path = record.ROOT / "evidence/move-lab" / f"{pair}.json"
            events = json.loads(path.read_text())["events"]
            self.log += f"FLAME scene {pair}\n" + "\n".join(events) + "\n"
        self.log += "FLAME finished\n"

    def test_disposable_traces(self):
        record.validate(self.log, self.pairs)  # Surf has no contact trace.
        for original, replacement in [
            ("move=surf", "move=waterfall"),
            ("phase=FIRE hyperbeam", "phase=FIRE thunder"),
            ("event=FIRE", "event=REST"),
            ("phase=DONE fim", "phase=DONE cancelado"),
            ("FLAME finished", ""),
        ]:
            with self.subTest(original=original), self.assertRaises(RuntimeError):
                record.validate(self.log.replace(original, replacement, 1), self.pairs)

    def test_approach_before_begin(self):
        log = self.log.replace("event=begin", "event=approach age=0 phase=APPROACH\nFieldLab " +
                               self.log.split("FieldLab ")[1].split()[0] + " event=begin", 1)
        record.validate(log, self.pairs)
        with self.assertRaises(RuntimeError):
            record.validate(log.replace("move=surf", "move=waterfall"), self.pairs)

    def test_missing_frame(self):
        with tempfile.TemporaryDirectory() as tmp, self.assertRaisesRegex(RuntimeError, "Missing frame"):
            record.encode(Path(tmp), self.pairs[0], Path(tmp))

    def test_review_limits(self):
        with tempfile.TemporaryDirectory() as tmp, patch.object(record, "LEDGER", Path(tmp) / "reviews.json"):
            reviews = {}
            with self.assertRaises(ValueError):
                record.check_queue(self.pairs * 3, reviews)
            for status in ("redo", "redo", "blocked"):
                record.check_queue(self.pairs, reviews)
                record.save_attempts(reviews, self.pairs, "a"*40, self.log, "off screen")
                reviews = json.loads(record.LEDGER.read_text())
                self.assertEqual(status, reviews[self.pairs[0]][-1]["status"])
            with self.assertRaises(RuntimeError):
                record.check_queue(self.pairs, reviews)
            reviews.clear()
            record.save_attempts(reviews, self.pairs, "b"*40, self.log)
            with self.assertRaises(RuntimeError):
                record.check_queue(self.pairs, reviews)


if __name__ == "__main__":
    unittest.main()
